import { collegeIdOf, isClassRepresentative, isPlatformAdmin, type AuthUser } from "../../lib/authz.js";
import { prisma } from "../../lib/prisma.js";
import { buildVisibilityWhere, viewerFromAuth } from "../../lib/visibility.js";
import { AppError } from "../../utils/AppError.js";
import type { UpdateSemesterInput } from "./semester.validation.js";

const semesterNotFound = () => AppError.notFound("Semester not found", "SEMESTER_NOT_FOUND");

const handleUniqueConflict = (error: unknown): never => {
  if (typeof error === "object" && error !== null && "code" in error && error.code === "P2002") {
    throw AppError.conflict("This semester label is already in use", "SEMESTER_NAME_TAKEN");
  }
  throw error;
};

export const listSemesters = async (_auth: AuthUser) =>
  prisma.semester.findMany({ orderBy: { number: "asc" }, select: { id: true, number: true, name: true } });

export const getSemester = async (auth: AuthUser, id: string) => {
  const semester = await prisma.semester.findUnique({
    where: { id },
    select: { id: true, number: true, name: true },
  });
  if (!semester) throw semesterNotFound();

  const departmentIds = auth.profile?.kind === "student"
    ? [auth.profile.departmentId]
    : auth.profile?.kind === "teacher"
      ? auth.profile.departmentIds
      : undefined;
  const viewer = viewerFromAuth(auth);
  const collegeId = collegeIdOf(auth);
  const visibilityWhere = buildVisibilityWhere(viewer);
  // CRs use category.fileCount as a delete guard on semester-workspace.tsx (backend blocks non-empty category deletion).
  const isCollegeCategoryManager = isClassRepresentative(auth.roles) && Boolean(collegeId);
  const categoryCountWhere = isCollegeCategoryManager && collegeId
    ? { collegeId, state: { not: "DELETED" as const } }
    : visibilityWhere;

  const entries = await prisma.semesterCourse.findMany({
    where: {
      semesterId: id,
      ...(departmentIds ? { course: { departmentId: { in: departmentIds } } } : {}),
    },
    orderBy: { course: { name: "asc" } },
    include: {
      course: { select: { id: true, name: true, department: { select: { name: true } } } },
      teacherLinks: {
        where: collegeId ? { teacherProfile: { collegeId } } : undefined,
        include: { teacherProfile: { include: { user: { select: { name: true } } } } },
      },
      categories: {
        where: collegeId ? { collegeId } : { id: { in: [] } },
        orderBy: { name: "asc" },
        include: { _count: { select: { resources: { where: categoryCountWhere } } } },
      },
      _count: { select: { resources: { where: visibilityWhere } } },
    },
  });

  return {
    ...semester,
    courses: entries.map((entry) => ({
      id: entry.id,
      courseId: entry.course.id,
      name: entry.course.name,
      department: entry.course.department.name,
      teacherNames: entry.teacherLinks.map((link) => link.teacherProfile.user.name).sort((a, b) => a.localeCompare(b)),
      fileCount: entry._count.resources,
      categories: [
        { id: null, name: "Sir's slides", isSystem: true, fileCount: 0 },
        ...entry.categories.filter((category) => !category.isSystem && category.name.toLowerCase() !== "sir's slides").map((category) => ({
          id: category.id,
          name: category.name,
          isSystem: category.isSystem,
          fileCount: category._count.resources,
        })),
      ],
    })),
  };
};

export const updateSemester = async (auth: AuthUser, id: string, input: UpdateSemesterInput) => {
  if (!isPlatformAdmin(auth.roles)) throw AppError.forbidden("Only a Platform Admin can rename semesters", "FORBIDDEN_ROLE");
  try {
    return await prisma.semester.update({
      where: { id },
      data: { name: input.name },
      select: { id: true, number: true, name: true },
    });
  } catch (error) {
    if (typeof error === "object" && error !== null && "code" in error && error.code === "P2025") throw semesterNotFound();
    handleUniqueConflict(error);
  }
};