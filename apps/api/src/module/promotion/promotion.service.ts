import { prisma } from "../../lib/prisma.js";
import { AppError } from "../../utils/AppError.js";
import { type AuthUser } from "../../lib/authz.js";
import { sendPushToUsers } from "../../lib/push.js";

export async function createPromotionRequest(
  resourceId: string,
  auth: AuthUser,
  note?: string,
) {
  const resource = await prisma.resource.findUnique({
    where: { id: resourceId },
    include: { uploader: true, batchGrants: true },
  });

  if (!resource) {
    throw AppError.notFound("Resource not found", "RESOURCE_NOT_FOUND");
  }

  if (resource.uploaderType !== "TEACHER") {
    throw AppError.badRequest("Promotion requests apply only to Teacher-uploaded resources", "INVALID_RESOURCE_OWNER");
  }

  if (resource.state !== "APPROVED") {
    throw AppError.badRequest("Resource must be approved before requesting promotion", "RESOURCE_NOT_APPROVED");
  }

  if (resource.audience === "PLATFORM") {
    throw AppError.conflict("Resource is already promoted platform-wide", "ALREADY_PROMOTED");
  }

  // Caller must be CR/Co-CR
  const crRole = auth.roles.find((r) => r.role === "CR" || r.role === "CO_CR");
  if (!crRole || !crRole.sessionId) {
    throw AppError.forbidden("Only an active CR or Co-CR can request platform promotion for a batch resource", "FORBIDDEN_ROLE");
  }

  // Verify resource has an active batch grant for the CR's session
  const grant = await prisma.resourceBatchGrant.findUnique({
    where: {
      unique_resource_batch_grant: {
        resourceId,
        sessionId: crRole.sessionId,
      },
    },
  });

  if (!grant && resource.audience !== "COLLEGE") {
    throw AppError.forbidden("Your batch does not have access to this resource", "NO_BATCH_ACCESS");
  }

  // Check existing pending request
  const existing = await prisma.promotionRequest.findFirst({
    where: {
      resourceId,
      sessionId: crRole.sessionId,
      status: "PENDING",
    },
  });

  if (existing) {
    throw AppError.conflict("A pending promotion request already exists for this resource and batch", "PENDING_REQUEST_EXISTS");
  }

  const created = await prisma.promotionRequest.create({
    data: {
      resourceId,
      requestedById: auth.userId,
      teacherId: resource.uploaderId,
      sessionId: crRole.sessionId,
      note,
      status: "PENDING",
    },
    include: {
      resource: { select: { id: true, title: true } },
      requestedBy: { select: { id: true, name: true, email: true } },
      teacher: { select: { id: true, name: true, email: true } },
      session: { select: { id: true, name: true } },
    },
  });

  // Create in-app Notification for teacher
  await prisma.notification.create({
    data: {
      userId: resource.uploaderId,
      type: "PROMOTION_REQUESTED",
      payload: {
        resourceId: resource.id,
        resourceTitle: resource.title,
        sessionName: created.session.name,
        reason: note || undefined,
      },
    },
  });

  // Push notification to teacher
  await sendPushToUsers([resource.uploaderId], {
    title: "Promotion Requested",
    body: `${created.requestedBy.name} (${created.session.name}) requested platform promotion for "${resource.title}"`,
    data: { resourceId: resource.id, type: "PROMOTION_REQUESTED" },
  });

  return created;
}

export async function listPromotionRequests(auth: AuthUser, query: { status?: "PENDING" | "APPROVED" | "DISMISSED"; page: number; pageSize: number }) {
  const isTeacher = auth.type === "TEACHER";
  const crRole = auth.roles.find((r) => r.role === "CR" || r.role === "CO_CR");

  const where: any = {};
  if (query.status) {
    where.status = query.status;
  }

  if (isTeacher) {
    where.teacherId = auth.userId;
  } else if (crRole && crRole.sessionId) {
    where.sessionId = crRole.sessionId;
  } else if (auth.type === "PLATFORM_ADMIN") {
    // Platform admin sees all
  } else {
    throw AppError.forbidden("You do not have permission to view promotion requests", "FORBIDDEN_ROLE");
  }

  const page = query.page || 1;
  const pageSize = query.pageSize || 50;
  const skip = (page - 1) * pageSize;

  const [items, total] = await Promise.all([
    prisma.promotionRequest.findMany({
      where,
      skip,
      take: pageSize,
      orderBy: [{ createdAt: "desc" }, { id: "desc" }],
      include: {
        resource: {
          include: {
            college: { select: { id: true, name: true } },
            department: { select: { id: true, name: true } },
            course: { select: { id: true, name: true } },
          },
        },
        requestedBy: { select: { id: true, name: true, email: true } },
        teacher: { select: { id: true, name: true, email: true } },
        session: { select: { id: true, name: true } },
      },
    }),
    prisma.promotionRequest.count({ where }),
  ]);

  return {
    items,
    meta: {
      page,
      pageSize,
      total,
      totalPages: Math.ceil(total / pageSize),
    },
  };
}

export async function approvePromotionRequest(requestId: string, auth: AuthUser) {
  const req = await prisma.promotionRequest.findUnique({
    where: { id: requestId },
    include: { resource: true, requestedBy: true, session: true },
  });

  if (!req) {
    throw AppError.notFound("Promotion request not found", "PROMOTION_REQUEST_NOT_FOUND");
  }

  if (req.teacherId !== auth.userId && auth.type !== "PLATFORM_ADMIN") {
    throw AppError.forbidden("Only the owning Teacher can approve platform promotion", "FORBIDDEN_TEACHER");
  }

  if (req.status !== "PENDING") {
    throw AppError.badRequest("Promotion request is not pending", "INVALID_REQUEST_STATUS");
  }

  const now = new Date();

  const [updatedReq] = await prisma.$transaction([
    prisma.promotionRequest.update({
      where: { id: requestId },
      data: { status: "APPROVED", decidedAt: now },
    }),
    prisma.resource.update({
      where: { id: req.resourceId },
      data: {
        audience: "PLATFORM",
        promotedById: auth.userId,
        promotedAt: now,
      },
    }),
  ]);

  // Create notification for CR
  await prisma.notification.create({
    data: {
      userId: req.requestedById,
      type: "PROMOTION_APPROVED",
      payload: {
        resourceId: req.resourceId,
        resourceTitle: req.resource.title,
      },
    },
  });

  await sendPushToUsers([req.requestedById], {
    title: "Promotion Approved",
    body: `Your promotion request for "${req.resource.title}" was approved by the instructor. It is now Platform-wide!`,
    data: { resourceId: req.resourceId, type: "PROMOTION_APPROVED" },
  });

  return updatedReq;
}

export async function dismissPromotionRequest(requestId: string, auth: AuthUser, reason?: string) {
  const req = await prisma.promotionRequest.findUnique({
    where: { id: requestId },
    include: { resource: true, requestedBy: true },
  });

  if (!req) {
    throw AppError.notFound("Promotion request not found", "PROMOTION_REQUEST_NOT_FOUND");
  }

  if (req.teacherId !== auth.userId && auth.type !== "PLATFORM_ADMIN") {
    throw AppError.forbidden("Only the owning Teacher can dismiss platform promotion", "FORBIDDEN_TEACHER");
  }

  if (req.status !== "PENDING") {
    throw AppError.badRequest("Promotion request is not pending", "INVALID_REQUEST_STATUS");
  }

  const now = new Date();

  const updatedReq = await prisma.promotionRequest.update({
    where: { id: requestId },
    data: {
      status: "DISMISSED",
      decisionReason: reason,
      decidedAt: now,
    },
  });

  // Create notification for CR
  await prisma.notification.create({
    data: {
      userId: req.requestedById,
      type: "PROMOTION_DISMISSED",
      payload: {
        resourceId: req.resourceId,
        resourceTitle: req.resource.title,
        reason,
      },
    },
  });

  await sendPushToUsers([req.requestedById], {
    title: "Promotion Dismissed",
    body: `Your promotion request for "${req.resource.title}" was dismissed${reason ? `: ${reason}` : "."}`,
    data: { resourceId: req.resourceId, type: "PROMOTION_DISMISSED" },
  });

  return updatedReq;
}
