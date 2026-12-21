import { z } from "zod";

/** Q1 (playbook §11) — the only resource types the UI offers. */
export const RESOURCE_TYPES = ["NOTES", "SLIDES", "ASSIGNMENT", "QUESTION_BANK", "BOOK", "OTHER"] as const;

export const AUDIENCES = ["PRIVATE", "COLLEGE", "PERMITTED", "PLATFORM"] as const;

export const resourceIdParamsSchema = z.object({
  id: z.uuid("Select a valid resource"),
});

export const bulkPromoteSchema = z.object({
  resourceIds: z.array(z.string().uuid("Invalid resource ID")).min(1, "Provide at least 1 resource ID").max(50, "At most 50 resources can be promoted at once"),
});

const emptyToUndefined = (value: unknown): unknown =>
  typeof value === "string" && value.trim() === "" ? undefined : value;

const booleanInput = z.preprocess((value) => {
  if (typeof value === "boolean") return value;
  if (typeof value === "string") {
    const normalized = value.trim().toLowerCase();
    if (normalized === "true") return true;
    if (normalized === "false") return false;
  }
  return value;
}, z.boolean());

/** Multipart repeats the field (`sessionIds=a&sessionIds=b`), JSON clients send an array. */
const uuidList = z.preprocess((value) => {
  if (value === undefined || value === null || value === "") return undefined;
  if (Array.isArray(value)) return value;
  if (typeof value === "string") {
    return value
      .split(",")
      .map((entry) => entry.trim())
      .filter((entry) => entry.length > 0);
  }

  return value;
}, z.array(z.uuid("Select valid sessions")).max(50, "Select at most 50 sessions").optional());

/** `tags` arrives as a repeated field, a comma list, or an array. Stored comma-joined. */
const tagsInput = z.preprocess((value) => {
  if (value === undefined || value === null || value === "") return undefined;
  const raw = Array.isArray(value) ? value : typeof value === "string" ? value.split(",") : value;

  if (!Array.isArray(raw)) return value;

  const cleaned = raw
    .map((entry) => (typeof entry === "string" ? entry.trim() : entry))
    .filter((entry) => entry !== "");

  return cleaned.length > 0 ? cleaned : undefined;
}, z.array(z.string().trim().min(1, "Tags must not be empty").max(32, "A tag is too long")).max(10, "Add at most 10 tags").optional());

/**
 * S3-B3 — `POST /resources` body (multipart; the file itself is on `file`).
 * `collegeId` is only read for a Platform Admin, who has no profile to derive it
 * from. A student's session is taken from their profile, never from the form.
 */
export const uploadResourceSchema = z
  .object({
    title: z.string().trim().min(3, "Title must be at least 3 characters").max(200, "Title is too long"),
    description: z.preprocess(emptyToUndefined, z.string().trim().max(2000, "Description is too long").optional()),
    tags: tagsInput,
    resourceType: z.enum(RESOURCE_TYPES, "Select a resource type"),
    audience: z.enum(AUDIENCES, "Select an audience").optional(),
    isProtected: booleanInput.optional(),
    folderId: z.preprocess(emptyToUndefined, z.uuid("Select a valid folder").optional()),
    courseId: z.uuid("Select a valid course"),
    semesterCourseId: z.preprocess(emptyToUndefined, z.uuid("Select a valid semester course").optional()),
    categoryId: z.preprocess(emptyToUndefined, z.uuid("Select a valid category").optional()),
    collegeId: z.preprocess(emptyToUndefined, z.uuid("Select a valid college").optional()),
    sessionIds: uuidList,
  })
  .superRefine((value, ctx) => {
    if (value.categoryId && !value.semesterCourseId) {
      ctx.addIssue({ code: "custom", path: ["semesterCourseId"], message: "Choose a semester course for this category" });
    }
    if (value.audience === "PERMITTED" && (!value.sessionIds || value.sessionIds.length === 0)) {
      ctx.addIssue({
        code: "custom",
        path: ["sessionIds"],
        message: "Pick at least one batch to share a PERMITTED resource with",
      });
    }
  });

export type UploadResourceInput = z.infer<typeof uploadResourceSchema>;

/** S3-B7 — metadata-only edits. Unknown fields (including audience/state) are rejected. */
export const editResourceMetadataSchema = z
  .object({
    title: z.string().trim().min(3, "Title must be at least 3 characters").max(200).optional(),
    description: z.union([z.string().trim().max(2000), z.null()]).optional(),
    tags: z.preprocess((value) => {
      if (value === null || value === "") return [];
      return tagsInput.parse(value);
    }, z.array(z.string().trim().min(1).max(32)).max(10).optional()),
    resourceType: z.enum(RESOURCE_TYPES).optional(),
    isProtected: z.boolean().optional(),
    folderId: z.union([z.uuid("Select a valid folder"), z.null()]).optional(),
    semesterCourseId: z.union([z.uuid(), z.null()]).optional(),
    categoryId: z.union([z.uuid(), z.null()]).optional(),
  })
  .strict()
  .refine((value) => Object.values(value).some((entry) => entry !== undefined), {
    message: "Change at least one metadata field",
  });

export type EditResourceMetadataInput = z.infer<typeof editResourceMetadataSchema>;

/** S4-B3 — teacher publication target and optional granted batches. */
export const publishResourceSchema = z
  .object({
    audience: z.enum(["PERMITTED", "PLATFORM"]),
    sessionIds: uuidList,
  })
  .superRefine((value, ctx) => {
    if (value.audience === "PERMITTED" && (!value.sessionIds || value.sessionIds.length === 0)) {
      ctx.addIssue({
        code: "custom",
        path: ["sessionIds"],
        message: "Pick at least one batch to share a PERMITTED resource with",
      });
    }
    if (value.audience === "PLATFORM" && value.sessionIds?.length) {
      ctx.addIssue({
        code: "custom",
        path: ["sessionIds"],
        message: "Platform resources cannot have batch grants",
      });
    }
  });

export const changeResourceVisibilitySchema = z.object({
  audience: z.enum(["PRIVATE", "COLLEGE", "PERMITTED", "PLATFORM"]),
  sessionIds: uuidList,
  reason: z.string().trim().min(5, "Give the visibility change a reason").max(500).optional(),
}).strict().superRefine((value, ctx) => {
  if (value.audience === "PERMITTED" && (!value.sessionIds || value.sessionIds.length === 0)) {
    ctx.addIssue({ code: "custom", path: ["sessionIds"], message: "Pick at least one batch to share a PERMITTED resource with" });
  }
  if (value.audience !== "PERMITTED" && value.sessionIds?.length) {
    ctx.addIssue({ code: "custom", path: ["sessionIds"], message: "Only PERMITTED resources can have batch grants" });
  }
});

export type ChangeResourceVisibilityInput = z.infer<typeof changeResourceVisibilitySchema>;

export type PublishResourceInput = z.infer<typeof publishResourceSchema>;

export const addResourceGrantsSchema = z
  .object({ sessionIds: uuidList })
  .superRefine((value, ctx) => {
    if (!value.sessionIds || value.sessionIds.length === 0) {
      ctx.addIssue({ code: "custom", path: ["sessionIds"], message: "Select at least one batch" });
    }
  });

export const resourceGrantParamsSchema = z.object({
  id: z.uuid("Select a valid resource"),
  sessionId: z.uuid("Select a valid batch"),
});

export type AddResourceGrantsInput = z.infer<typeof addResourceGrantsSchema>;

export const shareResourcesSchema = z.object({
  resourceIds: z.array(z.uuid()).min(1).max(100).refine((ids) => new Set(ids).size === ids.length),
  sessionIds: z.array(z.uuid()).min(1).max(100).refine((ids) => new Set(ids).size === ids.length),
}).strict();

export type ShareResourcesInput = z.infer<typeof shareResourcesSchema>;

/** S3-B4 — `GET /resources` query. Search is course + keyword + type (A.1/A.4). */
export const listResourcesQuerySchema = z.object({
  courseId: z.preprocess(emptyToUndefined, z.uuid("Select a valid course").optional()),
  semesterCourseId: z.preprocess(emptyToUndefined, z.uuid("Select a valid semester course").optional()),
  categoryId: z.preprocess(emptyToUndefined, z.uuid("Select a valid category").optional()),
  departmentId: z.preprocess(emptyToUndefined, z.uuid("Select a valid department").optional()),
  collegeId: z.preprocess(emptyToUndefined, z.uuid("Select a valid college").optional()),
  sessionId: z.preprocess(emptyToUndefined, z.uuid("Select a valid session").optional()),
  audience: z.preprocess(emptyToUndefined, z.enum(AUDIENCES, "Select an audience").optional()),
  resourceType: z.preprocess(emptyToUndefined, z.enum(RESOURCE_TYPES, "Select a resource type").optional()),
  keyword: z.preprocess(
    emptyToUndefined,
    z.string().trim().min(1, "Type something to search").max(100, "The search text is too long").optional(),
  ),
  sort: z.preprocess(emptyToUndefined, z.enum(["newest", "oldest", "title"]).default("newest")),
  page: z.preprocess(emptyToUndefined, z.coerce.number().int().min(1).default(1)),
  pageSize: z.preprocess(emptyToUndefined, z.coerce.number().int().min(1).max(50).default(12)),
});

const browseScopeSchema = z.object({
  collegeId: z.uuid("Select a valid college"),
  departmentId: z.uuid("Select a valid department"),
  semester: z.string().trim().min(1).max(120),
});

export const browseSemestersQuerySchema = browseScopeSchema.omit({ semester: true });
export const browseCoursesQuerySchema = browseScopeSchema;
export const browseFilesQuerySchema = browseScopeSchema.extend({
  courseId: z.uuid("Select a valid course"),
  teacherProfileId: z.union([z.literal("none"), z.uuid()]),
  categoryName: z.string().trim().min(1).max(120),
  page: z.coerce.number().int().positive().optional(),
  pageSize: z.coerce.number().int().positive().max(100).optional(),
});

export type BrowseSemestersQuery = z.infer<typeof browseSemestersQuerySchema>;
export type BrowseCoursesQuery = z.infer<typeof browseCoursesQuerySchema>;
export type BrowseFilesQuery = z.infer<typeof browseFilesQuerySchema>;

export type ListResourcesQuery = z.infer<typeof listResourcesQuerySchema>;

/** The uploader's own rows ("My uploads"), any state. */
export const listOwnResourcesQuerySchema = listResourcesQuerySchema.extend({
  state: z.preprocess(
    emptyToUndefined,
    z.enum(["PENDING", "IN_REVIEW", "APPROVED", "REJECTED", "DELETED"]).optional(),
  ),
  audience: z.preprocess(emptyToUndefined, z.enum(AUDIENCES, "Select an audience").optional()),
  folderId: z.preprocess(emptyToUndefined, z.uuid("Select a valid folder").optional()),
  search: z.preprocess(
    emptyToUndefined,
    z.string().trim().min(1, "Type something to search").max(100, "The search text is too long").optional(),
  ),
});

export const downloadResourceQuerySchema = z.object({
  versionNo: z.coerce.number().int().min(1).optional(),
  intent: z.enum(["preview", "offline"]).optional(),
});

export type DownloadResourceQuery = z.infer<typeof downloadResourceQuerySchema>;
export type ListOwnResourcesQuery = z.infer<typeof listOwnResourcesQuerySchema>;

const FORBIDDEN_PROTECTED_EXTS = [".doc", ".docx", ".ppt", ".pptx"];
const PROTECTED_MIMES = new Set(["application/pdf", "image/png", "image/jpeg"]);

export const initUploadSchema = z
  .object({
    fileName: z.string().trim().min(1, "File name is required").max(255, "File name is too long"),
    mimeType: z.string().trim().min(1, "MIME type is required"),
    sizeBytes: z.coerce
      .number()
      .int()
      .positive("File size must be positive")
      .max(50 * 1024 * 1024, "File size must not exceed 50 MB"),
    isProtected: booleanInput.optional().default(false),
    resourceId: z.preprocess(emptyToUndefined, z.uuid("Select a valid resource").optional()),
  })
  .superRefine((value, ctx) => {
    const ext = value.fileName.toLowerCase();
    const hasForbiddenExt = FORBIDDEN_PROTECTED_EXTS.some((e) => ext.endsWith(e));
    if (value.isProtected && (hasForbiddenExt || !PROTECTED_MIMES.has(value.mimeType))) {
      ctx.addIssue({
        code: "custom",
        path: ["isProtected"],
        message: "Protected resources only support PDF, PNG, and JPG files",
      });
    }
  });

export type InitUploadInput = z.infer<typeof initUploadSchema>;

export const completeUploadSchema = z.object({
  uploadSessionId: z.uuid("Select a valid upload session"),
  driveFileId: z.preprocess(emptyToUndefined, z.string().trim().optional()),
  changelog: z.preprocess(emptyToUndefined, z.string().trim().max(1000).optional()),
  title: z.preprocess(emptyToUndefined, z.string().trim().min(3, "Title must be at least 3 characters").max(200).optional()),
  description: z.preprocess(emptyToUndefined, z.string().trim().max(2000).optional()),
  tags: tagsInput,
  resourceType: z.preprocess(emptyToUndefined, z.enum(RESOURCE_TYPES).optional()),
  audience: z.preprocess(emptyToUndefined, z.enum(AUDIENCES).optional()),
  isProtected: booleanInput.optional(),
  folderId: z.preprocess(emptyToUndefined, z.uuid().optional()),
  courseId: z.preprocess(emptyToUndefined, z.uuid().optional()),
  semesterCourseId: z.preprocess(emptyToUndefined, z.uuid().optional()),
  categoryId: z.preprocess(emptyToUndefined, z.uuid().optional()),
  collegeId: z.preprocess(emptyToUndefined, z.uuid().optional()),
  sessionIds: uuidList,
});

export type CompleteUploadInput = z.infer<typeof completeUploadSchema>;
