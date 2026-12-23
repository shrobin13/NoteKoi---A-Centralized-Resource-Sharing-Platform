# NoteKoi Backend Scalability Follow-Ups (Deferred Issues)

Tracked issues intentionally deferred from branch `fix/scalability` to keep releases small and backwards-compatible with installed Android and Web clients.

## 1. `GET /dashboard/counts` Consolidated Badge Endpoint
- **Problem:** `HomeScreen` and `AuthorityBadgeViewModel` independently fetch `moderation/queue`, `verification/students`, `verification/teachers`, `reports`, `deletions/requests`, and `moderation/escalations` to read pending totals.
- **Proposed Fix:** Add a single lightweight endpoint returning the caller's role-scoped pending counts in one request (or parallel SQL count query with optional short Redis TTL).
- **Layer:** Backend + Android.

## 2. Full-Text / Trigram Search Indexes (`pg_trgm` / `tsvector`)
- **Problem:** Keyword searches across `resources` (`title`, `description`, `tags`), `users` (`name`, `email`), `student_profiles` (`regNo`), `audit_logs` (`action`, `actor.name`), and academic structure tables use `ILIKE '%term%'`, causing sequential scans at 50–500 colleges.
- **Proposed Fix:** Enable `pg_trgm` and add GIN trigram indexes (or a generated `tsvector` column + GIN index for `resources`). Create indexes with `CREATE INDEX CONCURRENTLY` outside transactions on live databases.
- **Layer:** Backend (DB migration).

## 3. SQL Aggregation for `GET /resources/:id/stats`
- **Problem:** `getResourceStats` (`src/module/resource/resource.service.ts`) loads every `ResourceStatEvent` row into Node memory and deduplicates `viewerKey` in a JS `Set`. At 500 colleges (~20M events), viral resources will trigger large reads and GC pressure.
- **Proposed Fix:** Replace with SQL `GROUP BY` / `COUNT(DISTINCT viewerKey)` queries or maintain rollup counter columns on `Resource` / `ResourceVersion`. Keep the HTTP response shape unchanged.
- **Layer:** Backend.

## 4. Google Drive Folder Sharding, Object Storage & Quotas
- **Problem:** `src/lib/drive.ts` uploads every file from all colleges, departments, and teachers into a single flat `GOOGLE_DRIVE_ROOT_FOLDER_ID`. Teacher `Folder` hierarchy is DB-only. There are no per-college, per-user, or platform-wide storage quotas (only per-file `MAX_UPLOAD_MB`, default 50 MB / max 200 MB). Shared Drives have ~400k–500k item limits, which 500 colleges (~600k unique files) will exceed. Downloads also proxy through Express with no CDN/cache layer.
- **Proposed Fix:** Shard Drive folders by college/year or migrate to S3/R2-compatible object storage, add per-college/user storage quotas, and evaluate signed edge caching for public `PLATFORM` downloads.
- **Layer:** Backend / Infrastructure.

## 5. Platform Admin `teacherLinks` & `catalog.fileCount` Scope Design
- **Problem:** Both Android (`AdminStructureScreens.kt`) and Web (`catalog-admin.tsx`) read `entry.teacherNames` from `GET /catalog`, so emptying `teacherLinks` for Platform Admin would display `"No teacher yet"` falsely. Web `catalog-admin.tsx` also uses `entry.fileCount > 0` as the `Remove` button guard matching `removeCatalogEntry` (`state: { not: "DELETED" }`).
- **Proposed Fix:** Add optional `?collegeId=` filtering to `GET /catalog` and `GET /semesters/:id`, cap returned `teacherNames` with a total count (e.g. `teacherCount`), and split `fileCount` (visible browse count) from `totalActiveFileCount` / `canDelete` (admin delete guard).
- **Layer:** Backend + Android + Web.

## 6. Doc vs. Implementation Mismatches (Recorded from Redesign Audit)
- **CR Deletion Requests:** `features-by-role.md` and `api-reference.md` state CR/Co-CR can decide deletion requests, while Android UI intentionally exposes deletions to Sub-Admin / Platform Admin only.
- **`includeOtherColleges` & `/resources/browse/*`:** `api-reference.md` lists `includeOtherColleges` as a query parameter on `GET /api/v1/resources`, whereas `NoteKoiApi.kt` does not declare it and does not declare `/resources/browse/*`.
