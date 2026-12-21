import type { Prisma } from "../../../generated/prisma/client.js";
import type { ReportStatus } from "../../../generated/prisma/enums.js";
import { isPlatformAdmin, type AuthUser } from "../../lib/authz.js";
import { writeAuditLog } from "../../lib/audit.js";
import { buildVisibilityWhere, viewerFromAuth } from "../../lib/visibility.js";
import { prisma } from "../../lib/prisma.js";
import { AppError } from "../../utils/AppError.js";
import type { ReportListResult, ReportView } from "./report.interface.js";
import type { FileReportInput, ListReportsQuery, ReportActionInput, ReportDecisionInput } from "./report.validation.js";

const reportSelect = {
  id: true,
  resourceId: true,
  reason: true,
  status: true,
  createdAt: true,
  resolvedAt: true,
  reporter: { select: { id: true, name: true, email: true, type: true, roles: { where: { revokedAt: null }, select: { role: true, expiresAt: true }, take: 10 } } },
  resolvedBy: { select: { id: true, name: true } },
  resource: {
    select: {
      id: true,
      title: true,
      resourceType: true,
      audience: true,
      uploaderType: true,
      uploader: { select: { id: true, name: true } },
      course: { select: { id: true, name: true } },
      session: { select: { id: true, name: true } },
    },
  },
} as const;

type ReportRow = Prisma.ReportGetPayload<{ select: typeof reportSelect }>;

const toReportView = (row: ReportRow): ReportView => ({
  id: row.id,
  resourceId: row.resourceId,
  reason: row.reason,
  status: row.status,
  createdAt: row.createdAt.toISOString(),
  resolvedAt: row.resolvedAt?.toISOString() ?? null,
  reporter: {
    id: row.reporter.id,
    name: row.reporter.name,
    email: row.reporter.email,
    role: row.reporter.roles.find((role) => !role.expiresAt || role.expiresAt > new Date())?.role ?? row.reporter.type,
  },
  resolvedBy: row.resolvedBy,
  resource: row.resource,
});

const reportNotFound = (): AppError => AppError.notFound("Report not found", "REPORT_NOT_FOUND");

const activeCrRoleWhere = (collegeIds: string[], now: Date): Prisma.UserRoleWhereInput => ({
  role: { in: ["CR", "CO_CR"] },
  collegeId: { in: collegeIds },
  revokedAt: null,
  OR: [{ expiresAt: null }, { expiresAt: { gt: now } }],
});

const subAdminModeratableResourceWhere = (
  collegeIds: string[],
  now: Date,
  includeClosed = false,
): Prisma.ResourceWhereInput => ({
  collegeId: { in: collegeIds },
  ...(includeClosed ? {} : { audience: { not: "PRIVATE" as const }, deletedAt: null }),
  OR: [
    { uploaderType: "TEACHER" },
    {
      uploaderType: "STUDENT",
      uploader: { roles: { some: activeCrRoleWhere(collegeIds, now) } },
    },
  ],
});

const reportQueueWhere = (auth: AuthUser, includeClosed = false): Prisma.ReportWhereInput => {
  if (isPlatformAdmin(auth.roles)) {
    return includeClosed ? {} : { resource: { audience: { not: "PRIVATE" }, deletedAt: null } };
  }

  const now = new Date();
  const scopes: Prisma.ReportWhereInput[] = [];

  for (const role of auth.roles) {
    if ((role.role === "CR" || role.role === "CO_CR") && role.collegeId && role.departmentId && role.sessionId) {
      scopes.push({
        resource: {
          collegeId: role.collegeId,
          departmentId: role.departmentId,
          sessionId: role.sessionId,
          uploaderType: "STUDENT",
          uploaderId: { not: auth.userId },
          ...(includeClosed ? {} : { audience: { not: "PRIVATE" as const }, deletedAt: null }),
        },
      });
    }

    if (role.role === "SUB_ADMIN" && role.collegeId) {
      scopes.push({
        resource: subAdminModeratableResourceWhere([role.collegeId], now, includeClosed),
      });
    }
  }

  if (scopes.length === 0) {
    throw AppError.forbidden("Only a CR, Co-CR, Sub Admin or Platform Admin can review reports", "FORBIDDEN_SCOPE");
  }

  return { OR: scopes };
};

const findScopedReport = async (auth: AuthUser, id: string): Promise<ReportRow> => {
  const report = await prisma.report.findFirst({
    where: { AND: [reportQueueWhere(auth), { id }] },
    select: reportSelect,
  });

  if (!report) throw reportNotFound();
  return report;
};

export const fileReport = async (auth: AuthUser, input: FileReportInput): Promise<ReportView> => {
  const resource = await prisma.resource.findFirst({
    where: {
      AND: [
        buildVisibilityWhere(viewerFromAuth(auth)),
        { id: input.resourceId, audience: { not: "PRIVATE" }, deletedAt: null },
      ],
    },
    select: { id: true },
  });

  if (!resource) throw AppError.notFound("Resource not found", "RESOURCE_NOT_FOUND");

  const report = await prisma.report.create({
    data: { resourceId: resource.id, reporterId: auth.userId, reason: input.reason },
    select: reportSelect,
  });

  return toReportView(report);
};

export const listReports = async (auth: AuthUser, query: ListReportsQuery): Promise<ReportListResult> => {
  const where: Prisma.ReportWhereInput = {
    AND: [reportQueueWhere(auth, query.status !== "PENDING"), { status: query.status }],
  };
  const [total, rows] = await prisma.$transaction([
    prisma.report.count({ where }),
    prisma.report.findMany({
      where,
      orderBy: [{ createdAt: "desc" }, { id: "desc" }],
      skip: (query.page - 1) * query.pageSize,
      take: query.pageSize,
      select: reportSelect,
    }),
  ]);

  return {
    items: rows.map(toReportView),
    page: query.page,
    pageSize: query.pageSize,
    total,
    totalPages: total === 0 ? 0 : Math.ceil(total / query.pageSize),
  };
};

const decideReport = async (auth: AuthUser, id: string, status: Exclude<ReportStatus, "PENDING">, input: ReportDecisionInput): Promise<ReportView> => {
  const report = await findScopedReport(auth, id);
  const isSubAdmin = auth.roles.some((role) => role.role === "SUB_ADMIN");
  if (isSubAdmin && !input.note) throw AppError.badRequest("A decision note is required", "DECISION_NOTE_REQUIRED");
  if (report.status !== "PENDING") {
    throw AppError.conflict("This report has already been decided", "REPORT_ALREADY_DECIDED");
  }

  return prisma.$transaction(async (tx) => {
    const updated = await tx.report.updateMany({
      where: { id, status: "PENDING" },
      data: { status, resolvedById: auth.userId, resolvedAt: new Date() },
    });
    if (updated.count === 0) {
      throw AppError.conflict("This report has already been decided", "REPORT_ALREADY_DECIDED");
    }

    await writeAuditLog(tx, {
      actorId: auth.userId,
      action: status === "RESOLVED" ? "REPORT_RESOLVED" : "REPORT_DISMISSED",
      targetType: "REPORT",
      targetId: id,
      justification: input.note ?? null,
      metadata: { resourceId: report.resourceId, from: "PENDING", to: status },
    });

    return toReportView(await tx.report.findUniqueOrThrow({ where: { id }, select: reportSelect }));
  });
};

export const resolveReport = (auth: AuthUser, id: string, input: ReportDecisionInput = {}): Promise<ReportView> =>
  decideReport(auth, id, "RESOLVED", input);

export const dismissReport = (auth: AuthUser, id: string, input: ReportDecisionInput = {}): Promise<ReportView> =>
  decideReport(auth, id, "DISMISSED", input);

export const actOnReport = async (auth: AuthUser, id: string, input: ReportActionInput): Promise<ReportView> => {
  const report = await findScopedReport(auth, id);
  const scopedCollegeIds = auth.roles.flatMap((role) => role.role === "SUB_ADMIN" && role.collegeId ? [role.collegeId] : []);
  if (scopedCollegeIds.length === 0) throw AppError.forbidden("Only a Sub Admin can take this report action", "FORBIDDEN_ROLE");
  if (report.status !== "PENDING") throw AppError.conflict("This report has already been decided", "REPORT_ALREADY_DECIDED");

  const resource = await prisma.resource.findFirst({
    where: {
      AND: [
        { id: report.resourceId, deletedAt: null },
        subAdminModeratableResourceWhere(scopedCollegeIds, new Date()),
      ],
    },
    select: { id: true, title: true, audience: true, state: true, currentVersion: { select: { state: true } } },
  });
  if (!resource) throw reportNotFound();
  if (resource.state !== "APPROVED" || resource.currentVersion?.state !== "APPROVED") {
    throw AppError.conflict("Only approved files can be moderated", "RESOURCE_NOT_APPROVED");
  }
  if (input.action === "VISIBILITY" && resource.audience === input.audience) {
    throw AppError.conflict("The file already has this visibility", "RESOURCE_VISIBILITY_UNCHANGED");
  }

  const resolvedAt = new Date();
  return prisma.$transaction(async (tx) => {
    if (input.action === "REMOVE") {
      const deleted = await tx.resource.updateMany({
        where: { id: resource.id, deletedAt: null, state: "APPROVED" },
        data: { state: "DELETED", deletedAt: resolvedAt, deletedById: auth.userId },
      });
      if (deleted.count === 0) throw AppError.conflict("The file is no longer available", "RESOURCE_NOT_DELETABLE");
      await tx.resourceBatchGrant.deleteMany({ where: { resourceId: resource.id } });
      await writeAuditLog(tx, {
        actorId: auth.userId,
        action: "RESOURCE_SOFT_DELETED",
        targetType: "RESOURCE",
        targetId: resource.id,
        justification: input.note,
        metadata: { from: "APPROVED", to: "DELETED", audience: resource.audience },
      });
    } else {
      await tx.resource.update({ where: { id: resource.id }, data: { audience: input.audience } });
      await tx.resourceBatchGrant.deleteMany({ where: { resourceId: resource.id } });
      await writeAuditLog(tx, {
        actorId: auth.userId,
        action: "RESOURCE_VISIBILITY_CHANGED",
        targetType: "RESOURCE",
        targetId: resource.id,
        justification: input.note,
        metadata: { from: resource.audience, to: input.audience },
      });
    }

    const changed = await tx.report.updateMany({
      where: { id, status: "PENDING" },
      data: { status: "RESOLVED", resolvedById: auth.userId, resolvedAt },
    });
    if (changed.count === 0) throw AppError.conflict("This report has already been decided", "REPORT_ALREADY_DECIDED");
    await writeAuditLog(tx, {
      actorId: auth.userId,
      action: "REPORT_RESOLVED",
      targetType: "REPORT",
      targetId: id,
      justification: input.note,
      metadata: { resourceId: resource.id, from: "PENDING", to: "RESOLVED", action: input.action },
    });
    return toReportView(await tx.report.findUniqueOrThrow({ where: { id }, select: reportSelect }));
  });
};