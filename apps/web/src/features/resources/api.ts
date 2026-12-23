import { env } from "@/lib/env";
import { apiDelete, apiGet, apiPatch, apiPost, apiRequest, ApiError, toQueryString } from "@/lib/api";
import type { PublishAudience, ResourceMetadataInput, ResourceUploadInput } from "./schemas";
import type {
  ResourceDetail,
  ResourceAudience,
  ResourceListItem,
  ResourceListFilters,
  ResourceListResult,
  ResourceState,
  ResourceUploadResult,
  ResourceVersionUploadResult,
  UploadTokenResult,
} from "./types";

const PROXY_BODY_LIMIT_BYTES = 4.5 * 1024 * 1024;

interface InitUploadResponseData {
  mode: "DIRECT_DRIVE" | "MULTIPART_FALLBACK";
  uploadSessionId: string;
  sessionUri?: string;
}

const sendFileForm = async <T>(path: string, form: FormData, file: File): Promise<T> => {
  if (env.uploadApiBaseUrl) {
    const { data: uploadToken } = await apiPost<UploadTokenResult>("/auth/upload-token", {});
    const response = await apiRequest<T>(path, {
      method: "POST",
      baseUrl: env.uploadApiBaseUrl,
      credentials: "omit",
      headers: { Authorization: `Bearer ${uploadToken.token}` },
      body: form,
    });

    return response.data;
  }

  if (file.size > PROXY_BODY_LIMIT_BYTES) {
    throw new ApiError(
      0,
      "This file is too large for the web proxy. Configure NEXT_PUBLIC_UPLOAD_API_URL for direct uploads.",
      "DIRECT_UPLOAD_URL_REQUIRED",
    );
  }

  return (await apiRequest<T>(path, { method: "POST", body: form })).data;
};

const directUploadToDrive = async (
  sessionUri: string,
  file: File,
  onProgress?: (percent: number) => void,
): Promise<string> => {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open("PUT", sessionUri);
    xhr.setRequestHeader("Content-Type", file.type || "application/octet-stream");

    if (xhr.upload && onProgress) {
      xhr.upload.onprogress = (event) => {
        if (event.lengthComputable) {
          onProgress(Math.round((event.loaded / event.total) * 100));
        }
      };
    }

    xhr.onload = () => {
      if (xhr.status === 200 || xhr.status === 201) {
        try {
          const res = JSON.parse(xhr.responseText) as { id?: string };
          if (res.id) resolve(res.id);
          else reject(new ApiError(xhr.status, "Drive upload response missing file ID"));
        } catch {
          reject(new ApiError(xhr.status, "Invalid Drive response JSON"));
        }
      } else {
        reject(new ApiError(xhr.status, `Drive upload failed: ${xhr.statusText}`));
      }
    };

    xhr.onerror = () => reject(new ApiError(0, "Network error during Drive upload"));
    xhr.send(file);
  });
};

export const uploadResource = async (
  input: ResourceUploadInput & { isProtected?: boolean },
  file: File,
  onProgress?: (percent: number) => void,
): Promise<ResourceUploadResult> => {
  const mimeType = file.type || "application/octet-stream";
  const { data: initData } = await apiPost<InitUploadResponseData>("/resources/uploads/init", {
    fileName: file.name,
    mimeType,
    sizeBytes: file.size,
    isProtected: Boolean(input.isProtected),
  });

  if (initData.mode === "DIRECT_DRIVE" && initData.sessionUri) {
    const driveFileId = await directUploadToDrive(initData.sessionUri, file, onProgress);
    const parsedTags = input.tags
      ? input.tags.split(",").map((t) => t.trim()).filter((t) => t.length > 0)
      : undefined;

    const { data: completed } = await apiPost<ResourceUploadResult>("/resources/uploads/complete", {
      uploadSessionId: initData.uploadSessionId,
      driveFileId,
      title: input.title,
      resourceType: input.resourceType,
      courseId: input.courseId,
      semesterCourseId: input.semesterCourseId,
      categoryId: input.categoryId,
      audience: input.audience,
      description: input.description,
      tags: parsedTags,
      isProtected: input.isProtected,
    });

    return completed;
  }

  const form = new FormData();
  form.set("title", input.title);
  form.set("resourceType", input.resourceType);
  form.set("courseId", input.courseId);
  if (input.semesterCourseId) form.set("semesterCourseId", input.semesterCourseId);
  if (input.categoryId) form.set("categoryId", input.categoryId);
  form.set("audience", input.audience);
  if (input.description) form.set("description", input.description);
  if (input.tags) form.set("tags", input.tags);
  form.set("file", file);

  return sendFileForm<ResourceUploadResult>("/resources", form, file);
};

export const fetchMyResources = (state?: ResourceState): Promise<ResourceListItem[]> =>
  apiGet<ResourceListItem[]>(`/resources/mine${toQueryString({ state, pageSize: 50 })}`);

export const deleteResourceAsCr = (id: string): Promise<ResourceDetail> => apiDelete<ResourceDetail>(`/resources/${id}`);

export const fetchResourceList = async (
  filters: ResourceListFilters,
  signal?: AbortSignal,
): Promise<ResourceListResult> => {
  const response = await apiRequest<ResourceListItem[]>(`/resources${toQueryString(filters)}`, { signal });
  const metaNumber = (key: string, fallback: number): number =>
    typeof response.meta[key] === "number" ? (response.meta[key] as number) : fallback;
  return {
    items: response.data,
    page: metaNumber("page", filters.page),
    pageSize: metaNumber("pageSize", filters.pageSize),
    total: metaNumber("total", response.data.length),
    totalPages: metaNumber("totalPages", response.data.length > 0 ? 1 : 0),
  };
};

export const fetchTeacherPlatformResources = async (
  filters: ResourceListFilters,
  signal?: AbortSignal,
): Promise<ResourceListResult> => {
  const response = await apiRequest<ResourceListItem[]>(`/resources/platform${toQueryString(filters)}`, { signal });
  const metaNumber = (key: string, fallback: number): number =>
    typeof response.meta[key] === "number" ? (response.meta[key] as number) : fallback;
  return {
    items: response.data,
    page: metaNumber("page", filters.page),
    pageSize: metaNumber("pageSize", filters.pageSize),
    total: metaNumber("total", response.data.length),
    totalPages: metaNumber("totalPages", response.data.length > 0 ? 1 : 0),
  };
};
export const fetchResourceDetail = (id: string, signal?: AbortSignal): Promise<ResourceDetail> =>
  apiGet<ResourceDetail>(`/resources/${id}`, signal);

export const updateResourceMetadata = (id: string, input: ResourceMetadataInput): Promise<ResourceDetail> =>
  apiPatch<ResourceDetail>(`/resources/${id}`, input);

export const uploadResourceVersion = async (
  id: string,
  file: File,
  onProgress?: (percent: number) => void,
): Promise<ResourceVersionUploadResult> => {
  const mimeType = file.type || "application/octet-stream";
  const { data: initData } = await apiPost<InitUploadResponseData>("/resources/uploads/init", {
    fileName: file.name,
    mimeType,
    sizeBytes: file.size,
    resourceId: id,
  });

  if (initData.mode === "DIRECT_DRIVE" && initData.sessionUri) {
    const driveFileId = await directUploadToDrive(initData.sessionUri, file, onProgress);

    const { data: completed } = await apiPost<ResourceVersionUploadResult>("/resources/uploads/complete", {
      uploadSessionId: initData.uploadSessionId,
      driveFileId,
    });

    return completed;
  }

  const form = new FormData();
  form.set("file", file);

  return sendFileForm<ResourceVersionUploadResult>(`/resources/${id}/versions`, form, file);
};

export interface SaveResourceSharingInput {
  resourceId: string;
  currentAudience: ResourceAudience;
  targetAudience: PublishAudience;
  existingSessionIds: string[];
  selectedSessionIds: string[];
}

export const publishResource = async (
  id: string,
  audience: Exclude<PublishAudience, "PRIVATE">,
  sessionIds?: string[],
): Promise<ResourceDetail> =>
  (await apiPost<ResourceDetail>(`/resources/${id}/publish`, { audience, ...(sessionIds ? { sessionIds } : {}) })).data;

export const changeResourceVisibility = async (
  id: string,
  audience: "PRIVATE" | "COLLEGE" | "PERMITTED" | "PLATFORM",
  sessionIds?: string[],
  reason?: string,
): Promise<ResourceDetail> => apiPatch<ResourceDetail>(`/resources/${id}/visibility`, { audience, ...(sessionIds ? { sessionIds } : {}), ...(reason ? { reason } : {}) });

export const addResourceGrants = async (id: string, sessionIds: string[]): Promise<ResourceDetail> =>
  (await apiPost<ResourceDetail>(`/resources/${id}/grants`, { sessionIds })).data;

export const shareResources = async (resourceIds: string[], sessionIds: string[]): Promise<ResourceDetail[]> =>
  (await apiPost<ResourceDetail[]>("/resources/share", { resourceIds, sessionIds })).data;

export const revokePlatformResource = async (id: string): Promise<ResourceDetail> =>
  (await apiPost<ResourceDetail>(`/resources/${id}/revoke-platform`, {})).data;

export const deleteTeacherResource = (id: string): Promise<ResourceDetail> =>
  apiDelete<ResourceDetail>(`/resources/${id}`);

export const revokeResourceGrant = (id: string, sessionId: string): Promise<ResourceDetail> =>
  apiDelete<ResourceDetail>(`/resources/${id}/grants/${sessionId}`);

export const saveResourceSharing = async (input: SaveResourceSharingInput): Promise<void> => {
  const selected = [...new Set(input.selectedSessionIds)];
  await changeResourceVisibility(
    input.resourceId,
    input.targetAudience,
    input.targetAudience === "PERMITTED" ? selected : undefined,
  );
};
