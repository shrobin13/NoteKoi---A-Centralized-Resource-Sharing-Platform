import { createHash, randomUUID } from "node:crypto";
import type { Request } from "express";
import type { Readable } from "node:stream";
import type { Prisma } from "../../../generated/prisma/client.js";
import type { AudienceType, UploaderType } from "../../../generated/prisma/enums.js";
import { assertAndroidProtectedClient } from "../../lib/androidClient.js";
import { isClassRepresentative, isPlatformAdmin, type AuthUser } from "../../lib/authz.js";
import { writeAuditLog } from "../../lib/audit.js";
import { sendPushToUsers } from "../../lib/push.js";
import { config } from "../../config/index.js";
import {
  createResumableUploadSession,
  deleteDriveFile,
  openStoredFile,
  removeStoredFile,
  sha256,
  storeFile,
  storageDriver,
  verifyUploadedDriveFile,
  type StoredObject,
  type VerifiedDriveFile,
} from "../../lib/drive.js";
import { prisma } from "../../lib/prisma.js";
import { redis } from "../../lib/redis.js";
import {
  buildOwnUploadsWhere,
  buildReadableResourceWhere,
  buildVisibilityWhere,
  moderatesResource,
  type Viewer,
} from "../../lib/visibility.js";
import { buildPageMeta, resolvePageSkip, type PagedItems } from "../../utils/pagination.js";
import { AppError } from "../../utils/AppError.js";
import { findModeratable } from "../moderation/moderation.service.js";
import { notifyUsers } from "../notification/notification.service.js";
import type {
  ResourceDetail,
  ResourceListItem,
  ResourceListResult,
  ResourceStatsResponse,
  ResourceUploadResult,
  ResourceVersionHistoryItem,
  ResourceVersionUploadResult,
  ResourceVersionView,
} from "./resource.interface.js";
import type {
  EditResourceMetadataInput,
  ListOwnResourcesQuery,
  ListResourcesQuery,
  AddResourceGrantsInput,
  BrowseCoursesQuery,
  BrowseFilesQuery,
  BrowseSemestersQuery,
  ChangeResourceVisibilityInput,
  CompleteUploadInput,
  InitUploadInput,
  PublishResourceInput,
  ShareResourcesInput,
  UploadResourceInput,
} from "./resource.validation.js";

/**
 * S3-B3 — uploading a resource.
 *
 * The file is stored first, then `PhysicalFile` + `Resource` + `ResourceVersion`
 * v1 (+ `ResourceBatchGrant` rows for PERMITTED) are written in one transaction.
 * If that transaction fails the freshly stored bytes are deleted again, so the
 * file host never keeps an orphan (playbook §10, S3-B3).
 */

/** What the caller's role allows at upload time (playbook §10 role table). */
interface UploadPolicy {
  uploaderType: UploaderType;
  allowedAudiences: readonly AudienceType[];
  defaultAudience: AudienceType;
  state: "PENDING" | "APPROVED";
  collegeId: string | null;
  isStudent: boolean;
  /** A student's own batch; `null` for teachers and Platform Admins. */
  sessionId: string | null;
}

type TeacherProfile = Extract<NonNullable<AuthUser["profile"]>, { kind: "teacher" }>;

const STUDENT_AUDIENCES = ["COLLEGE"] as const;
const CR_AUDIENCES = ["COLLEGE", "PLATFORM"] as const;
const TEACHER_AUDIENCES = ["PRIVATE", "PERMITTED", "PLATFORM"] as const;
const ADMIN_AUDIENCES = ["PRIVATE", "COLLEGE", "PERMITTED", "PLATFORM"] as const;

const uploadPolicy = (auth: AuthUser): UploadPolicy => {
  if (isPlatformAdmin(auth.roles)) {
    return {
      uploaderType: "ADMIN",
      allowedAudiences: ADMIN_AUDIENCES,
      defaultAudience: "PRIVATE",
      state: "APPROVED",
      // A Platform Admin has no profile, so `collegeId` comes from the form.
      collegeId: null,
      isStudent: false,
      sessionId: null,
    };
  }

  const profile = auth.profile;

  if (!profile) {
    throw AppError.forbidden("Only a student, teacher or Platform Admin can upload", "FORBIDDEN_ROLE");
  }

  if (profile.verificationStatus !== "ACTIVE") {
    throw AppError.forbidden(
      "Your registration is not verified yet. Ask your CR (students) or Sub Admin (teachers) to approve it.",
      "PROFILE_NOT_ACTIVE",
    );
  }

  if (profile.kind === "student") {
    const representative = isClassRepresentative(auth.roles);

    return {
      uploaderType: "STUDENT",
      allowedAudiences: representative ? CR_AUDIENCES : STUDENT_AUDIENCES,
      defaultAudience: "COLLEGE",
      // A CR / Co-CR upload skips the queue (A.4); a regular student's does not.
      state: representative ? "APPROVED" : "PENDING",
      collegeId: profile.collegeId,
      isStudent: true,
      sessionId: profile.sessionId,
    };
  }

  return {
    uploaderType: "TEACHER",
    allowedAudiences: TEACHER_AUDIENCES,
    defaultAudience: "PRIVATE",
    state: "APPROVED",
    collegeId: profile.collegeId,
    isStudent: false,
    sessionId: null,
  };
};

const audienceNotAllowed = (policy: UploadPolicy): AppError =>
  policy.isStudent
    ? AppError.forbidden(
        "Students can only post to their own college. Only a CR or Co-CR may publish to the platform.",
        "AUDIENCE_NOT_ALLOWED",
      )
    : AppError.forbidden("Teachers can upload as PRIVATE, PERMITTED or PLATFORM", "AUDIENCE_NOT_ALLOWED");

interface UploadContext {
  collegeId: string;
  departmentId: string;
  courseId: string;
  semesterCourseId: string | null;
  categoryId: string | null;
  audience: AudienceType;
  state: "PENDING" | "APPROVED";
  /** Batches the resource is shared with; non-empty only for PERMITTED. */
  sessionIds: string[];
  policy: UploadPolicy;
}

/** Every scope rule that needs the database, with the message the user sees. */
const resolveUploadContext = async (
  auth: AuthUser,
  input: UploadResourceInput,
): Promise<UploadContext> => {
  const policy = uploadPolicy(auth);
  const course = await prisma.course.findUnique({
    where: { id: input.courseId },
    select: {
      id: true,
      isActive: true,
      departmentId: true,
      department: { select: { isActive: true } },
    },
  });

  if (!course) {
    throw AppError.notFound("Course not found", "COURSE_NOT_FOUND");
  }

  if (!course.isActive) {
    throw AppError.badRequest("This course is deactivated", "COURSE_INACTIVE");
  }

  if (!course.department.isActive) {
    throw AppError.badRequest("This department is deactivated", "DEPARTMENT_INACTIVE");
  }

  const profile = auth.profile;

  if (policy.isStudent && (profile?.kind !== "student" || course.departmentId !== profile.departmentId)) {
    throw AppError.badRequest("Pick a course of your own department", "INVALID_COURSE");
  }

  if (
    policy.uploaderType === "TEACHER" &&
    (profile?.kind !== "teacher" || !profile.departmentIds.includes(course.departmentId))
  ) {
    throw AppError.badRequest("Pick a course of one of your departments", "INVALID_COURSE");
  }

  const collegeId = policy.collegeId ?? input.collegeId;

  if (!collegeId) {
    throw AppError.badRequest(
      "A Platform Admin must choose the college the resource belongs to",
      "COLLEGE_REQUIRED",
    );
  }

  const collegeDepartment = await prisma.collegeDepartment.findUnique({
    where: { unique_college_department: { collegeId, departmentId: course.departmentId } },
    select: { college: { select: { isActive: true } } },
  });

  if (!collegeDepartment) {
    throw AppError.badRequest("That college does not offer this course's department", "INVALID_COLLEGE");
  }

  if (!collegeDepartment.college.isActive) {
    throw AppError.badRequest("That college is deactivated", "COLLEGE_INACTIVE");
  }

  let semesterCourseId: string | null = null;
  let categoryId: string | null = null;
  if (input.semesterCourseId) {
    const placement = await prisma.semesterCourse.findUnique({
      where: { id: input.semesterCourseId },
      select: {
        id: true,
        courseId: true,
        teacherLinks: {
          where: profile?.kind === "teacher" ? { teacherProfileId: profile.id } : undefined,
          select: { id: true },
        },
      },
    });
    if (!placement || placement.courseId !== course.id || (profile?.kind === "teacher" && placement.teacherLinks.length === 0)) {
      throw AppError.badRequest("Choose a semester course that matches this resource", "INVALID_SEMESTER_COURSE");
    }
    semesterCourseId = placement.id;
    if (input.categoryId) {
      if (profile?.kind === "teacher") {
        throw AppError.badRequest("Teacher uploads appear in Sir's slides", "TEACHER_CATEGORY_FORBIDDEN");
      }
      const category = await prisma.category.findFirst({
        where: { id: input.categoryId, semesterCourseId: placement.id, collegeId, isSystem: false },
        select: { id: true },
      });
      if (!category) throw AppError.badRequest("Choose a category in this semester course", "INVALID_CATEGORY");
      categoryId = category.id;
    }
  } else if (input.categoryId) {
    throw AppError.badRequest("Choose a semester course before selecting a category", "INVALID_CATEGORY");
  }

  const audience = input.audience ?? policy.defaultAudience;

  if (!policy.allowedAudiences.includes(audience)) {
    throw audienceNotAllowed(policy);
  }

  const sessionIds = [...new Set(input.sessionIds ?? [])];

  if (sessionIds.length > 0) {
    if (audience !== "PERMITTED") {
      throw AppError.badRequest("Only a PERMITTED resource is shared with batches", "INVALID_SESSIONS");
    }

    const sessions = await prisma.session.findMany({
      where: { id: { in: sessionIds }, departmentId: course.departmentId, isActive: true },
      select: { id: true },
    });

    if (sessions.length !== sessionIds.length) {
      throw AppError.badRequest(
        "Every batch must be an active session of the resource's department",
        "INVALID_SESSIONS",
      );
    }
  }

  return {
    collegeId,
    departmentId: course.departmentId,
    courseId: course.id,
    semesterCourseId,
    categoryId,
    audience,
    state: policy.state,
    sessionIds,
    policy,
  };
};

const detailSelect = {
  id: true,
  title: true,
  description: true,
  tags: true,
  resourceType: true,
  audience: true,
  isProtected: true,
  folderId: true,
  state: true,
  uploaderType: true,
  collegeId: true,
  departmentId: true,
  courseId: true,
  sessionId: true,
  currentVersionId: true,
  createdAt: true,
  updatedAt: true,
  uploader: { select: { id: true, name: true } },
  college: { select: { id: true, name: true } },
  department: { select: { id: true, name: true } },
  course: { select: { id: true, name: true } },
  session: { select: { id: true, name: true } },
  versions: {
    orderBy: { versionNo: "asc" },
    select: {
      id: true,
      versionNo: true,
      state: true,
      rejectionReason: true,
      createdAt: true,
      physicalFile: { select: { mimeType: true, sizeBytes: true } },
    },
  },
  batchGrants: { select: { sessionId: true, session: { select: { name: true } } } },
} as const;

type DetailRow = Prisma.ResourceGetPayload<{ select: typeof detailSelect }>;

const parseTags = (tags: string | null): string[] =>
  tags
    ? tags
        .split(",")
        .map((tag) => tag.trim())
        .filter((tag) => tag.length > 0)
    : [];

const toVersionView = (version: DetailRow["versions"][number]): ResourceVersionView => ({
  id: version.id,
  versionNo: version.versionNo,
  state: version.state,
  rejectionReason: version.rejectionReason,
  createdAt: version.createdAt.toISOString(),
  mimeType: version.physicalFile?.mimeType ?? null,
  sizeBytes: version.physicalFile ? Number(version.physicalFile.sizeBytes) : null,
});

export const toResourceDetail = (row: DetailRow): ResourceDetail => ({
  id: row.id,
  title: row.title,
  description: row.description,
  tags: parseTags(row.tags),
  resourceType: row.resourceType,
  audience: row.audience,
  isProtected: row.isProtected,
  folderId: row.folderId,
  state: row.state,
  uploaderType: row.uploaderType,
  collegeId: row.collegeId,
  departmentId: row.departmentId,
  courseId: row.courseId,
  sessionId: row.sessionId,
  createdAt: row.createdAt.toISOString(),
  updatedAt: row.updatedAt.toISOString(),
  uploader: row.uploader,
  college: row.college,
  department: row.department,
  course: row.course,
  session: row.session,
  currentVersionId: row.currentVersionId,
  versions: row.versions.map(toVersionView),
  grants: row.batchGrants.map((grant) => ({
    sessionId: grant.sessionId,
    sessionName: grant.session.name,
  })),
});

/** The multipart file, as `singleFile()` leaves it on the request. */
export interface UploadedFile {
  buffer: Buffer;
  originalname: string;
  mimetype: string;
  size: number;
}

const storageUnavailable = (): AppError =>
  AppError.serviceUnavailable(
    "The file could not be stored. Please retry in a moment.",
    "STORAGE_UNAVAILABLE",
  );

const PROTECTED_ALLOWED_MIMES = new Set(["application/pdf", "image/png", "image/jpeg"]);

const assertProtectedCompatibleMime = (mimeType: string | null | undefined): void => {
  if (!mimeType || !PROTECTED_ALLOWED_MIMES.has(mimeType)) {
    throw AppError.badRequest(
      "Protected resources only support PDF, PNG, and JPG files",
      "VALIDATION_ERROR",
    );
  }
};

const canManagePersonalFolders = (auth: AuthUser): boolean =>
  isPlatformAdmin(auth.roles) || (auth.type === "TEACHER" && auth.profile?.kind === "teacher");

const assertPersonalFolderAllowed = (auth: AuthUser, folderId: string | null | undefined): void => {
  if (folderId !== undefined && folderId !== null && !canManagePersonalFolders(auth)) {
    throw AppError.forbidden(
      "Only teachers and Platform Admins can assign personal folders",
      "FORBIDDEN_ROLE",
    );
  }
};

const ensureOwnedActiveFolder = async (userId: string, folderId: string): Promise<void> => {
  const folder = await prisma.folder.findFirst({
    where: { id: folderId, ownerId: userId, state: "ACTIVE" },
    select: { id: true },
  });
  if (!folder) {
    throw AppError.badRequest("Select an active personal folder you own", "INVALID_FOLDER");
  }
};

export const initUploadSession = async (
  auth: AuthUser,
  input: InitUploadInput,
  origin?: string,
): Promise<{ mode: "DIRECT_DRIVE" | "MULTIPART_FALLBACK"; uploadSessionId: string; sessionUri?: string }> => {
  const policy = uploadPolicy(auth);

  let isProtected = Boolean(input.isProtected);
  if (input.resourceId) {
    const existing = await prisma.resource.findFirst({
      where: { id: input.resourceId, uploaderId: auth.userId, deletedAt: null, state: { not: "DELETED" } },
      select: { id: true, isProtected: true },
    });
    if (!existing) {
      throw AppError.notFound("Resource not found or not owned by you", "RESOURCE_NOT_FOUND");
    }
    if (existing.isProtected) {
      isProtected = true;
    }
  }

  if (isProtected) {
    assertProtectedCompatibleMime(input.mimeType);
  }

  const uploadSessionId = randomUUID();
  const ticketData = {
    userId: auth.userId,
    fileName: input.fileName,
    mimeType: input.mimeType,
    sizeBytes: input.sizeBytes,
    isProtected,
    resourceId: input.resourceId ?? null,
  };

  await redis.set(`notekoi:upload:session:${uploadSessionId}`, JSON.stringify(ticketData), "EX", 3600);

  if (storageDriver() === "GOOGLE_DRIVE") {
    const sessionUri = await createResumableUploadSession({
      fileName: input.fileName,
      mimeType: input.mimeType,
      sizeBytes: input.sizeBytes,
      origin,
    });
    return { mode: "DIRECT_DRIVE", uploadSessionId, sessionUri };
  }

  return { mode: "MULTIPART_FALLBACK", uploadSessionId };
};

export const completeUploadSession = async (
  auth: AuthUser,
  input: CompleteUploadInput,
): Promise<ResourceDetail> => {
  const ticketKey = `notekoi:upload:session:${input.uploadSessionId}`;
  const rawTicket = await redis.getdel(ticketKey);

  if (!rawTicket) {
    throw AppError.badRequest("Upload session expired or invalid", "SESSION_EXPIRED");
  }

  const ticket = JSON.parse(rawTicket) as {
    userId: string;
    fileName: string;
    mimeType: string;
    sizeBytes: number;
    isProtected: boolean;
    resourceId: string | null;
  };

  if (ticket.userId !== auth.userId) {
    throw AppError.badRequest("Unauthorized upload session", "SESSION_UNAUTHORIZED");
  }

  const isDrive = storageDriver() === "GOOGLE_DRIVE";
  if (input.folderId !== undefined && input.folderId !== null) {
    try {
      assertPersonalFolderAllowed(auth, input.folderId);
    } catch (err) {
      if (isDrive && input.driveFileId) {
        await deleteDriveFile(input.driveFileId).catch(() => undefined);
      }
      throw err;
    }
  }

  let verifiedFile: VerifiedDriveFile | null = null;

  if (isDrive) {
    if (!input.driveFileId) {
      throw AppError.badRequest("driveFileId is required for Direct-to-Drive uploads", "DRIVE_FILE_ID_REQUIRED");
    }

    try {
      verifiedFile = await verifyUploadedDriveFile(input.driveFileId);
    } catch (err) {
      if (input.driveFileId) {
        await deleteDriveFile(input.driveFileId).catch(() => undefined);
      }
      throw AppError.badRequest(
        `Uploaded file verification failed: ${err instanceof Error ? err.message : String(err)}`,
        "DRIVE_VERIFICATION_FAILED",
      );
    }

    if (verifiedFile.size <= 0 || verifiedFile.size > 50 * 1024 * 1024) {
      await deleteDriveFile(input.driveFileId).catch(() => undefined);
      throw AppError.badRequest("Uploaded file size out of bounds (must be >0 and <= 50 MB)", "INVALID_FILE_SIZE");
    }

    if (ticket.isProtected) {
      assertProtectedCompatibleMime(verifiedFile.mimeType);
    }
  }

  // Branch 1: New Version for Existing Resource
  if (ticket.resourceId) {
    const resourceId = ticket.resourceId;
    const resource = await prisma.resource.findFirst({
      where: { id: resourceId, uploaderId: auth.userId, deletedAt: null, state: { not: "DELETED" } },
      select: {
        id: true,
        state: true,
        isProtected: true,
        currentVersionId: true,
        currentVersion: { select: { state: true } },
      },
    });

    if (!resource) {
      if (input.driveFileId && isDrive) await deleteDriveFile(input.driveFileId).catch(() => undefined);
      throw resourceNotFound();
    }

    const policy = uploadPolicy(auth);
    const contentHash = isDrive && verifiedFile
      ? (verifiedFile.sha256Checksum ?? verifiedFile.md5Checksum ?? input.driveFileId!)
      : sha256(Buffer.from(input.driveFileId ?? randomUUID()));

    const existingFile = await prisma.physicalFile.findUnique({
      where: { contentHash },
      select: { id: true },
    });

    const physicalFileId = existingFile?.id ?? randomUUID();

    try {
      const result = await prisma.$transaction(async (tx) => {
        if (!existingFile && isDrive && input.driveFileId) {
          await tx.physicalFile.create({
            data: {
              id: physicalFileId,
              contentHash,
              sizeBytes: BigInt(verifiedFile?.size ?? ticket.sizeBytes),
              mimeType: verifiedFile?.mimeType ?? ticket.mimeType,
              storageProvider: "GOOGLE_DRIVE",
              driveFileId: input.driveFileId,
              driveFolderId: config.drive.rootFolderId,
            },
          });
        }

        const latest = await tx.resourceVersion.findFirst({
          where: { resourceId },
          orderBy: { versionNo: "desc" },
          select: { versionNo: true },
        });

        const nextVersionNo = (latest?.versionNo ?? 0) + 1;
        const versionState = policy.state;

        const newVersion = await tx.resourceVersion.create({
          data: {
            resourceId,
            versionNo: nextVersionNo,
            physicalFileId,
            state: versionState,
            uploadedById: auth.userId,
          },
        });

        if (policy.state === "APPROVED") {
          await tx.resourceVersion.updateMany({
            where: { resourceId, versionNo: { lt: nextVersionNo }, state: "APPROVED" },
            data: { state: "SUPERSEDED" },
          });

          await tx.resource.update({
            where: { id: resourceId },
            data: { currentVersionId: newVersion.id, state: "APPROVED", updatedAt: new Date() },
          });
        }

        const updated = await tx.resource.findUniqueOrThrow({ where: { id: resourceId }, select: detailSelect });
        return toResourceDetail(updated);
      });

      if (result.uploaderType === "TEACHER" && result.state === "APPROVED") {
        try {
          const grants = await prisma.resourceBatchGrant.findMany({
            where: { resourceId: result.id },
            select: { sessionId: true },
          });

          const targetSessionIds = grants.map((g) => g.sessionId);
          if (result.sessionId) targetSessionIds.push(result.sessionId);

          if (targetSessionIds.length > 0) {
            const students = await prisma.studentProfile.findMany({
              where: { sessionId: { in: targetSessionIds }, verificationStatus: "ACTIVE" },
              select: { userId: true },
            });

            const studentUserIds = Array.from(new Set(students.map((s) => s.userId)));

            if (studentUserIds.length > 0) {
              await prisma.notification.createMany({
                data: studentUserIds.map((userId) => ({
                  userId,
                  type: "RESOURCE_UPDATED",
                  payload: {
                    resourceId: result.id,
                    resourceTitle: result.title,
                  },
                })),
              });

              await sendPushToUsers(studentUserIds, {
                title: "Lecture updated",
                body: `${result.uploader.name} updated "${result.title}"`,
                data: { resourceId: result.id, type: "RESOURCE_UPDATED" },
              });
            }
          }
        } catch (e) {
          console.error("Failed to send update notification:", e);
        }
      }

      return result;
    } catch (err) {
      if (input.driveFileId && isDrive) {
        await deleteDriveFile(input.driveFileId).catch(() => undefined);
      }
      throw err;
    }
  }

  // Branch 2: Brand New Resource
  if (!input.title || !input.resourceType || !input.courseId) {
    if (input.driveFileId && isDrive) await deleteDriveFile(input.driveFileId).catch(() => undefined);
    throw AppError.badRequest("title, resourceType, and courseId are required to complete a new resource upload", "VALIDATION_ERROR");
  }

  const uploadInput: UploadResourceInput = {
    title: input.title,
    description: input.description,
    tags: input.tags,
    resourceType: input.resourceType,
    audience: input.audience,
    isProtected: ticket.isProtected,
    folderId: input.folderId,
    courseId: input.courseId,
    semesterCourseId: input.semesterCourseId,
    categoryId: input.categoryId,
    collegeId: input.collegeId,
    sessionIds: input.sessionIds,
  };

  if (uploadInput.folderId) {
    try {
      assertPersonalFolderAllowed(auth, uploadInput.folderId);
      await ensureOwnedActiveFolder(auth.userId, uploadInput.folderId);
    } catch (err) {
      if (input.driveFileId && isDrive) await deleteDriveFile(input.driveFileId).catch(() => undefined);
      throw err;
    }
  }

  const context = await resolveUploadContext(auth, uploadInput);
  const contentHash = isDrive && verifiedFile
    ? (verifiedFile.sha256Checksum ?? verifiedFile.md5Checksum ?? input.driveFileId!)
    : sha256(Buffer.from(input.driveFileId ?? randomUUID()));

  const existingFile = await prisma.physicalFile.findUnique({
    where: { contentHash },
    select: { id: true },
  });

  const physicalFileId = existingFile?.id ?? randomUUID();
  const versionState = context.state === "APPROVED" ? "APPROVED" : "PENDING";

  try {
    const created = await prisma.$transaction(async (tx) => {
      if (!existingFile && isDrive && input.driveFileId) {
        await tx.physicalFile.create({
          data: {
            id: physicalFileId,
            contentHash,
            sizeBytes: BigInt(verifiedFile?.size ?? ticket.sizeBytes),
            mimeType: verifiedFile?.mimeType ?? ticket.mimeType,
            storageProvider: "GOOGLE_DRIVE",
            driveFileId: input.driveFileId,
            driveFolderId: config.drive.rootFolderId,
          },
        });
      }

      const resource = await tx.resource.create({
        data: {
          uploaderId: auth.userId,
          uploaderType: context.policy.uploaderType,
          collegeId: context.collegeId,
          departmentId: context.departmentId,
          courseId: context.courseId,
          semesterCourseId: context.semesterCourseId,
          categoryId: context.categoryId,
          sessionId: context.policy.sessionId,
          title: uploadInput.title,
          description: uploadInput.description ?? null,
          tags: uploadInput.tags && uploadInput.tags.length > 0 ? uploadInput.tags.join(",") : null,
          resourceType: uploadInput.resourceType,
          audience: context.audience,
          isProtected: Boolean(ticket.isProtected),
          folderId: uploadInput.folderId ?? null,
          state: context.state,
        },
        select: { id: true },
      });

      const version = await tx.resourceVersion.create({
        data: {
          resourceId: resource.id,
          versionNo: 1,
          physicalFileId,
          state: versionState,
          uploadedById: auth.userId,
        },
        select: { id: true },
      });

      await tx.resource.update({
        where: { id: resource.id },
        data: { currentVersionId: version.id },
      });

      if (context.audience === "PERMITTED" && context.sessionIds.length > 0) {
        await tx.resourceBatchGrant.createMany({
          data: context.sessionIds.map((sessionId) => ({
            resourceId: resource.id,
            sessionId,
            collegeId: context.collegeId,
            departmentId: context.departmentId,
            grantedById: auth.userId,
          })),
        });
      }

      return tx.resource.findUniqueOrThrow({ where: { id: resource.id }, select: detailSelect });
    });

    return toResourceDetail(created);
  } catch (err) {
    if (input.driveFileId && isDrive) {
      await deleteDriveFile(input.driveFileId).catch(() => undefined);
    }
    throw err;
  }
};

/** S3-B3 — `POST /api/v1/resources` (multipart: fields + `file`). */
export const uploadResource = async (
  auth: AuthUser,
  input: UploadResourceInput,
  file: UploadedFile | undefined,
): Promise<ResourceUploadResult> => {
  if (!file) {
    throw AppError.badRequest("Attach the file to upload", "FILE_REQUIRED");
  }

  if (input.isProtected) {
    assertProtectedCompatibleMime(file.mimetype);
  }
  assertPersonalFolderAllowed(auth, input.folderId);
  if (input.folderId) {
    await ensureOwnedActiveFolder(auth.userId, input.folderId);
  }

  const context = await resolveUploadContext(auth, input);
  const contentHash = sha256(file.buffer);

  // Dedup (A.12): identical bytes reuse the existing PhysicalFile row.
  const existingFile = await prisma.physicalFile.findUnique({
    where: { contentHash },
    select: { id: true },
  });

  let physicalFileId = existingFile?.id ?? null;
  let stored: StoredObject | null = null;

  if (!physicalFileId) {
    const newFileId = randomUUID();

    try {
      stored = await storeFile({
        buffer: file.buffer,
        fileName: file.originalname,
        mimeType: file.mimetype,
        fileId: newFileId,
      });
    } catch {
      throw storageUnavailable();
    }

    physicalFileId = newFileId;
  }

  const storedFile = stored;
  const storedFileId = physicalFileId;
  const versionState = context.state === "APPROVED" ? "APPROVED" : "PENDING";

  try {
    const created = await prisma.$transaction(async (tx) => {
      if (storedFile) {
        await tx.physicalFile.create({
          data: {
            id: storedFileId as string,
            contentHash,
            sizeBytes: BigInt(file.size),
            mimeType: file.mimetype,
            storageProvider: storedFile.provider,
            driveFileId: storedFile.provider === "GOOGLE_DRIVE" ? storedFile.fileId : null,
            driveFolderId: storedFile.folderId,
            driveWebViewLink: storedFile.webViewLink,
            driveWebContentLink: storedFile.webContentLink,
          },
        });
      }

      const resource = await tx.resource.create({
        data: {
          uploaderId: auth.userId,
          uploaderType: context.policy.uploaderType,
          collegeId: context.collegeId,
          departmentId: context.departmentId,
          courseId: context.courseId,
          semesterCourseId: context.semesterCourseId,
          categoryId: context.categoryId,
          sessionId: context.policy.sessionId,
          title: input.title,
          description: input.description ?? null,
          tags: input.tags && input.tags.length > 0 ? input.tags.join(",") : null,
          resourceType: input.resourceType,
          audience: context.audience,
          isProtected: Boolean(input.isProtected),
          folderId: input.folderId ?? null,
          state: context.state,
        },
        select: { id: true },
      });

      const version = await tx.resourceVersion.create({
        data: {
          resourceId: resource.id,
          versionNo: 1,
          physicalFileId: storedFileId,
          state: versionState,
          uploadedById: auth.userId,
        },
        select: { id: true },
      });

      await tx.resource.update({
        where: { id: resource.id },
        data: { currentVersionId: version.id },
      });

      if (context.audience === "PERMITTED" && context.sessionIds.length > 0) {
        await tx.resourceBatchGrant.createMany({
          data: context.sessionIds.map((sessionId) => ({
            resourceId: resource.id,
            sessionId,
            collegeId: context.collegeId,
            departmentId: context.departmentId,
            grantedById: auth.userId,
          })),
        });
      }

      return tx.resource.findUniqueOrThrow({ where: { id: resource.id }, select: detailSelect });
    });

    return { ...toResourceDetail(created), deduplicated: Boolean(existingFile) };
  } catch (error) {
    // The DB write failed after the bytes were stored, so drop them again.
    if (storedFile && storedFileId) {
      await removeStoredFile({
        storageProvider: storedFile.provider,
        driveFileId: storedFile.provider === "GOOGLE_DRIVE" ? storedFile.fileId : null,
        id: storedFileId,
      }).catch(() => undefined);
    }

    throw error;
  }
};

const resourceNotFound = (): AppError => AppError.notFound("Resource not found", "RESOURCE_NOT_FOUND");

export const deleteResourceAsCr = async (auth: AuthUser, id: string): Promise<ResourceDetail> => {
  if (auth.profile?.kind === "teacher") {
    requirePublisher(auth);
    const owned = await prisma.resource.findFirst({
      where: { id, uploaderId: auth.userId, uploaderType: "TEACHER", state: { not: "DELETED" }, deletedAt: null },
      select: { id: true, title: true, audience: true },
    });
    if (!owned) throw resourceNotFound();
    return prisma.$transaction(async (tx) => {
      const deleted = await tx.resource.update({
        where: { id },
        data: { state: "DELETED", deletedAt: new Date(), deletedById: auth.userId, semesterCourseId: null, categoryId: null },
        select: detailSelect,
      });
      await writeAuditLog(tx, {
        actorId: auth.userId,
        action: "TEACHER_RESOURCE_DELETED",
        targetType: "RESOURCE",
        targetId: id,
        metadata: { audience: owned.audience, title: owned.title },
      });
      return toResourceDetail(deleted);
    });
  }

  if (auth.profile?.kind !== "student" || auth.profile.verificationStatus !== "ACTIVE" || !isClassRepresentative(auth.roles)) {
    throw AppError.forbidden("Only an active CR or Co-CR can delete shared files", "FORBIDDEN_ROLE");
  }
  const resource = await prisma.resource.findUnique({
    where: { id },
    select: { id: true, uploaderType: true, collegeId: true, departmentId: true, sessionId: true, state: true },
  });
  if (!resource || resource.state === "DELETED") throw resourceNotFound();
  if (resource.uploaderType === "TEACHER") {
    throw AppError.forbidden("A CR cannot delete a teacher's file", "TEACHER_RESOURCE_DELETE_FORBIDDEN");
  }
  const inScope = auth.roles.some((role) =>
    (role.role === "CR" || role.role === "CO_CR") && role.collegeId === resource.collegeId &&
    role.departmentId === resource.departmentId && role.sessionId === resource.sessionId,
  );
  if (
    !inScope || auth.profile.collegeId !== resource.collegeId || auth.profile.departmentId !== resource.departmentId ||
    auth.profile.sessionId !== resource.sessionId
  ) {
    throw AppError.forbidden("This file is outside your CR college, department and session", "RESOURCE_SCOPE_FORBIDDEN");
  }
  const deleted = await prisma.resource.update({
    where: { id },
    data: { state: "DELETED", deletedAt: new Date(), deletedById: auth.userId, semesterCourseId: null, categoryId: null },
    select: detailSelect,
  });
  return toResourceDetail(deleted);
};

/** S3-B7 — uploader-only metadata edits; scope and state are never writable here. */
export const editResourceMetadata = async (
  auth: AuthUser,
  id: string,
  input: EditResourceMetadataInput,
): Promise<ResourceDetail> => {
  const owned = await prisma.resource.findFirst({
    where: { id, uploaderId: auth.userId, deletedAt: null, state: { not: "DELETED" } },
    select: {
      id: true,
      collegeId: true,
      departmentId: true,
      courseId: true,
      sessionId: true,
      uploaderType: true,
      semesterCourseId: true,
      categoryId: true,
      isProtected: true,
      currentVersionId: true,
      currentVersion: { select: { physicalFile: { select: { mimeType: true } } } },
    },
  });

  if (!owned) throw resourceNotFound();

  if (input.isProtected === true && !owned.isProtected) {
    assertProtectedCompatibleMime(owned.currentVersion?.physicalFile?.mimeType);
  }
  assertPersonalFolderAllowed(auth, input.folderId);
  if (typeof input.folderId === "string") {
    await ensureOwnedActiveFolder(auth.userId, input.folderId);
  }

  const nextSemesterCourseId = input.semesterCourseId === undefined ? owned.semesterCourseId : input.semesterCourseId;
  const nextCategoryId = input.categoryId === undefined ? owned.categoryId : input.categoryId;
  const placementChanged = nextSemesterCourseId !== owned.semesterCourseId || nextCategoryId !== owned.categoryId;
  let nextCourseId = owned.courseId;

  if (nextSemesterCourseId) {
    const placement = await prisma.semesterCourse.findFirst({
      where: {
        id: nextSemesterCourseId,
        course: { departmentId: owned.departmentId },
        ...(auth.profile?.kind === "teacher" ? { teacherLinks: { some: { teacherProfileId: auth.profile.id } } } : {}),
      },
      select: { id: true, courseId: true },
    });
    if (!placement) throw AppError.badRequest("Choose a course in your own department", "INVALID_SEMESTER_COURSE");
    nextCourseId = placement.courseId;

    if (nextCategoryId) {
      if (owned.uploaderType === "TEACHER") {
        throw AppError.badRequest("Teacher uploads appear in Sir's slides", "TEACHER_CATEGORY_FORBIDDEN");
      }
      const category = await prisma.category.findFirst({
        where: { id: nextCategoryId, semesterCourseId: placement.id, collegeId: owned.collegeId, isSystem: false },
        select: { id: true },
      });
      if (!category) throw AppError.badRequest("Choose a category from the selected course", "INVALID_CATEGORY");
    }
  } else if (nextCategoryId) {
    throw AppError.badRequest("Choose a course before selecting a category", "INVALID_CATEGORY");
  }

  const updated = await prisma.$transaction(async (tx) => {
    if (placementChanged && owned.currentVersionId) {
      await tx.resourceVersion.updateMany({
        where: { id: owned.currentVersionId, resourceId: id, state: { in: ["APPROVED", "REJECTED", "IN_REVIEW", "PENDING"] } },
        data: { state: "PENDING", rejectionReason: null },
      });
    }

    return tx.resource.update({
      where: { id },
      data: {
        ...(input.title !== undefined ? { title: input.title } : {}),
        ...(input.description !== undefined ? { description: input.description || null } : {}),
        ...(input.tags !== undefined ? { tags: input.tags.length > 0 ? input.tags.join(",") : null } : {}),
        ...(input.resourceType !== undefined ? { resourceType: input.resourceType } : {}),
        ...(input.isProtected !== undefined ? { isProtected: input.isProtected } : {}),
        ...(input.folderId !== undefined ? { folderId: input.folderId } : {}),
        ...(placementChanged ? { semesterCourseId: nextSemesterCourseId, categoryId: nextCategoryId, courseId: nextCourseId, state: "PENDING" as const } : {}),
      },
      select: detailSelect,
    });
  });

  return toResourceDetail(updated);
};

/** S3-B7 — uploader-only version upload; an approved current version stays live during student review. */
export const uploadResourceVersion = async (
  auth: AuthUser,
  id: string,
  file: UploadedFile | undefined,
): Promise<ResourceVersionUploadResult> => {
  if (!file) throw AppError.badRequest("Attach the file to upload", "FILE_REQUIRED");

  const resource = await prisma.resource.findFirst({
    where: { id, uploaderId: auth.userId, deletedAt: null, state: { not: "DELETED" } },
    select: {
      id: true,
      state: true,
      isProtected: true,
      currentVersionId: true,
      currentVersion: { select: { state: true } },
    },
  });

  if (!resource) throw resourceNotFound();
  if (resource.isProtected) {
    assertProtectedCompatibleMime(file.mimetype);
  }

  const policy = uploadPolicy(auth);
  const contentHash = sha256(file.buffer);
  const existingFile = await prisma.physicalFile.findUnique({
    where: { contentHash },
    select: { id: true },
  });

  let physicalFileId = existingFile?.id ?? null;
  let stored: StoredObject | null = null;

  if (!physicalFileId) {
    const newFileId = randomUUID();

    try {
      stored = await storeFile({
        buffer: file.buffer,
        fileName: file.originalname,
        mimeType: file.mimetype,
        fileId: newFileId,
      });
    } catch {
      throw storageUnavailable();
    }

    physicalFileId = newFileId;
  }

  const storedFile = stored;
  const storedFileId = physicalFileId;
  const versionState = policy.state;

  try {
    const result = await prisma.$transaction(async (tx) => {
      if (storedFile) {
        await tx.physicalFile.create({
          data: {
            id: storedFileId as string,
            contentHash,
            sizeBytes: BigInt(file.size),
            mimeType: file.mimetype,
            storageProvider: storedFile.provider,
            driveFileId: storedFile.provider === "GOOGLE_DRIVE" ? storedFile.fileId : null,
            driveFolderId: storedFile.folderId,
            driveWebViewLink: storedFile.webViewLink,
            driveWebContentLink: storedFile.webContentLink,
          },
        });
      }

      const latest = await tx.resourceVersion.findFirst({
        where: { resourceId: id },
        orderBy: { versionNo: "desc" },
        select: { versionNo: true },
      });
      const versionNo = (latest?.versionNo ?? 0) + 1;
      const version = await tx.resourceVersion.create({
        data: {
          resourceId: id,
          versionNo,
          physicalFileId: storedFileId,
          state: versionState,
          uploadedById: auth.userId,
        },
      });

      let resourceState = resource.state;
      let isCurrent = false;

      if (versionState === "APPROVED") {
        await tx.resourceVersion.updateMany({
          where: { resourceId: id, id: { not: version.id }, state: "APPROVED" },
          data: { state: "SUPERSEDED" },
        });
        await tx.resource.update({
          where: { id },
          data: { currentVersionId: version.id, state: "APPROVED" },
        });
        resourceState = "APPROVED";
        isCurrent = true;
      } else if (resource.currentVersion?.state !== "APPROVED") {
        await tx.resource.update({ where: { id }, data: { state: "PENDING" } });
        resourceState = "PENDING";
      }

      return {
        id: version.id,
        resourceId: id,
        versionNo,
        state: versionState,
        rejectionReason: null,
        createdAt: version.createdAt.toISOString(),
        mimeType: file.mimetype,
        sizeBytes: file.size,
        isCurrent,
        resourceState,
      };
    });

    return { ...result, deduplicated: Boolean(existingFile) };
  } catch (error) {
    if (storedFile && storedFileId) {
      await removeStoredFile({
        storageProvider: storedFile.provider,
        driveFileId: storedFile.provider === "GOOGLE_DRIVE" ? storedFile.fileId : null,
        id: storedFileId,
      }).catch(() => undefined);
    }

    throw error;
  }
};

/** S3-B7 — history is private to the uploader and moderators in scope. */
export const listResourceVersions = async (
  auth: AuthUser | null,
  id: string,
): Promise<ResourceVersionHistoryItem[]> => {
  if (!auth) throw resourceNotFound();

  const resource = await prisma.resource.findFirst({
    where: { id, deletedAt: null },
    select: { id: true, uploaderId: true, currentVersionId: true },
  });

  if (!resource) throw resourceNotFound();

  if (resource.uploaderId !== auth.userId) {
    try {
      await findModeratable(auth, id);
    } catch (error) {
      if (error instanceof AppError && (error.statusCode === 403 || error.statusCode === 404)) {
        throw resourceNotFound();
      }
      throw error;
    }
  }

  const versions = await prisma.resourceVersion.findMany({
    where: { resourceId: id },
    orderBy: { versionNo: "desc" },
    select: {
      id: true,
      versionNo: true,
      state: true,
      rejectionReason: true,
      createdAt: true,
      physicalFile: { select: { mimeType: true, sizeBytes: true } },
    },
  });

  return versions.map((version) => ({
    id: version.id,
    versionNo: version.versionNo,
    state: version.state,
    rejectionReason: version.rejectionReason,
    createdAt: version.createdAt.toISOString(),
    mimeType: version.physicalFile?.mimeType ?? null,
    sizeBytes: version.physicalFile ? Number(version.physicalFile.sizeBytes) : null,
    isCurrent: version.id === resource.currentVersionId,
  }));
};

/** S4-B3 — publish an owner's approved PRIVATE teacher resource. */
const requirePublisher = (auth: AuthUser): TeacherProfile => {
  if (auth.profile?.kind !== "teacher" || auth.profile.verificationStatus !== "ACTIVE") {
    throw AppError.forbidden("Only a verified teacher can publish resources", "FORBIDDEN_ROLE");
  }

  return auth.profile;
};

const validateGrantSessions = async (departmentId: string, sessionIds: string[]): Promise<void> => {
  const sessions = await prisma.session.findMany({
    where: { id: { in: sessionIds }, departmentId, isActive: true },
    select: { id: true },
  });
  if (sessions.length !== sessionIds.length) {
    throw AppError.badRequest("Every batch must be an active session of the resource's department", "INVALID_SESSIONS");
  }
};

const notifySharedSessions = async (
  tx: Prisma.TransactionClient,
  resource: { id: string; title: string },
  sessionIds: string[],
  actorId: string,
): Promise<void> => {
  if (sessionIds.length === 0) return;

  const recipients = await tx.studentProfile.findMany({
    where: {
      sessionId: { in: sessionIds },
      verificationStatus: "ACTIVE",
      user: { is: { accountStatus: "ACTIVE" } },
    },
    select: { userId: true, sessionId: true, session: { select: { name: true } } },
  });
  const recipientsBySession = new Map<string, { name: string; userIds: string[] }>();

  for (const recipient of recipients) {
    const group = recipientsBySession.get(recipient.sessionId) ?? {
      name: recipient.session.name,
      userIds: [],
    };
    group.userIds.push(recipient.userId);
    recipientsBySession.set(recipient.sessionId, group);
  }

  for (const [sessionId, group] of recipientsBySession) {
    if (!sessionIds.includes(sessionId)) continue;
    await notifyUsers(tx, {
      userIds: group.userIds,
      type: "RESOURCE_SHARED",
      payload: { resourceId: resource.id, resourceTitle: resource.title, sessionName: group.name },
      excludeUserId: actorId,
    });
  }
};

export const publishResource = async (
  auth: AuthUser,
  id: string,
  input: PublishResourceInput,
): Promise<ResourceDetail> => {
  return changeResourceVisibility(auth, id, { audience: input.audience, sessionIds: input.sessionIds });
};

/** S4-B4 — add batches to a teacher-owned PERMITTED resource. */
export const addResourceGrants = async (
  auth: AuthUser,
  id: string,
  input: AddResourceGrantsInput,
): Promise<ResourceDetail> => {
  requirePublisher(auth);

  const resource = await prisma.resource.findFirst({
    where: { id, uploaderId: auth.userId, deletedAt: null },
    select: { id: true, audience: true, batchGrants: { select: { sessionId: true } } },
  });

  if (!resource) throw resourceNotFound();
  if (resource.audience !== "PERMITTED") {
    throw AppError.conflict("Batches can only be added to a PERMITTED resource", "RESOURCE_NOT_PERMITTED");
  }
  return changeResourceVisibility(auth, id, {
    audience: "PERMITTED",
    sessionIds: [...new Set([...resource.batchGrants.map((grant) => grant.sessionId), ...(input.sessionIds ?? [])])],
  });
};

export const shareResources = async (auth: AuthUser, input: ShareResourcesInput): Promise<ResourceDetail[]> => {
  const profile = requirePublisher(auth);
  const resourceIds = [...new Set(input.resourceIds)];
  const sessionIds = [...new Set(input.sessionIds)];

  return prisma.$transaction(async (tx) => {
    const resources = await tx.resource.findMany({
      where: { id: { in: resourceIds }, uploaderId: auth.userId, deletedAt: null },
      select: {
        id: true,
        title: true,
        audience: true,
        state: true,
        collegeId: true,
        departmentId: true,
        currentVersion: { select: { state: true } },
        batchGrants: { select: { sessionId: true } },
      },
    });
    if (resources.length !== resourceIds.length) {
      throw AppError.forbidden("Every selected file must belong to you", "RESOURCE_SCOPE_FORBIDDEN");
    }

    const departmentIds = new Set(resources.map((resource) => resource.departmentId));
    if (departmentIds.size !== 1 || resources.some((resource) =>
      resource.collegeId !== profile.collegeId || !profile.departmentIds.includes(resource.departmentId))) {
      throw AppError.forbidden("Files must be in your college and a department you teach", "RESOURCE_SCOPE_FORBIDDEN");
    }
    if (resources.some((resource) => resource.state !== "APPROVED" || resource.currentVersion?.state !== "APPROVED" || resource.audience === "PLATFORM")) {
      throw AppError.badRequest("Only approved private or batch-shared files can be shared", "RESOURCE_NOT_APPROVED");
    }

    const departmentId = resources[0]!.departmentId;
    const sessions = await tx.session.findMany({
      where: {
        id: { in: sessionIds },
        departmentId,
        isActive: true,
        department: { is: { colleges: { some: { collegeId: profile.collegeId } } } },
      },
      select: { id: true },
    });
    if (sessions.length !== sessionIds.length) {
      throw AppError.badRequest("Every batch must be active, in the file department, and in your college", "INVALID_SESSIONS");
    }

    for (const resource of resources) {
      const newSessionIds = sessionIds.filter((sessionId) => !resource.batchGrants.some((grant) => grant.sessionId === sessionId));
      const audienceChanged = resource.audience === "PRIVATE";
      if (resource.audience === "PRIVATE") {
        await tx.resource.update({ where: { id: resource.id }, data: { audience: "PERMITTED" } });
      }
      if (newSessionIds.length) {
        await tx.resourceBatchGrant.createMany({
          data: newSessionIds.map((sessionId) => ({
            resourceId: resource.id,
            sessionId,
            collegeId: resource.collegeId,
            departmentId: resource.departmentId,
            grantedById: auth.userId,
          })),
        });
        await notifySharedSessions(tx, { id: resource.id, title: resource.title }, newSessionIds, auth.userId);
      }
      if (audienceChanged || newSessionIds.length > 0) {
        await writeAuditLog(tx, {
          actorId: auth.userId,
          action: "RESOURCE_VISIBILITY_CHANGED",
          targetType: "RESOURCE",
          targetId: resource.id,
          metadata: {
            previousAudience: resource.audience,
            nextAudience: "PERMITTED",
            previousBatchIds: resource.batchGrants.map((grant) => grant.sessionId).sort().join(","),
            nextBatchIds: [...resource.batchGrants.map((grant) => grant.sessionId), ...newSessionIds].sort().join(","),
          },
        });
      }
    }

    const updated = await tx.resource.findMany({ where: { id: { in: resourceIds }, uploaderId: auth.userId }, select: detailSelect });
    return updated.map(toResourceDetail);
  });
};

/** S4-B4 — revoking the final grant returns the resource to PRIVATE. */
export const revokeResourceGrant = async (
  auth: AuthUser,
  id: string,
  sessionId: string,
): Promise<ResourceDetail> => {
  requirePublisher(auth);

  const resource = await prisma.resource.findFirst({
    where: { id, uploaderId: auth.userId, deletedAt: null },
    select: { id: true, audience: true, batchGrants: { select: { sessionId: true } } },
  });
  if (!resource) throw resourceNotFound();
  if (resource.audience !== "PERMITTED") {
    throw AppError.conflict("Batches can only be revoked from a PERMITTED resource", "RESOURCE_NOT_PERMITTED");
  }
  const existingSessionIds = resource.batchGrants.map((grant) => grant.sessionId);
  if (!existingSessionIds.includes(sessionId)) throw AppError.notFound("The resource is not shared with this batch", "RESOURCE_GRANT_NOT_FOUND");
  const sessionIds = existingSessionIds.filter((grantSessionId) => grantSessionId !== sessionId);
  return changeResourceVisibility(auth, id, {
    audience: sessionIds.length > 0 ? "PERMITTED" : "PRIVATE",
    sessionIds: sessionIds.length > 0 ? sessionIds : undefined,
  });
};

/** Change an approved resource's audience; teacher files are owner-managed. */
export const changeResourceVisibility = async (
  auth: AuthUser,
  id: string,
  input: ChangeResourceVisibilityInput,
): Promise<ResourceDetail> => {
  const isAdmin = isPlatformAdmin(auth.roles);
  const subAdminColleges = auth.roles
    .filter((role) => role.role === "SUB_ADMIN" && role.collegeId)
    .map((role) => role.collegeId as string);
  const crRoles = auth.roles.filter((role) => role.role === "CR" || role.role === "CO_CR");

  const resource = await prisma.resource.findFirst({
    where: { id, deletedAt: null },
    select: {
      id: true,
      title: true,
      uploaderId: true,
      uploaderType: true,
      collegeId: true,
      departmentId: true,
      sessionId: true,
      audience: true,
      state: true,
      currentVersion: { select: { state: true } },
      batchGrants: { select: { sessionId: true } },
    },
  });
  if (!resource) throw resourceNotFound();

  const teacherOwner = resource.uploaderType === "TEACHER" && resource.uploaderId === auth.userId && auth.profile?.kind === "teacher";
  const scopedSubAdmin = subAdminColleges.includes(resource.collegeId);
  const scopedAdmin = isAdmin || scopedSubAdmin;
  if (resource.uploaderType === "TEACHER") {
    if (!teacherOwner && !scopedAdmin) throw AppError.forbidden("Only the file owner or an in-scope admin can change its visibility", "FORBIDDEN_ROLE");
    if (teacherOwner) requirePublisher(auth);
    if (input.audience === "COLLEGE" && !scopedSubAdmin) throw AppError.badRequest("Only a Sub Admin can set a teacher file to the COLLEGE audience", "INVALID_AUDIENCE");
  } else {
    const inOwnBatch = crRoles.some((role) =>
      role.collegeId === resource.collegeId &&
      role.departmentId === resource.departmentId &&
      role.sessionId === resource.sessionId,
    );
    if (!scopedAdmin && !inOwnBatch) throw AppError.forbidden("Only an in-scope admin can change this file's visibility", "FORBIDDEN_ROLE");
    if (inOwnBatch && !scopedAdmin && (input.audience === "PRIVATE" || input.audience === "PERMITTED")) {
      throw AppError.forbidden("CRs may only change college or platform visibility", "FORBIDDEN_ROLE");
    }
    if (input.audience === "PERMITTED") throw AppError.badRequest("Only teacher files can be shared with batches", "INVALID_AUDIENCE");
  }

  if (resource.state !== "APPROVED" || resource.currentVersion?.state !== "APPROVED") {
    throw AppError.conflict("Only approved files can have their visibility changed", "RESOURCE_NOT_APPROVED");
  }

  const sessionIds = [...new Set(input.sessionIds ?? [])];
  if (input.audience === "PERMITTED") {
    const sessions = await prisma.session.findMany({
      where: {
        id: { in: sessionIds },
        departmentId: resource.departmentId,
        isActive: true,
        department: { is: { colleges: { some: { collegeId: resource.collegeId } } } },
      },
      select: { id: true },
    });
    if (sessions.length !== sessionIds.length) {
      throw AppError.badRequest("Every batch must be active, in the file department, and in its college", "INVALID_SESSIONS");
    }
  }

  const previousSessionIds = resource.batchGrants.map((grant) => grant.sessionId).sort();
  const nextSessionIds = [...sessionIds].sort();
  if (resource.audience === input.audience && previousSessionIds.length === nextSessionIds.length && previousSessionIds.every((sessionId, index) => sessionId === nextSessionIds[index])) {
    throw AppError.conflict(`This file is already set to ${input.audience} with these batches`, "RESOURCE_VISIBILITY_UNCHANGED");
  }

  return prisma.$transaction(async (tx) => {
    const changed = await tx.resource.updateMany({
      where: { id, audience: resource.audience, state: "APPROVED", deletedAt: null },
      data: {
        audience: input.audience,
        promotedById: input.audience === "PLATFORM" ? auth.userId : null,
        promotedAt: input.audience === "PLATFORM" ? new Date() : null,
      },
    });
    if (changed.count === 0) throw AppError.conflict("This file's visibility changed before your update", "RESOURCE_VISIBILITY_CHANGED");

    await tx.resourceBatchGrant.deleteMany({ where: { resourceId: id } });
    if (input.audience === "PERMITTED") {
      await tx.resourceBatchGrant.createMany({
        data: sessionIds.map((sessionId) => ({
          resourceId: id,
          sessionId,
          collegeId: resource.collegeId,
          departmentId: resource.departmentId,
          grantedById: auth.userId,
        })),
      });
      const prior = new Set(previousSessionIds);
      await notifySharedSessions(tx, { id: resource.id, title: resource.title }, sessionIds.filter((sessionId) => !prior.has(sessionId)), auth.userId);
    }

    await writeAuditLog(tx, {
      actorId: auth.userId,
      action: "RESOURCE_VISIBILITY_CHANGED",
      targetType: "RESOURCE",
      targetId: id,
      justification: input.reason ?? null,
      metadata: {
        previousAudience: resource.audience,
        nextAudience: input.audience,
        previousBatchIds: previousSessionIds.join(","),
        nextBatchIds: nextSessionIds.join(","),
      },
    });

    return toResourceDetail(await tx.resource.findUniqueOrThrow({ where: { id }, select: detailSelect }));
  });
};

export const promoteResource = async (auth: AuthUser, id: string): Promise<ResourceDetail> => {
  const isAdmin = isPlatformAdmin(auth.roles);
  const subAdminColleges = auth.roles
    .filter((role) => role.role === "SUB_ADMIN" && role.collegeId)
    .map((role) => role.collegeId as string);
  const crRoles = auth.roles.filter((role) => role.role === "CR" || role.role === "CO_CR");

  if (!isAdmin && subAdminColleges.length === 0 && crRoles.length === 0) {
    throw AppError.forbidden("Only a CR, Sub Admin or Platform Admin can promote resources", "FORBIDDEN_ROLE");
  }

  const resource = await prisma.resource.findFirst({
    where: { id, deletedAt: null },
    select: {
      id: true,
      title: true,
      uploaderId: true,
      uploaderType: true,
      collegeId: true,
      departmentId: true,
      sessionId: true,
      audience: true,
      state: true,
      currentVersion: { select: { state: true } },
      batchGrants: { select: { sessionId: true } },
    },
  });
  if (!resource) throw resourceNotFound();

  if (!isAdmin && subAdminColleges.length > 0) {
    if (!subAdminColleges.includes(resource.collegeId)) throw resourceNotFound();
  } else if (!isAdmin) {
    const inOwnBatch = crRoles.some(
      (role) =>
        role.collegeId === resource.collegeId &&
        role.departmentId === resource.departmentId &&
        role.sessionId === resource.sessionId,
    );
    if (!inOwnBatch) throw AppError.forbidden("Only a CR or Co-CR of this file's college, department and session can promote it", "CR_SCOPE_REQUIRED");
    if (resource.uploaderType !== "STUDENT") throw AppError.forbidden("CRs can only promote student files", "CR_STUDENT_FILE_REQUIRED");
    if (resource.uploaderId === auth.userId) throw AppError.forbidden("CRs cannot promote their own files", "CR_OWN_FILE_FORBIDDEN");
    if (resource.audience === "PLATFORM") {
      throw AppError.conflict("This resource is already published to PLATFORM", "RESOURCE_ALREADY_PLATFORM");
    }
    if (resource.audience !== "COLLEGE") {
      throw AppError.forbidden("CRs can only promote student files visible to their college", "CR_COLLEGE_FILE_REQUIRED");
    }
  }

  if (resource.audience === "PLATFORM") {
    throw AppError.conflict("This resource is already published to PLATFORM", "RESOURCE_ALREADY_PLATFORM");
  }
  if (resource.state !== "APPROVED" || resource.currentVersion?.state !== "APPROVED") {
    throw AppError.conflict("Only an approved resource can be promoted", "RESOURCE_NOT_APPROVED");
  }

  return prisma.$transaction(async (tx) => {
    const moved = await tx.resource.updateMany({
      where: { id, audience: resource.audience, state: "APPROVED", deletedAt: null },
      data: { audience: "PLATFORM", promotedById: auth.userId, promotedAt: new Date() },
    });
    if (moved.count === 0) throw AppError.conflict("This resource was already changed", "RESOURCE_ALREADY_CHANGED");

    if (resource.audience === "PERMITTED") {
      await tx.resourceBatchGrant.deleteMany({ where: { resourceId: id } });
    }

    await writeAuditLog(tx, {
      actorId: auth.userId,
      action: "RESOURCE_VISIBILITY_CHANGED",
      targetType: "RESOURCE",
      targetId: id,
      metadata: {
        previousAudience: resource.audience,
        nextAudience: "PLATFORM",
        previousBatchIds: resource.batchGrants.map((grant) => grant.sessionId).sort().join(","),
        nextBatchIds: "",
      },
    });

    return toResourceDetail(await tx.resource.findUniqueOrThrow({ where: { id }, select: detailSelect }));
  });
};

export const bulkPromoteStudentResources = async (
  auth: AuthUser,
  resourceIds: string[],
): Promise<{ promotedCount: number; promotedIds: string[] }> => {
  if (!resourceIds || resourceIds.length === 0 || resourceIds.length > 50) {
    throw AppError.badRequest("Provide between 1 and 50 resource IDs", "INVALID_RESOURCE_COUNT");
  }

  const isAdmin = isPlatformAdmin(auth.roles);
  const crRoles = auth.roles.filter((role) => role.role === "CR" || role.role === "CO_CR");

  if (!isAdmin && crRoles.length === 0) {
    throw AppError.forbidden("Only an active CR, Co-CR, or Platform Admin can bulk-promote student resources", "FORBIDDEN_ROLE");
  }

  const resources = await prisma.resource.findMany({
    where: { id: { in: resourceIds }, deletedAt: null },
    select: {
      id: true,
      uploaderId: true,
      uploaderType: true,
      collegeId: true,
      departmentId: true,
      sessionId: true,
      audience: true,
      state: true,
    },
  });

  if (!isAdmin) {
    const invalid = resources.filter((r) => {
      const inCrBatch = crRoles.some(
        (role) =>
          role.collegeId === r.collegeId &&
          role.departmentId === r.departmentId &&
          role.sessionId === r.sessionId,
      );
      return !inCrBatch || r.uploaderType !== "STUDENT" || r.state !== "APPROVED" || r.audience !== "COLLEGE";
    });

    if (invalid.length > 0 || resources.length !== resourceIds.length) {
      throw AppError.forbidden(
        "All resources must be student-uploaded, approved college-scoped files belonging strictly to your batch",
        "INVALID_BULK_TARGET",
      );
    }
  }

  const validIds = resources.map((r) => r.id);
  const now = new Date();

  await prisma.resource.updateMany({
    where: { id: { in: validIds } },
    data: {
      audience: "PLATFORM",
      promotedById: auth.userId,
      promotedAt: now,
    },
  });

  return {
    promotedCount: validIds.length,
    promotedIds: validIds,
  };
};

/** Compatibility endpoint for returning a PLATFORM resource to its owner audience. */
export const revokePlatformResource = async (auth: AuthUser, id: string): Promise<ResourceDetail> => {
  const resource = await prisma.resource.findFirst({
    where: { id, deletedAt: null },
    select: { id: true, uploaderId: true, uploaderType: true, collegeId: true, audience: true },
  });
  if (!resource) throw resourceNotFound();
  const isScopedAdmin = isPlatformAdmin(auth.roles) || auth.roles.some((role) => role.role === "SUB_ADMIN" && role.collegeId === resource.collegeId);
  const isOwner = resource.uploaderType === "TEACHER" && resource.uploaderId === auth.userId && auth.profile?.kind === "teacher";
  if (!isScopedAdmin && !isOwner) throw resourceNotFound();
  if (resource.audience !== "PLATFORM") {
    throw AppError.conflict("This resource is not published to PLATFORM", "RESOURCE_NOT_PLATFORM");
  }
  return changeResourceVisibility(auth, id, { audience: resource.uploaderType === "STUDENT" ? "COLLEGE" : "PRIVATE" });
};


/**
 * S3-B4 — reading resources.
 *
 * Browsing always starts from `buildVisibilityWhere` (lib/visibility.ts); detail
 * and download re-check with `buildReadableResourceWhere`, which adds the
 * uploader's own rows and the CR's own batches. Nothing here decides visibility
 * on its own, so the access matrix stays in exactly one file.
 */

const listSelect = {
  id: true,
  title: true,
  description: true,
  tags: true,
  resourceType: true,
  audience: true,
  isProtected: true,
  folderId: true,
  state: true,
  uploaderType: true,
  collegeId: true,
  sessionId: true,
  createdAt: true,
  updatedAt: true,
  uploader: { select: { id: true, name: true } },
  college: { select: { id: true, name: true } },
  department: { select: { id: true, name: true } },
  course: { select: { id: true, name: true } },
  session: { select: { id: true, name: true } },
  currentVersion: {
    select: {
      versionNo: true,
      state: true,
      rejectionReason: true,
      physicalFile: { select: { mimeType: true, sizeBytes: true } },
    },
  },
} as const;

type ListRow = Prisma.ResourceGetPayload<{ select: typeof listSelect }>;

const toListItem = (row: ListRow): ResourceListItem => ({
  id: row.id,
  title: row.title,
  description: row.description,
  tags: parseTags(row.tags),
  resourceType: row.resourceType,
  audience: row.audience,
  isProtected: row.isProtected,
  folderId: row.folderId,
  state: row.state,
  uploaderType: row.uploaderType,
  collegeId: row.collegeId,
  sessionId: row.sessionId,
  createdAt: row.createdAt.toISOString(),
  updatedAt: row.updatedAt.toISOString(),
  uploader: row.uploader,
  college: row.college,
  department: row.department,
  course: row.course,
  session: row.session,
  versionNo: row.currentVersion?.versionNo ?? null,
  latestVersionState: row.currentVersion?.state ?? null,
  rejectionReason: row.currentVersion?.rejectionReason ?? null,
  mimeType: row.currentVersion?.physicalFile?.mimeType ?? null,
  sizeBytes: row.currentVersion?.physicalFile ? Number(row.currentVersion.physicalFile.sizeBytes) : null,
});

export const listBrowseSemesters = (_query: BrowseSemestersQuery) =>
  prisma.semester.findMany({ orderBy: { number: "asc" }, select: { name: true } }).then((rows) => rows.map((row) => row.name));

export const listBrowseCourses = async (query: BrowseCoursesQuery) => {
  const semester = await prisma.semester.findFirst({ where: { name: query.semester }, select: { id: true } });
  if (!semester) return [];
  const placements = await prisma.semesterCourse.findMany({
    where: {
      semesterId: semester.id,
      course: { departmentId: query.departmentId, isActive: true },
    },
    orderBy: { course: { name: "asc" } },
    select: {
      id: true,
      courseId: true,
      course: { select: { name: true } },
      teacherLinks: {
        where: { teacherProfile: { collegeId: query.collegeId } },
        select: { teacherProfile: { select: { id: true, user: { select: { name: true } } } } },
      },
      categories: { where: { collegeId: query.collegeId }, select: { name: true } },
    },
  });
  return placements.map((entry) => ({
    id: entry.id,
    courseId: entry.courseId,
    name: entry.course.name,
    teacherNames: entry.teacherLinks.map((link) => link.teacherProfile.user.name).sort((a, b) => a.localeCompare(b)),
    teachers: entry.teacherLinks.map((link) => ({ id: link.teacherProfile.id, name: link.teacherProfile.user.name })),
    categories: entry.categories.map((category) => category.name).filter((name) => name.toLowerCase() !== "sir's slides").sort((a, b) => a.localeCompare(b)),
  }));
};

export const listBrowseFiles = async (
  viewer: Viewer,
  query: BrowseFilesQuery,
): Promise<ResourceListItem[] | PagedItems<ResourceListItem>> => {
  const semester = await prisma.semester.findFirst({ where: { name: query.semester }, select: { id: true } });
  if (!semester) return query.page ? { items: [], meta: buildPageMeta(query.page, query.pageSize ?? 20, 0) } : [];
  const entry = await prisma.semesterCourse.findFirst({
    where: { semesterId: semester.id, courseId: query.courseId, course: { departmentId: query.departmentId } },
    select: {
      id: true,
      teacherLinks: {
        where: { teacherProfile: { collegeId: query.collegeId } },
        select: { teacherProfile: { select: { userId: true } } },
      },
    },
  });
  if (!entry) return query.page ? { items: [], meta: buildPageMeta(query.page, query.pageSize ?? 20, 0) } : [];
  const filters: Prisma.ResourceWhereInput[] = [
    buildVisibilityWhere(viewer),
    { collegeId: query.collegeId, departmentId: query.departmentId, semesterCourseId: entry.id },
  ];
  if (query.categoryName === "Sir's slides") {
    filters.push({
      uploaderType: "TEACHER",
      audience: { in: ["PERMITTED", "PLATFORM"] },
      uploaderId: { in: entry.teacherLinks.map((link) => link.teacherProfile.userId) },
    });
  } else {
    filters.push({
      uploaderType: "STUDENT",
      category: { is: { name: query.categoryName, collegeId: query.collegeId } },
    });
  }
  const where: Prisma.ResourceWhereInput = { AND: filters };
  if (query.page) {
    const pageSize = query.pageSize ?? 20;
    const [total, rows] = await prisma.$transaction([
      prisma.resource.count({ where }),
      prisma.resource.findMany({
        where,
        orderBy: [{ createdAt: "desc" }, { id: "desc" }],
        skip: resolvePageSkip(query.page, pageSize),
        take: pageSize,
        select: listSelect,
      }),
    ]);
    return { items: rows.map(toListItem), meta: buildPageMeta(query.page, pageSize, total) };
  }
  const rows = await prisma.resource.findMany({
    where,
    orderBy: [{ createdAt: "desc" }, { id: "desc" }],
    select: listSelect,
  });
  return rows.map(toListItem);
};

/** The filters every list shares (course / department / college / type / keyword). */
const buildListFilters = (query: ListResourcesQuery): Prisma.ResourceWhereInput[] => {
  const filters: Prisma.ResourceWhereInput[] = [];

  if (query.courseId) filters.push({ courseId: query.courseId });
  if (query.semesterCourseId) filters.push({ semesterCourseId: query.semesterCourseId });
  if (query.categoryId) filters.push({ categoryId: query.categoryId });
  if (query.departmentId) filters.push({ departmentId: query.departmentId });
  if (query.collegeId) filters.push({ collegeId: query.collegeId });
  if (query.sessionId) {
    filters.push({
      OR: [
        { sessionId: query.sessionId },
        { batchGrants: { some: { sessionId: query.sessionId } } },
      ],
    });
  }
  if (query.audience) filters.push({ audience: query.audience });
  if (query.resourceType) filters.push({ resourceType: query.resourceType });

  if (query.keyword) {
    // Substring, case-insensitive: title, description and the comma-joined tags.
    filters.push({
      OR: [
        { title: { contains: query.keyword, mode: "insensitive" } },
        { description: { contains: query.keyword, mode: "insensitive" } },
        { tags: { contains: query.keyword, mode: "insensitive" } },
      ],
    });
  }

  return filters;
};

const ownListSelect = {
  ...listSelect,
  semesterCourseId: true,
  categoryId: true,
  semesterCourse: { select: { semesterId: true, semester: { select: { id: true, name: true } } } },
  category: { select: { name: true } },
  deletionRequests: { where: { status: "PENDING" as const }, orderBy: { createdAt: "desc" as const }, take: 1, select: { id: true } },
  versions: {
    orderBy: { versionNo: "desc" },
    take: 1,
    select: { state: true, rejectionReason: true },
  },
} as const;

const toOwnListItem = (row: Prisma.ResourceGetPayload<{ select: typeof ownListSelect }>): ResourceListItem => ({
  ...toListItem(row),
  semesterId: row.semesterCourse?.semester.id ?? null,
  semester: row.semesterCourse?.semester.name ?? null,
  semesterCourseId: row.semesterCourseId,
  categoryId: row.categoryId,
  category: row.category?.name ?? null,
  pendingDeletionRequestId: row.deletionRequests[0]?.id ?? null,
  latestVersionState: row.versions[0]?.state ?? row.currentVersion?.state ?? null,
  rejectionReason: row.versions[0]?.rejectionReason ?? null,
});

const orderByOf = (sort: ListResourcesQuery["sort"]): Prisma.ResourceOrderByWithRelationInput[] => {
  if (sort === "oldest") return [{ createdAt: "asc" }, { id: "asc" }];
  if (sort === "title") return [{ title: "asc" }, { id: "asc" }];

  return [{ createdAt: "desc" }, { id: "desc" }];
};

const paginate = async (
  where: Prisma.ResourceWhereInput,
  query: ListResourcesQuery,
): Promise<ResourceListResult> => {
  const [total, rows] = await prisma.$transaction([
    prisma.resource.count({ where }),
    prisma.resource.findMany({
      where,
      orderBy: orderByOf(query.sort),
      skip: (query.page - 1) * query.pageSize,
      take: query.pageSize,
      select: listSelect,
    }),
  ]);

  return {
    items: rows.map(toListItem),
    page: query.page,
    pageSize: query.pageSize,
    total,
    totalPages: total === 0 ? 0 : Math.ceil(total / query.pageSize),
  };
};

/** `GET /api/v1/resources` — normal browsing (guests included). */
export const listResources = async (
  viewer: Viewer,
  query: ListResourcesQuery,
): Promise<ResourceListResult> =>
  paginate({ AND: [buildVisibilityWhere(viewer), ...buildListFilters(query)] }, query);

export const listTeacherPlatformResources = async (
  auth: AuthUser,
  query: ListResourcesQuery,
): Promise<ResourceListResult> => {
  if (auth.profile?.kind !== "teacher") {
    throw AppError.forbidden("Only teachers can browse platform teacher files", "FORBIDDEN_ROLE");
  }
  return paginate({
    AND: [
      { audience: "PLATFORM", uploaderType: "TEACHER", state: "APPROVED", currentVersion: { state: "APPROVED" } },
      ...buildListFilters(query),
    ],
  }, query);
};

/** `GET /api/v1/resources/mine` — the uploader's own rows, any state (S3-F2). */
export const listOwnResources = async (
  viewer: Viewer,
  query: ListOwnResourcesQuery,
): Promise<ResourceListResult> => {
  if (!viewer.userId) {
    throw AppError.unauthorized("Sign in to see your uploads", "NOT_AUTHENTICATED");
  }

  const filters: Prisma.ResourceWhereInput[] = [
    buildOwnUploadsWhere(viewer),
    ...buildListFilters(query),
  ];

  if (query.state) filters.push({ state: query.state });
  if (query.audience) filters.push({ audience: query.audience });
  if (query.folderId) filters.push({ folderId: query.folderId });
  if (query.search) {
    filters.push({
      OR: [
        { title: { contains: query.search, mode: "insensitive" } },
        { description: { contains: query.search, mode: "insensitive" } },
        { tags: { contains: query.search, mode: "insensitive" } },
        { course: { name: { contains: query.search, mode: "insensitive" } } },
      ],
    });
  }

  const where: Prisma.ResourceWhereInput = { AND: filters };
  const [total, rows] = await prisma.$transaction([
    prisma.resource.count({ where }),
    prisma.resource.findMany({
      where,
      orderBy: orderByOf(query.sort),
      skip: (query.page - 1) * query.pageSize,
      take: query.pageSize,
      select: ownListSelect,
    }),
  ]);

  return {
    items: rows.map(toOwnListItem),
    page: query.page,
    pageSize: query.pageSize,
    total,
    totalPages: total === 0 ? 0 : Math.ceil(total / query.pageSize),
  };
};

const guestViewerKey = (req?: Request): string | null => {
  if (!req) return null;
  const ip = req.ip ?? "unknown";
  const ua = req.header("user-agent") ?? "unknown";
  return `guest:${createHash("sha256").update(`${ip}:${ua}`).digest("hex").slice(0, 24)}`;
};

const recordStatEvent = async (input: {
  resourceId: string;
  versionNo: number;
  eventType: "VIEW" | "DOWNLOAD" | "OFFLINE_SAVE";
  viewerKey: string | null;
}): Promise<void> => {
  try {
    await prisma.resourceStatEvent.create({
      data: {
        resourceId: input.resourceId,
        versionNo: input.versionNo,
        eventType: input.eventType,
        viewerKey: input.viewerKey,
      },
    });
  } catch (error) {
    console.error(`[resource] failed to record ${input.eventType} stat for ${input.resourceId}:`, error);
  }
};

/** `GET /api/v1/resources/:id` — detail, with own/CR/moderator visibility. */
export const getResourceDetail = async (
  viewer: Viewer,
  id: string,
  req?: Request,
): Promise<ResourceDetail> => {
  const row = await prisma.resource.findFirst({
    where: { id, ...buildReadableResourceWhere(viewer) },
    select: detailSelect,
  });

  // A row the viewer may not read is indistinguishable from a missing one.
  if (!row) throw AppError.notFound("Resource not found", "RESOURCE_NOT_FOUND");

  const canSeeVersionHistory =
    viewer.userId === row.uploader.id ||
    moderatesResource(viewer, {
      collegeId: row.collegeId,
      departmentId: row.departmentId,
      sessionId: row.sessionId ?? "",
      uploaderType: row.uploaderType,
    });

  const currentVersion = row.versions.find((v) => v.id === row.currentVersionId) ?? row.versions.at(-1);
  if (currentVersion) {
    await recordStatEvent({
      resourceId: row.id,
      versionNo: currentVersion.versionNo,
      eventType: "VIEW",
      viewerKey: viewer.userId ?? guestViewerKey(req),
    });
  }

  return toResourceDetail({
    ...row,
    versions: canSeeVersionHistory ? row.versions : row.versions.filter((version) => version.state === "APPROVED"),
  });
};

/** The MIME types of the upload allow-list (Q2) → the extension the user gets. */
const EXTENSION_BY_MIME: Record<string, string> = {
  "application/pdf": "pdf",
  "application/msword": "doc",
  "application/vnd.openxmlformats-officedocument.wordprocessingml.document": "docx",
  "application/vnd.ms-powerpoint": "ppt",
  "application/vnd.openxmlformats-officedocument.presentationml.presentation": "pptx",
  "image/png": "png",
  "image/jpeg": "jpg",
};

/** A header-safe name: the resource title plus the stored file's extension. */
export const downloadFileName = (title: string, mimeType: string): string => {
  const base =
    title
      // eslint-disable-next-line no-control-regex
      .replace(/[\\/:*?"<>|\u0000-\u001f]+/g, " ")
      .replace(/\s+/g, " ")
      .trim() || "resource";
  const extension = EXTENSION_BY_MIME[mimeType];

  return extension ? `${base}.${extension}` : base;
};

export interface ResourceDownload {
  stream: Readable;
  fileName: string;
  mimeType: string;
  sizeBytes: number;
  versionNo: number;
  isProtected: boolean;
}

export interface ResourceDownloadOptions {
  versionNo?: number;
  intent?: "preview" | "offline";
  req?: Request;
}

/**
 * `GET /api/v1/resources/:id/download` — proxied bytes (D18 / A.7).
 * The visibility check is the same one the detail page uses, so a REJECTED or
 * PRIVATE row can never be fetched by someone who cannot open it.
 */
export const openResourceDownload = async (
  viewer: Viewer,
  id: string,
  options: ResourceDownloadOptions = {},
): Promise<ResourceDownload> => {
  const row = await prisma.resource.findFirst({
    where: { id, ...buildReadableResourceWhere(viewer) },
    select: {
      id: true,
      title: true,
      isProtected: true,
      uploaderId: true,
      uploaderType: true,
      collegeId: true,
      departmentId: true,
      sessionId: true,
      currentVersion: {
        select: {
          versionNo: true,
          state: true,
          physicalFile: {
            select: {
              id: true,
              mimeType: true,
              sizeBytes: true,
              storageProvider: true,
              driveFileId: true,
            },
          },
        },
      },
    },
  });

  if (!row) throw AppError.notFound("Resource not found", "RESOURCE_NOT_FOUND");

  if (row.isProtected && options.req) {
    assertAndroidProtectedClient(options.req, id);
  } else if (row.isProtected && !options.req) {
    throw AppError.forbidden(
      "This protected resource can only be accessed inside the NoteKoi Android app",
      "PROTECTED_ANDROID_ONLY",
    );
  }

  let targetVersion = row.currentVersion;

  if (options.versionNo !== undefined && options.versionNo !== row.currentVersion?.versionNo) {
    const canSeeNonApproved =
      viewer.userId === row.uploaderId ||
      moderatesResource(viewer, {
        collegeId: row.collegeId,
        departmentId: row.departmentId,
        sessionId: row.sessionId ?? "",
        uploaderType: row.uploaderType,
      });

    const requestedVersion = await prisma.resourceVersion.findUnique({
      where: { unique_resource_version: { resourceId: row.id, versionNo: options.versionNo } },
      select: {
        versionNo: true,
        state: true,
        physicalFile: {
          select: {
            id: true,
            mimeType: true,
            sizeBytes: true,
            storageProvider: true,
            driveFileId: true,
          },
        },
      },
    });

    if (
      !requestedVersion ||
      (!canSeeNonApproved && requestedVersion.state !== "APPROVED" && requestedVersion.state !== "SUPERSEDED")
    ) {
      throw AppError.notFound("Requested version not found", "VERSION_NOT_FOUND");
    }

    targetVersion = requestedVersion;
  }

  const file = targetVersion?.physicalFile;

  if (!targetVersion || !file) {
    throw AppError.conflict("This resource has no downloadable file", "FILE_NOT_AVAILABLE");
  }

  let stream: Readable;

  try {
    stream = await openStoredFile({
      id: file.id,
      storageProvider: file.storageProvider,
      driveFileId: file.driveFileId,
    });
  } catch {
    throw AppError.serviceUnavailable(
      "The file could not be fetched. Please retry in a moment.",
      "STORAGE_UNAVAILABLE",
    );
  }

  const viewerKey = viewer.userId ?? guestViewerKey(options.req);
  if (options.intent === "preview") {
    await recordStatEvent({
      resourceId: row.id,
      versionNo: targetVersion.versionNo,
      eventType: "VIEW",
      viewerKey,
    });
  } else {
    await recordStatEvent({
      resourceId: row.id,
      versionNo: targetVersion.versionNo,
      eventType: "DOWNLOAD",
      viewerKey,
    });
    if (options.intent === "offline") {
      await recordStatEvent({
        resourceId: row.id,
        versionNo: targetVersion.versionNo,
        eventType: "OFFLINE_SAVE",
        viewerKey,
      });
    }
  }

  return {
    stream,
    fileName: downloadFileName(row.title, file.mimeType),
    mimeType: file.mimeType,
    sizeBytes: Number(file.sizeBytes),
    versionNo: targetVersion.versionNo,
    isProtected: row.isProtected,
  };
};

/** `GET /api/v1/resources/:id/stats` — uploader (or PLATFORM_ADMIN) analytics. */
export const getResourceStats = async (auth: AuthUser, id: string): Promise<ResourceStatsResponse> => {
  const resource = await prisma.resource.findFirst({
    where: { id, deletedAt: null, state: { not: "DELETED" } },
    select: { id: true, uploaderId: true },
  });

  if (!resource) throw resourceNotFound();

  if (resource.uploaderId !== auth.userId && !isPlatformAdmin(auth.roles)) {
    throw AppError.forbidden("Only the uploader can view resource statistics", "FORBIDDEN_ROLE");
  }

  const events = await prisma.resourceStatEvent.findMany({
    where: { resourceId: id },
    select: { versionNo: true, eventType: true, viewerKey: true, createdAt: true },
    orderBy: { createdAt: "desc" },
  });

  let totalViews = 0;
  let totalDownloads = 0;
  let offlineSaves = 0;
  let lastViewedAt: string | null = null;
  const uniqueViewerKeys = new Set<string>();
  const byVersion = new Map<number, { views: number; downloads: number }>();

  for (const event of events) {
    const bucket = byVersion.get(event.versionNo) ?? { views: 0, downloads: 0 };

    if (event.eventType === "VIEW") {
      totalViews += 1;
      bucket.views += 1;
      if (event.viewerKey) uniqueViewerKeys.add(event.viewerKey);
      if (!lastViewedAt) lastViewedAt = event.createdAt.toISOString();
    } else if (event.eventType === "DOWNLOAD") {
      totalDownloads += 1;
      bucket.downloads += 1;
    } else if (event.eventType === "OFFLINE_SAVE") {
      offlineSaves += 1;
    }

    byVersion.set(event.versionNo, bucket);
  }

  const versionStats = [...byVersion.entries()]
    .sort(([a], [b]) => a - b)
    .map(([versionNo, counts]) => ({
      versionNo,
      views: counts.views,
      downloads: counts.downloads,
    }));

  return {
    resourceId: id,
    totalViews,
    uniqueViewers: uniqueViewerKeys.size,
    totalDownloads,
    offlineSaves,
    versionStats,
    lastViewedAt,
  };
};
