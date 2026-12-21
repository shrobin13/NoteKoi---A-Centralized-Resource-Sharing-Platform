import { beforeEach, describe, expect, it, vi } from "vitest";
import type { AuthUser } from "../../lib/authz.js";

const mockPrisma = vi.hoisted(() => ({
  semester: { findUnique: vi.fn() },
  department: { findUnique: vi.fn() },
  semesterCourse: { findMany: vi.fn() },
}));

vi.mock("../../lib/prisma.js", () => ({ prisma: mockPrisma }));

import { listCatalog } from "../catalog/catalog.service.js";
import { getSemester } from "./semester.global.service.js";

const studentAuth = (collegeId: string, departmentId: string, sessionId: string, isCr = false): AuthUser => ({
  userId: "user-1",
  jti: "jti-1",
  tokenExpiresAt: Math.floor(Date.now() / 1000) + 3600,
  name: "Student A",
  email: "a@test.local",
  type: "STUDENT",
  accountStatus: "ACTIVE",
  emailVerifiedAt: new Date(),
  profile: {
    kind: "student",
    id: "prof-1",
    collegeId,
    departmentId,
    sessionId,
    regNo: "2301",
    includeOtherColleges: false,
    verificationStatus: "ACTIVE",
  },
  roles: isCr
    ? [{
        id: "r1",
        role: "CR",
        scope: "DEPARTMENT_SESSION",
        collegeId,
        departmentId,
        sessionId,
        expiresAt: null,
        collegeName: "College A",
        departmentName: "CSE",
        sessionName: "2023-24",
      }]
    : [],
});

const subAdminWithoutProfile: AuthUser = {
  userId: "sa-1",
  jti: "jti-sa",
  tokenExpiresAt: Math.floor(Date.now() / 1000) + 3600,
  name: "Sub Admin",
  email: "sa@test.local",
  type: "TEACHER",
  accountStatus: "ACTIVE",
  emailVerifiedAt: new Date(),
  profile: null,
  roles: [{
    id: "r-sa",
    role: "SUB_ADMIN",
    scope: "COLLEGE",
    collegeId: "col-a",
    departmentId: null,
    sessionId: null,
    expiresAt: null,
    collegeName: "College A",
    departmentName: null,
    sessionName: null,
  }],
};

const platformAdminAuth: AuthUser = {
  userId: "pa-1",
  jti: "jti-pa",
  tokenExpiresAt: Math.floor(Date.now() / 1000) + 3600,
  name: "Platform Admin",
  email: "pa@test.local",
  type: "PLATFORM_ADMIN",
  accountStatus: "ACTIVE",
  emailVerifiedAt: new Date(),
  profile: null,
  roles: [{
    id: "r-pa",
    role: "PLATFORM_ADMIN",
    scope: "PLATFORM",
    collegeId: null,
    departmentId: null,
    sessionId: null,
    expiresAt: null,
    collegeName: null,
    departmentName: null,
    sessionName: null,
  }],
};

describe("semester & catalog visibility scoping", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockPrisma.semester.findUnique.mockResolvedValue({ id: "sem-1", number: 1, name: "Semester 1" });
    mockPrisma.department.findUnique.mockResolvedValue({ id: "dept-1" });
    mockPrisma.semesterCourse.findMany.mockResolvedValue([]);
  });

  it("getSemester filters resource _count with visibility matrix for students", async () => {
    await getSemester(studentAuth("col-a", "dept-1", "sess-1"), "sem-1");
    const call = mockPrisma.semesterCourse.findMany.mock.calls[0]?.[0];
    expect(call.include._count.select.resources.where).toMatchObject({
      state: "APPROVED",
      currentVersion: { state: "APPROVED" },
    });
    expect(call.include._count.select.resources.where.OR).toEqual(
      expect.arrayContaining([
        { audience: "PLATFORM" },
        { audience: "COLLEGE", collegeId: "col-a" },
      ]),
    );
    expect(call.include.teacherLinks.where).toEqual({ teacherProfile: { collegeId: "col-a" } });
  });

  it("getSemester keeps category _count college-scoped for CR delete guard", async () => {
    await getSemester(studentAuth("col-a", "dept-1", "sess-1", true), "sem-1");
    const call = mockPrisma.semesterCourse.findMany.mock.calls[0]?.[0];
    expect(call.include.categories.include._count.select.resources.where).toEqual({
      collegeId: "col-a",
      state: { not: "DELETED" },
    });
  });

  it("getSemester resolves Sub-Admin collegeId from active role when profile is null", async () => {
    await getSemester(subAdminWithoutProfile, "sem-1");
    const call = mockPrisma.semesterCourse.findMany.mock.calls[0]?.[0];
    expect(call.include.teacherLinks.where).toEqual({ teacherProfile: { collegeId: "col-a" } });
    expect(call.include.categories.where).toEqual({ collegeId: "col-a" });
  });

  it("listCatalog keeps non-deleted total for Platform Admin delete guard and scopes students", async () => {
    await listCatalog(studentAuth("col-a", "dept-1", "sess-1"), { semesterId: "sem-1", departmentId: "dept-1" });
    const studentCall = mockPrisma.semesterCourse.findMany.mock.calls[0]?.[0];
    expect(studentCall.include._count.select.resources.where).toMatchObject({
      state: "APPROVED",
      currentVersion: { state: "APPROVED" },
    });

    await listCatalog(platformAdminAuth, { semesterId: "sem-1", departmentId: "dept-1" });
    const adminCall = mockPrisma.semesterCourse.findMany.mock.calls[1]?.[0];
    expect(adminCall.include._count.select.resources.where).toEqual({ state: { not: "DELETED" } });
  });
});
