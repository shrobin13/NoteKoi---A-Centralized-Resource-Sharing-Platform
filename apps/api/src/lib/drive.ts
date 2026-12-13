import { createHash, createSign } from "node:crypto";
import { createReadStream } from "node:fs";
import { mkdir, rm, writeFile } from "node:fs/promises";
import path from "node:path";
import { Readable } from "node:stream";
import type { StorageProvider } from "../../generated/prisma/enums.js";
import { config } from "../config/index.js";

export interface StoredObject {
  provider: StorageProvider;
  /** Drive file id, or the `PhysicalFile` id that names the local file. */
  fileId: string;
  folderId: string | null;
  webViewLink: string | null;
  webContentLink: string | null;
}

export interface StoreInput {
  buffer: Buffer;
  fileName: string;
  mimeType: string;
  /** Local driver: the `PhysicalFile` id that names the file on disk. */
  fileId: string;
  /** Drive: sub-folder to upload into (defaults to the root folder). */
  folderId?: string | null;
}

export interface StoredFileRef {
  storageProvider: StorageProvider;
  driveFileId: string | null;
  /** Local driver only — the `PhysicalFile` id, i.e. the file name on disk. */
  id: string;
}

export interface ResumableSessionInput {
  fileName: string;
  mimeType: string;
  sizeBytes: number;
  origin?: string;
}

export interface VerifiedDriveFile {
  id: string;
  name: string;
  mimeType: string;
  size: number;
  parents: string[];
  md5Checksum: string | null;
  sha256Checksum: string | null;
  trashed: boolean;
}

export const sha256 = (buffer: Buffer): string => createHash("sha256").update(buffer).digest("hex");

export const storageDriver = (): "GOOGLE_DRIVE" | "LOCAL" =>
  config.storage.provider === "GOOGLE_DRIVE" || config.storage.driver === "google-drive"
    ? "GOOGLE_DRIVE"
    : "LOCAL";

/** The local driver's directory is created on first use, never committed. */
export const localPathOf = (fileId: string): string => path.join(config.storage.localDir, fileId);

const localFile = async (fileId: string): Promise<string> => {
  await mkdir(config.storage.localDir, { recursive: true });

  return localPathOf(fileId);
};

// ── Google Drive Authentication (OAuth 2.0 Refresh Token & Service Account) ──

interface ServiceAccount {
  client_email: string;
  private_key: string;
  token_uri?: string;
}

let cachedToken: { value: string; expiresAt: number } | null = null;

const base64url = (value: string | Buffer): string => Buffer.from(value).toString("base64url");

const accessToken = async (): Promise<string> => {
  if (cachedToken && cachedToken.expiresAt - 60_000 > Date.now()) return cachedToken.value;

  // 1. Prefer OAuth 2.0 User Refresh Token
  if (config.drive.clientId && config.drive.clientSecret && config.drive.refreshToken) {
    const response = await fetch("https://oauth2.googleapis.com/token", {
      method: "POST",
      headers: { "content-type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "refresh_token",
        client_id: config.drive.clientId,
        client_secret: config.drive.clientSecret,
        refresh_token: config.drive.refreshToken,
      }),
    });

    if (!response.ok) {
      const errText = await response.text();
      throw new Error(`Google OAuth token refresh failed (${response.status}): ${errText}`);
    }

    const payload = (await response.json()) as { access_token?: string; expires_in?: number };

    if (!payload.access_token) throw new Error("Google OAuth token response did not include a token");

    cachedToken = {
      value: payload.access_token,
      expiresAt: Date.now() + (payload.expires_in ?? 3600) * 1000,
    };

    return cachedToken.value;
  }

  // 2. Legacy Service Account fallback
  if (config.drive.serviceAccountJson) {
    const parsed: unknown = JSON.parse(config.drive.serviceAccountJson);

    if (
      typeof parsed !== "object" ||
      parsed === null ||
      typeof (parsed as ServiceAccount).client_email !== "string" ||
      typeof (parsed as ServiceAccount).private_key !== "string"
    ) {
      throw new Error("GOOGLE_SERVICE_ACCOUNT_JSON must contain client_email and private_key");
    }

    const account = parsed as ServiceAccount;
    const tokenUri = account.token_uri ?? "https://oauth2.googleapis.com/token";
    const issuedAt = Math.floor(Date.now() / 1000);
    const header = base64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
    const claim = base64url(
      JSON.stringify({
        iss: account.client_email,
        scope: "https://www.googleapis.com/auth/drive.file",
        aud: tokenUri,
        iat: issuedAt,
        exp: issuedAt + 3600,
      }),
    );

    const signer = createSign("RSA-SHA256");
    signer.update(`${header}.${claim}`);
    const signature = signer.sign(account.private_key, "base64url");
    const assertion = `${header}.${claim}.${signature}`;

    const response = await fetch(tokenUri, {
      method: "POST",
      headers: { "content-type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
        assertion,
      }),
    });

    if (!response.ok) {
      throw new Error(`Google Service Account token request failed (${response.status})`);
    }

    const payload = (await response.json()) as { access_token?: string; expires_in?: number };

    if (!payload.access_token) throw new Error("Google OAuth token response did not include a token");

    cachedToken = {
      value: payload.access_token,
      expiresAt: Date.now() + (payload.expires_in ?? 3600) * 1000,
    };

    return cachedToken.value;
  }

  throw new Error("Google Drive credentials are not configured");
};

const driveFetch = async (pathAndQuery: string, init: RequestInit = {}): Promise<Response> => {
  const token = await accessToken();
  const headers = new Headers(init.headers);
  headers.set("authorization", `Bearer ${token}`);

  return fetch(`${config.drive.apiBaseUrl}/${pathAndQuery}`, { ...init, headers });
};

// ── Google Drive Resumable & Verification Helpers ─────────────────────────────

export const createResumableUploadSession = async (
  input: ResumableSessionInput,
): Promise<string> => {
  const token = await accessToken();
  const folderId = config.drive.rootFolderId;
  const metadata = JSON.stringify({
    name: input.fileName,
    parents: folderId ? [folderId] : undefined,
  });

  const headers = new Headers();
  headers.set("authorization", `Bearer ${token}`);
  headers.set("content-type", "application/json; charset=UTF-8");
  headers.set("x-upload-content-type", input.mimeType);
  if (input.sizeBytes > 0) {
    headers.set("x-upload-content-length", String(input.sizeBytes));
  }
  if (input.origin) {
    headers.set("origin", input.origin);
  }

  const response = await fetch(
    "https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&supportsAllDrives=true",
    {
      method: "POST",
      headers,
      body: metadata,
    },
  );

  if (!response.ok) {
    const errText = await response.text();
    throw new Error(`Google Drive resumable session creation failed (${response.status}): ${errText}`);
  }

  const sessionUri = response.headers.get("location");

  if (!sessionUri) {
    throw new Error("Google Drive resumable session response missing Location header");
  }

  return sessionUri;
};

export const verifyUploadedDriveFile = async (
  driveFileId: string,
): Promise<VerifiedDriveFile> => {
  const response = await driveFetch(
    `files/${driveFileId}?fields=id,name,mimeType,size,parents,md5Checksum,sha256Checksum,trashed&supportsAllDrives=true`,
  );

  if (!response.ok) {
    throw new Error(`Google Drive file verification failed (${response.status})`);
  }

  const file = (await response.json()) as {
    id?: string;
    name?: string;
    mimeType?: string;
    size?: string | number;
    parents?: string[];
    md5Checksum?: string;
    sha256Checksum?: string;
    trashed?: boolean;
  };

  if (!file.id) {
    throw new Error("Drive file not found");
  }

  const parents = file.parents ?? [];
  const rootFolderId = config.drive.rootFolderId;

  if (file.trashed) {
    throw new Error("Drive file is trashed");
  }

  if (rootFolderId && !parents.includes(rootFolderId)) {
    throw new Error("Drive file does not belong to root folder");
  }

  return {
    id: file.id,
    name: file.name ?? "file",
    mimeType: file.mimeType ?? "application/octet-stream",
    size: Number(file.size ?? 0),
    parents,
    md5Checksum: file.md5Checksum ?? null,
    sha256Checksum: file.sha256Checksum ?? null,
    trashed: Boolean(file.trashed),
  };
};

export const getDriveFileStream = async (driveFileId: string): Promise<Readable> => {
  const response = await driveFetch(`files/${driveFileId}?alt=media&supportsAllDrives=true`);

  if (!response.ok || !response.body) {
    throw new Error(`Google Drive download failed (${response.status})`);
  }

  return Readable.fromWeb(response.body as Parameters<typeof Readable.fromWeb>[0]);
};

export const deleteDriveFile = async (driveFileId: string): Promise<void> => {
  const response = await driveFetch(`files/${driveFileId}?supportsAllDrives=true`, {
    method: "DELETE",
  });

  if (!response.ok && response.status !== 404) {
    throw new Error(`Google Drive delete failed (${response.status})`);
  }
};

const driveUpload = async (input: StoreInput): Promise<StoredObject> => {
  const folderId = input.folderId ?? config.drive.rootFolderId;
  const metadata = JSON.stringify({
    name: input.fileName,
    parents: folderId ? [folderId] : undefined,
  });
  const boundary = `notekoi-${Date.now().toString(36)}`;
  const body = Buffer.concat([
    Buffer.from(
      `--${boundary}\r\ncontent-type: application/json; charset=UTF-8\r\n\r\n${metadata}\r\n` +
        `--${boundary}\r\ncontent-type: ${input.mimeType}\r\n\r\n`,
    ),
    input.buffer,
    Buffer.from(`\r\n--${boundary}--\r\n`),
  ]);

  const token = await accessToken();
  const uploadBaseUrl = config.drive.apiBaseUrl.replace(/\/drive\/v3\/?$/, "/upload/drive/v3");
  const response = await fetch(
    `${uploadBaseUrl}/files?uploadType=multipart&supportsAllDrives=true&fields=id,webViewLink,webContentLink`,
    {
      method: "POST",
      headers: {
        authorization: `Bearer ${token}`,
        "content-type": `multipart/related; boundary=${boundary}`,
      },
      body,
    },
  );

  if (!response.ok) {
    const errText = await response.text();
    throw new Error(`Google Drive upload failed (${response.status}): ${errText}`);
  }

  const created = (await response.json()) as {
    id?: string;
    webViewLink?: string;
    webContentLink?: string;
  };

  if (!created.id) throw new Error("Google Drive upload response did not include a file id");

  return {
    provider: "GOOGLE_DRIVE",
    fileId: created.id,
    folderId: folderId ?? null,
    webViewLink: created.webViewLink ?? null,
    webContentLink: created.webContentLink ?? null,
  };
};

// ── The storage API the rest of the codebase uses ─────────────────────────────

/** Stores a validated buffer and returns the columns `PhysicalFile` needs. */
export const storeFile = async (input: StoreInput): Promise<StoredObject> => {
  if (storageDriver() === "GOOGLE_DRIVE") return driveUpload(input);

  await writeFile(await localFile(input.fileId), input.buffer);

  return {
    provider: "LOCAL",
    fileId: input.fileId,
    folderId: null,
    webViewLink: null,
    webContentLink: null,
  };
};

/**
 * Streams a stored file back. Downloads are always proxied through the API, so a
 * Drive link never reaches the browser (D18: the file host stays private).
 */
export const openStoredFile = async (file: StoredFileRef): Promise<Readable> => {
  if (file.storageProvider === "GOOGLE_DRIVE") {
    if (!file.driveFileId) throw new Error("PhysicalFile is missing its Drive file id");

    return getDriveFileStream(file.driveFileId);
  }

  return createReadStream(localPathOf(file.id));
};

/** Removes the stored bytes (used when a rejected/replaced version is purged). */
export const removeStoredFile = async (file: StoredFileRef): Promise<void> => {
  if (file.storageProvider === "GOOGLE_DRIVE") {
    if (!file.driveFileId) return;

    await deleteDriveFile(file.driveFileId);
    return;
  }

  await rm(localPathOf(file.id), { force: true });
};
