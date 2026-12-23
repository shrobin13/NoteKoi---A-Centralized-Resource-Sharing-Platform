import { collegeIdOf, isClassRepresentative, isPlatformAdmin, type AuthUser } from "../../lib/authz.js";
import { prisma } from "../../lib/prisma.js";
import { writeAuditLog } from "../../lib/audit.js";
import { buildVisibilityWhere, viewerFromAuth } from "../../lib/visibility.js";
import { AppError } from "../../utils/AppError.js";
import type {
  CatalogQuery,
  CreateCategoryInput,
  CreateCatalogEntryInput,
  RenameCatalogEntryInput,
  TeacherCourseInput,
  UpdateCategoryInput,
} from "./catalog.validation.js";

const conflictIfUnique = (error: unknown, message: string, code: string): never => {
  if (typeof error === "object" && error !== null && "code" in error && error.code === "P2002") {
    throw AppError.conflict(message, code);
  }
  throw error;
};

const requirePlatformAdmin = (auth: AuthUser) => {
  if (!isPlatformAdmin(auth.roles)) throw AppError.forbidden("Only a Platform Admin can manage the course catalog", "FORBIDDEN_ROLE");
};

const requireTeacher = (auth: AuthUser) => {
  if (auth.profile?.kind !== "teacher" || auth.profile.verificationStatus !== "ACTIVE") {
    throw AppError.forbidden("Only an active teacher can manage course links", "FORBIDDEN_ROLE");
  }
  return auth.profile;
};

const requireCrForEntry = async (auth: AuthUser, departmentId: string) => {
  if (auth.profile?.kind !== "student" || auth.profile.verificationStatus !== "ACTIVE" || !isClassRepresentative(auth.roles)) {
    throw AppError.forbidden("Only an active CR or Co-CR can manage categories", "FORBIDDEN_ROLE");
  }
  const { collegeId, departmentId: profileDepartmentId, sessionId } = auth.profile;
  const hasScope = auth.roles.some((role) =>
    (role.role === "CR" || role.role === "CO_CR") && role.collegeId === collegeId &&
    role.departmentId === profileDepartmentId && role.sessionId === sessionId,
  );
  if (!hasScope || profileDepartmentId !== departmentId) {
    throw AppError.forbidden("Categories can only be managed in your college and department", "CATALOG_CATEGORY_SCOPE_FORBIDDEN");
  }
  const adoption = await prisma.collegeDepartment.findUnique({
    where: { unique_college_department: { collegeId, departmentId } },
    select: { id: true },
  });
  if (!adoption) throw AppError.forbidden("Your college does not offer this department", "CATALOG_CATEGORY_SCOPE_FORBIDDEN");
  return { collegeId, departmentId };
};

const requireEntry = async (id: string) => {
  const entry = await prisma.semesterCourse.findUnique({
    where: { id },
    include: { course: { select: { id: true, name: true, departmentId: true } } },
  });
  if (!entry) throw AppError.notFound("Catalog course not found", "CATALOG_ENTRY_NOT_FOUND");
  return entry;
};

const rejectSystemCategoryName = (name: string) => {
  if (name.trim().toLowerCase() === "sir's slides") {
    throw AppError.badRequest("Sir's slides is a built-in category", "SYSTEM_CATEGORY");
  }
};

export const listCatalog = async (auth: AuthUser, query: CatalogQuery) => {
  const semester = await prisma.semester.findUnique({ where: { id: query.semesterId }, select: { id: true } });
  if (!semester) throw AppError.badRequest("Choose one of the fixed semesters", "INVALID_SEMESTER");
  const department = await prisma.department.findUnique({ where: { id: query.departmentId }, select: { id: true } });
  if (!department) throw AppError.badRequest("Choose a valid department", "INVALID_DEPARTMENT");

  const collegeId = collegeIdOf(auth);
  const admin = isPlatformAdmin(auth.roles);
  const visibilityWhere = buildVisibilityWhere(viewerFromAuth(auth));
  // Platform Admin catalog-admin.tsx uses entry.fileCount > 0 as the Remove button guard matching removeCatalogEntry.
  const resourceCountWhere = admin ? { state: { not: "DELETED" as const } } : visibilityWhere;
  // CRs use category.fileCount > 0 as the Remove category guard matching deleteCategory.
  const categoryCountWhere = isClassRepresentative(auth.roles) && collegeId
    ? { collegeId, state: { not: "DELETED" as const } }
    : visibilityWhere;

  const entries = await prisma.semesterCourse.findMany({
    where: { semesterId: query.semesterId, course: { departmentId: query.departmentId, isActive: true } },
    orderBy: [{ course: { name: "asc" } }, { id: "asc" }],
    include: {
      course: { select: { id: true, name: true, departmentId: true } },
      teacherLinks: {
        where: collegeId ? { teacherProfile: { collegeId } } : undefined,
        include: { teacherProfile: { include: { user: { select: { name: true } } } } },
      },
      categories: {
        where: collegeId ? { collegeId } : { id: { in: [] } },
        orderBy: [{ name: "asc" }, { id: "asc" }],
        include: { _count: { select: { resources: { where: categoryCountWhere } } } },
      },
      _count: { select: { resources: { where: resourceCountWhere } } },
    },
  });

  return entries.map((entry) => ({
    id: entry.id,
    semesterId: entry.semesterId,
    courseId: entry.courseId,
    departmentId: entry.course.departmentId,
    courseName: entry.course.name,
    teacherNames: entry.teacherLinks.map((link) => link.teacherProfile.user.name).sort((a, b) => a.localeCompare(b)),
    fileCount: entry._count.resources,
    categories: entry.categories.filter((category) => !category.isSystem && category.name.toLowerCase() !== "sir's slides").map((category) => ({
      id: category.id,
      name: category.name,
      isSystem: category.isSystem,
      fileCount: category._count.resources,
    })),
  }));
};

export const addCatalogEntry = async (auth: AuthUser, input: CreateCatalogEntryInput) => {
  requirePlatformAdmin(auth);
  const semester = await prisma.semester.findUnique({ where: { id: input.semesterId }, select: { id: true } });
  if (!semester) throw AppError.badRequest("Choose one of the fixed semesters", "INVALID_SEMESTER");
  const department = await prisma.department.findUnique({ where: { id: input.departmentId }, select: { id: true } });
  if (!department) throw AppError.badRequest("Choose a valid department", "INVALID_DEPARTMENT");

  try {
    return await prisma.$transaction(async (tx) => {
      let courseId = input.courseId;
      if (input.newCourseName) {
        const duplicate = await tx.course.findFirst({
          where: { departmentId: input.departmentId, name: { equals: input.newCourseName, mode: "insensitive" } },
          select: { id: true },
        });
        if (duplicate) throw AppError.conflict("This department already has a course with that name", "COURSE_NAME_TAKEN");
        const course = await tx.course.create({
          data: { departmentId: input.departmentId, name: input.newCourseName },
          select: { id: true },
        });
        courseId = course.id;
      }

      const course = await tx.course.findFirst({
        where: { id: courseId, departmentId: input.departmentId, isActive: true },
        select: { id: true },
      });
      if (!course) throw AppError.badRequest("Choose an active course from this department", "INVALID_COURSE");
      const entry = await tx.semesterCourse.create({
        data: { semesterId: input.semesterId, courseId: course.id },
        select: { id: true, semesterId: true, courseId: true },
      });
      await writeAuditLog(tx, { actorId: auth.userId, action: "CATALOG_ENTRY_CREATED", targetType: "CATALOG_ENTRY", targetId: entry.id, metadata: { semesterId: input.semesterId, departmentId: input.departmentId, courseId: course.id } });
      return entry;
    });
  } catch (error) {
    conflictIfUnique(error, "This course is already in the semester", "CATALOG_ENTRY_EXISTS");
  }
};

export const renameCatalogEntry = async (auth: AuthUser, id: string, input: RenameCatalogEntryInput) => {
  requirePlatformAdmin(auth);
  const entry = await requireEntry(id);
  const duplicate = await prisma.course.findFirst({
    where: { departmentId: entry.course.departmentId, id: { not: entry.courseId }, name: { equals: input.name, mode: "insensitive" } },
    select: { id: true },
  });
  if (duplicate) throw AppError.conflict("This department already has a course with that name", "COURSE_NAME_TAKEN");
  try {
    return await prisma.$transaction(async (tx) => {
      const course = await tx.course.update({ where: { id: entry.courseId }, data: { name: input.name }, select: { id: true, name: true } });
      await writeAuditLog(tx, { actorId: auth.userId, action: "CATALOG_ENTRY_RENAMED", targetType: "CATALOG_ENTRY", targetId: id, metadata: { courseId: course.id, name: course.name } });
      return { id: entry.id, courseId: course.id, courseName: course.name };
    });
  } catch (error) {
    conflictIfUnique(error, "This department already has a course with that name", "COURSE_NAME_TAKEN");
  }
};

export const removeCatalogEntry = async (auth: AuthUser, id: string) => {
  requirePlatformAdmin(auth);
  return prisma.$transaction(async (tx) => {
    const entry = await tx.semesterCourse.findUnique({ where: { id }, select: { id: true } });
    if (!entry) throw AppError.notFound("Catalog course not found", "CATALOG_ENTRY_NOT_FOUND");
    const files = await tx.resource.count({ where: { semesterCourseId: id, state: { not: "DELETED" } } });
    if (files > 0) throw AppError.conflict("Empty this course first (delete its files)", "CATALOG_ENTRY_HAS_FILES");
    await tx.category.deleteMany({ where: { semesterCourseId: id } });
    await tx.semesterCourseTeacher.deleteMany({ where: { semesterCourseId: id } });
    await tx.semesterCourse.delete({ where: { id } });
    await writeAuditLog(tx, { actorId: auth.userId, action: "CATALOG_ENTRY_REMOVED", targetType: "CATALOG_ENTRY", targetId: id });
    return { id };
  }, { isolationLevel: "Serializable" });
};

export const listTeacherCourses = async (auth: AuthUser) => {
  const teacher = requireTeacher(auth);
  const links = await prisma.semesterCourseTeacher.findMany({
    where: { teacherProfileId: teacher.id },
    orderBy: [{ semesterCourse: { semester: { number: "asc" } } }, { semesterCourse: { course: { name: "asc" } } }],
    include: {
      semesterCourse: {
        include: {
          semester: { select: { id: true, number: true, name: true } },
          course: { select: { id: true, name: true, departmentId: true, department: { select: { name: true } } } },
          _count: { select: { resources: { where: { uploaderId: auth.userId, state: { not: "DELETED" } } } } },
        },
      },
    },
  });
  return links.map(({ id, semesterCourse }) => ({
    id: semesterCourse.id,
    linkId: id,
    semesterId: semesterCourse.semester.id,
    semesterNumber: semesterCourse.semester.number,
    semesterName: semesterCourse.semester.name,
    courseId: semesterCourse.course.id,
    courseName: semesterCourse.course.name,
    departmentId: semesterCourse.course.departmentId,
    departmentName: semesterCourse.course.department.name,
    fileCount: semesterCourse._count.resources,
  }));
};

export const addTeacherCourse = async (auth: AuthUser, input: TeacherCourseInput) => {
  const teacher = requireTeacher(auth);
  if (!teacher.departmentIds.includes(input.departmentId)) {
    throw AppError.forbidden("You can only teach courses in your assigned departments", "TEACHER_DEPARTMENT_FORBIDDEN");
  }
  const entry = await prisma.semesterCourse.findFirst({
    where: { semesterId: input.semesterId, courseId: input.courseId, course: { departmentId: input.departmentId, isActive: true } },
    select: { id: true },
  });
  if (!entry) throw AppError.badRequest("This course is not in the selected semester and department catalog", "CATALOG_ENTRY_NOT_FOUND");
  try {
    const link = await prisma.semesterCourseTeacher.create({
      data: { semesterCourseId: entry.id, teacherProfileId: teacher.id },
      select: { id: true, semesterCourseId: true, teacherProfileId: true },
    });
    return { ...link, id: entry.id };
  } catch (error) {
    conflictIfUnique(error, "You already teach this course", "TEACHER_COURSE_EXISTS");
  }
};

export const removeTeacherCourse = async (auth: AuthUser, id: string) => {
  const teacher = requireTeacher(auth);
  const link = await prisma.semesterCourseTeacher.findFirst({ where: { semesterCourseId: id, teacherProfileId: teacher.id }, select: { id: true } });
  if (!link) throw AppError.notFound("Teacher course link not found", "TEACHER_COURSE_NOT_FOUND");
  const files = await prisma.resource.count({ where: { semesterCourseId: id, uploaderId: auth.userId, state: { not: "DELETED" } } });
  if (files > 0) throw AppError.conflict("Delete your files from this course first", "TEACHER_COURSE_HAS_FILES");
  await prisma.semesterCourseTeacher.delete({ where: { id: link.id } });
  return { id };
};

export const createCategory = async (auth: AuthUser, entryId: string, input: CreateCategoryInput) => {
  const entry = await requireEntry(entryId);
  const scope = await requireCrForEntry(auth, entry.course.departmentId);
  rejectSystemCategoryName(input.name);
  const duplicate = await prisma.category.findFirst({
    where: { semesterCourseId: entryId, collegeId: scope.collegeId, name: { equals: input.name, mode: "insensitive" } },
    select: { id: true },
  });
  if (duplicate) throw AppError.conflict("This category already exists in the course", "CATEGORY_NAME_TAKEN");
  try {
    return await prisma.category.create({
      data: { semesterCourseId: entryId, collegeId: scope.collegeId, name: input.name, createdById: auth.userId },
    });
  } catch (error) {
    conflictIfUnique(error, "This category already exists in the course", "CATEGORY_NAME_TAKEN");
  }
};

const getCategoryForCr = async (auth: AuthUser, entryId: string, categoryId: string) => {
  const entry = await requireEntry(entryId);
  const scope = await requireCrForEntry(auth, entry.course.departmentId);
  const category = await prisma.category.findFirst({ where: { id: categoryId, semesterCourseId: entryId } });
  if (!category) throw AppError.notFound("Category not found", "CATEGORY_NOT_FOUND");
  if (category.collegeId !== scope.collegeId) {
    throw AppError.forbidden("You cannot manage another college's category", "CATALOG_CATEGORY_SCOPE_FORBIDDEN");
  }
  if (category.isSystem || category.name.toLowerCase() === "sir's slides") {
    throw AppError.conflict("Sir's slides is a built-in category and cannot be changed", "SYSTEM_CATEGORY");
  }
  return category;
};

export const updateCategory = async (auth: AuthUser, entryId: string, categoryId: string, input: UpdateCategoryInput) => {
  const current = await getCategoryForCr(auth, entryId, categoryId);
  rejectSystemCategoryName(input.name);
  const duplicate = await prisma.category.findFirst({
    where: { semesterCourseId: entryId, collegeId: current.collegeId, id: { not: categoryId }, name: { equals: input.name, mode: "insensitive" } },
    select: { id: true },
  });
  if (duplicate) throw AppError.conflict("This category already exists in the course", "CATEGORY_NAME_TAKEN");
  try {
    return await prisma.category.update({ where: { id: categoryId }, data: { name: input.name } });
  } catch (error) {
    conflictIfUnique(error, "This category already exists in the course", "CATEGORY_NAME_TAKEN");
  }
};

export const deleteCategory = async (auth: AuthUser, entryId: string, categoryId: string) => {
  const category = await getCategoryForCr(auth, entryId, categoryId);
  return prisma.$transaction(async (tx) => {
    const files = await tx.resource.count({ where: { categoryId, state: { not: "DELETED" } } });
    if (files > 0) throw AppError.conflict("Only an empty category can be removed. Delete its files first.", "CATEGORY_HAS_FILES");
    await tx.resource.updateMany({ where: { categoryId }, data: { categoryId: null } });
    await tx.category.delete({ where: { id: category.id } });
    return { id: categoryId };
  });
};