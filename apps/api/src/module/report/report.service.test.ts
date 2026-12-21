import { beforeEach, describe, expect, it, vi } from "vitest";
import type { AuthUser } from "../../lib/authz.js";

const mockPrisma = vi.hoisted(() => ({
  report: {
    count: vi.fn(),
    findMany: vi.fn(),
    findFirst: vi.fn(),
  },
  resource: {
    findFirst: vi.fn(),
  },
  $transaction: vi.fn(),
}));

vi.mock("../../lib/prisma.js", () => ({
  prisma: mockPrisma,
}));

import { actOnReport, listReports } from "./report.service.js";

const baseAuth = (overrides: Partial<AuthUser>): AuthUser => ({
  userId: "user-1",
  jti: "jti-1",
  tokenExpiresAt: 0,
  name: "Test User",
  email: "test@notekoi.local",
  type: "STUDENT",
  accountStatus: "ACTIVE",
  emailVerifiedAt: new Date("2026-01-01T00:00:00Z"),
  profile: null,
  roles: [],
  ...overrides,
});

describe("report.service scope queries (BUG-005)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockPrisma.$transaction.mockResolvedValue([0, []]);
  });

  it("excludes CR self-uploads while keeping batch student reports for CR/Co-CR", async () => {
    const crAuth = baseAuth({
      userId: "cr-1",
      roles: [
        {
          id: "role-cr",
          role: "CR",
          scope: "DEPARTMENT_SESSION",
          collegeId: "col-a",
          collegeName: "College A",
          departmentId: "dept-cse",
          departmentName: "CSE",
          sessionId: "sess-22",
          sessionName: "CSE 2022-23",
          expiresAt: null,
        },
      ],
    });

    await listReports(crAuth, { status: "PENDING", page: 1, pageSize: 20 });

    const countArg = mockPrisma.report.count.mock.calls[0]?.[0];
    expect(countArg.where).toMatchObject({
      AND: [
        {
          OR: [
            {
              resource: {
                collegeId: "col-a",
                departmentId: "dept-cse",
                sessionId: "sess-22",
                uploaderType: "STUDENT",
                uploaderId: { not: "cr-1" },
                audience: { not: "PRIVATE" },
                deletedAt: null,
              },
            },
          ],
        },
        { status: "PENDING" },
      ],
    });
  });

  it("includes both TEACHER uploads and CR/CO_CR-authored STUDENT uploads for SUB_ADMIN", async () => {
    const subAdminAuth = baseAuth({
      userId: "subadmin-1",
      type: "TEACHER",
      roles: [
        {
          id: "role-sa",
          role: "SUB_ADMIN",
          scope: "COLLEGE",
          collegeId: "col-a",
          collegeName: "College A",
          departmentId: null,
          departmentName: null,
          sessionId: null,
          sessionName: null,
          expiresAt: null,
        },
      ],
    });

    await listReports(subAdminAuth, { status: "PENDING", page: 1, pageSize: 20 });

    const countArg = mockPrisma.report.count.mock.calls[0]?.[0];
    const subAdminScope = countArg.where.AND[0].OR[0].resource;
    expect(subAdminScope.collegeId).toEqual({ in: ["col-a"] });
    expect(subAdminScope.OR).toEqual([
      { uploaderType: "TEACHER" },
      {
        uploaderType: "STUDENT",
        uploader: {
          roles: {
            some: expect.objectContaining({
              role: { in: ["CR", "CO_CR"] },
              collegeId: { in: ["col-a"] },
              revokedAt: null,
            }),
          },
        },
      },
    ]);
  });

  it("uses the same college-scoped CR/CO_CR + TEACHER predicate in actOnReport", async () => {
    const subAdminAuth = baseAuth({
      userId: "subadmin-1",
      type: "TEACHER",
      roles: [
        {
          id: "role-sa",
          role: "SUB_ADMIN",
          scope: "COLLEGE",
          collegeId: "col-a",
          collegeName: "College A",
          departmentId: null,
          departmentName: null,
          sessionId: null,
          sessionName: null,
          expiresAt: null,
        },
      ],
    });

    mockPrisma.report.findFirst.mockResolvedValue({
      id: "rep-1",
      resourceId: "res-1",
      reason: "Invalid content",
      status: "PENDING",
      createdAt: new Date("2026-01-01T00:00:00Z"),
      resolvedAt: null,
      reporter: { id: "stu-1", name: "Stu", email: "s@local", type: "STUDENT", roles: [] },
      resolvedBy: null,
      resource: {
        id: "res-1",
        title: "swe",
        resourceType: "NOTES",
        audience: "COLLEGE",
        uploaderType: "STUDENT",
        uploader: { id: "cr-1", name: "Demo CR" },
        course: { id: "c-1", name: "Data structure" },
        session: { id: "s-1", name: "CSE 2022-23" },
      },
    });
    mockPrisma.resource.findFirst.mockResolvedValue(null);

    await expect(
      actOnReport(subAdminAuth, "rep-1", { action: "REMOVE", note: "Duplicate / invalid" }),
    ).rejects.toMatchObject({ code: "REPORT_NOT_FOUND" });

    const resourceWhere = mockPrisma.resource.findFirst.mock.calls[0]?.[0]?.where;
    expect(resourceWhere.AND[1].OR).toEqual(
      expect.arrayContaining([
        { uploaderType: "TEACHER" },
        expect.objectContaining({ uploaderType: "STUDENT" }),
      ]),
    );
  });

  it("rejects plain STUDENT callers from listing reports", async () => {
    const studentAuth = baseAuth({ userId: "stu-1", roles: [] });
    await expect(listReports(studentAuth, { status: "PENDING", page: 1, pageSize: 20 })).rejects.toMatchObject({
      code: "FORBIDDEN_SCOPE",
    });
  });
});
