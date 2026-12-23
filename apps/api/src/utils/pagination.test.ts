import { beforeEach, describe, expect, it, vi } from "vitest";
import type { AuthUser } from "../lib/authz.js";
import { buildPageMeta, resolvePageSkip } from "./pagination.js";

const mockPrisma = vi.hoisted(() => ({
  $transaction: vi.fn(async (ops: Promise<unknown>[]) => Promise.all(ops)),
  college: { count: vi.fn(), findMany: vi.fn() },
  department: { count: vi.fn(), findMany: vi.fn() },
  course: { count: vi.fn(), findMany: vi.fn() },
  studentProfile: { count: vi.fn(), findMany: vi.fn() },
  teacherProfile: { count: vi.fn(), findMany: vi.fn() },
  userRole: { count: vi.fn(), findMany: vi.fn() },
}));

vi.mock("../lib/prisma.js", () => ({ prisma: mockPrisma }));

import { listColleges } from "../module/college/college.service.js";
import { listCourses } from "../module/course/course.service.js";
import { listDepartments } from "../module/department/department.service.js";
import { listRoles, listStudents, listStudentVerifications } from "../module/user/user.service.js";

const subAdminAuth: AuthUser = {
  userId: "sa-1",
  jti: "jti-1",
  tokenExpiresAt: Math.floor(Date.now() / 1000) + 3600,
  name: "Sub Admin",
  email: "sa@test.local",
  type: "TEACHER",
  accountStatus: "ACTIVE",
  emailVerifiedAt: new Date(),
  profile: null,
  roles: [{
    id: "r1",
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
  ...subAdminAuth,
  type: "PLATFORM_ADMIN",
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

describe("optional pagination & stable sort tie-breakers", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockPrisma.college.count.mockResolvedValue(42);
    mockPrisma.college.findMany.mockResolvedValue([]);
    mockPrisma.department.count.mockResolvedValue(15);
    mockPrisma.department.findMany.mockResolvedValue([]);
    mockPrisma.course.count.mockResolvedValue(120);
    mockPrisma.course.findMany.mockResolvedValue([]);
    mockPrisma.studentProfile.count.mockResolvedValue(87);
    mockPrisma.studentProfile.findMany.mockResolvedValue([]);
    mockPrisma.userRole.count.mockResolvedValue(65);
    mockPrisma.userRole.findMany.mockResolvedValue([]);
  });

  it("calculates pagination meta and skip accurately", () => {
    expect(buildPageMeta(1, 20, 0)).toEqual({ page: 1, pageSize: 20, total: 0, totalPages: 0 });
    expect(buildPageMeta(2, 20, 41)).toEqual({ page: 2, pageSize: 20, total: 41, totalPages: 3 });
    expect(resolvePageSkip(3, 25)).toBe(50);
  });

  it("keeps array shape without page and paginates with id tie-breaker when page is set", async () => {
    const legacyColleges = await listColleges({ status: "active" });
    expect(Array.isArray(legacyColleges)).toBe(true);
    expect(mockPrisma.college.findMany.mock.calls[0]?.[0].orderBy).toEqual([{ name: "asc" }, { id: "asc" }]);

    const pagedColleges = await listColleges({ status: "active", page: 2, pageSize: 10 });
    expect(pagedColleges).toEqual({
      items: [],
      meta: { page: 2, pageSize: 10, total: 42, totalPages: 5 },
    });
    expect(mockPrisma.college.findMany.mock.calls[1]?.[0]).toMatchObject({ skip: 10, take: 10 });

    const pagedDepts = await listDepartments({ status: "active", page: 1, pageSize: 5 });
    expect(pagedDepts).toMatchObject({ meta: { page: 1, pageSize: 5, total: 15, totalPages: 3 } });
    expect(mockPrisma.department.findMany.mock.calls[0]?.[0].orderBy).toEqual([{ name: "asc" }, { id: "asc" }]);

    const pagedCourses = await listCourses({ status: "active", page: 1, pageSize: 20 });
    expect(pagedCourses).toMatchObject({ meta: { page: 1, pageSize: 20, total: 120, totalPages: 6 } });
    expect(mockPrisma.course.findMany.mock.calls[0]?.[0].orderBy).toEqual([{ semester: "asc" }, { name: "asc" }, { id: "asc" }]);
  });

  it("returns true DB total on /users/* even without page and adds id tie-breaker", async () => {
    const studentsNoPage = await listStudents(subAdminAuth, { limit: 50 });
    expect(studentsNoPage.meta).toEqual({ total: 87 });
    expect(mockPrisma.studentProfile.findMany.mock.calls[0]?.[0].orderBy).toEqual([
      { collegeId: "asc" },
      { regNo: "asc" },
      { id: "asc" },
    ]);

    const studentsPaged = await listStudents(subAdminAuth, { limit: 50, page: 2, pageSize: 25 });
    expect(studentsPaged.meta).toEqual({ page: 2, pageSize: 25, total: 87, totalPages: 4 });
    expect(mockPrisma.studentProfile.findMany.mock.calls[1]?.[0]).toMatchObject({ skip: 25, take: 25 });

    const verifs = await listStudentVerifications(platformAdminAuth, { status: "PENDING_VERIFICATION", limit: 50 });
    expect(verifs.meta).toEqual({ total: 87 });
    expect(mockPrisma.studentProfile.findMany.mock.calls[2]?.[0].orderBy).toEqual([{ createdAt: "asc" }, { id: "asc" }]);

    const roles = await listRoles(subAdminAuth, { limit: 50, page: 1, pageSize: 20 });
    expect(roles.meta).toEqual({ page: 1, pageSize: 20, total: 65, totalPages: 4 });
    expect(mockPrisma.userRole.findMany.mock.calls[0]?.[0].orderBy).toEqual([{ assignedAt: "desc" }, { id: "desc" }]);
  });
});
