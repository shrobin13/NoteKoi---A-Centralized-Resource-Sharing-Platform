# NoteKoi Android Redesign — Part 3: Screen-by-Screen Plan

> Every screen, flow, and API endpoint below is verified against `apps/android/core/network/src/main/kotlin/com/notekoi/core/network/NoteKoiApi.kt` and the existing feature modules. **No new features or endpoints are invented.**

---

## Merge / Split / Remove Recommendations

| Current Surface | Action | Reason |
| :--- | :--- | :--- |
| `feature/admin/.../AdminScreen.kt` | **Remove** | Dead 2-line stub file. |
| `feature/auth/.../ProfileSettingsSheet.kt` (`ProfileSettingsBottomSheet` / `ProfileSettingsContent`) | **Remove** | Unused duplicate of `ProfileScreen`. Keep `SignOutConfirmDialog` and `SessionRevokedDialog` (move to `AuthDialogs.kt`). |
| `LibraryScreen`'s `ManageCategoriesBottomSheet` vs. `CrCourseCategoriesScreen` | **Merge** | Use one shared `CourseCategoriesSheet` component invoked from either Course Detail or Console. |
| `NoteKoiFileRow` (`FileListRow.kt`) vs. `NoteKoiRedesignedFileRow` (`FileRowAndBottomBar.kt`) | **Merge** | Migrate all lists to `NoteKoiRedesignedFileRow`, then deprecate/delete legacy `NoteKoiFileRow`. |
| `NoteKoiAuthorityDrawerContent` (25-item drawer) | **Replace** | Replace with a visible `Console` tab opening a compact **Console Hub** with 1 card per role tier + badge rows. |
| `CrUploadQueueScreen`, `CrStudentVerificationScreen`, `CrBatchReportsScreen`, `SubAdmin*` | **Keep separate destinations, unify shell** | Reachable from the Console Hub with one consistent Moderation Queue / Directory template. |
| `AdminHealthScreen` | **Merge into Console Hub top card** | Platform Admin sees health status directly at the top of `Console`, saving a tap. |
| `ProgressiveUploadDialog` | **Convert to single scrolling full-screen form** | Keeps exact `UploadWorker` & `FileValidator` logic; adds sticky `Submit` button and remembers last selected course & audience locally. |
| `ResubmitProfileDialog` | **Convert from `AlertDialog` to full-screen form** | Multi-field identity form needs `imePadding()` and comfortable scrolling. |

---

## 1. Root & Shared Student/Guest Screens

### 1.1 `HomeScreen` — Student & Dual-Role Unified Dashboard
- **Purpose:** Instant overview of status, reading progress, semester courses, and (for authority roles) a single urgent-count shortcut into `Console`.
- **Primary action:** Resume reading or open a course.
- **Layout:** (1) Single status banner (active upload / request-driven offline / failed upload / pending / rejected — with `statusBarsPadding()` when at index 0) → (2) `BookHeader` (greeting, metadata subtitle, read-only search pill, inbox bell with badge, floating book) + overlapping `GlassSurface` `SegmentedSummaryCard` (`Semester X` | `Saved offline`) → (3) *(Dual-role only: **at most one compact urgent-count row** — e.g., `"4 items need review"` → opens `Console`. No individual queue cards or detailed counts on Home!)* → (4) `Continue reading` card → (5) Capped course preview (6) + `"See all"`.
- **Components:** `BookHeader`, `GlassSurface`, `SegmentedSummaryCard`, `ContinueCard`, `NoteKoiCourseCard`, `NoteKoiCompactRetryRow`, `NoteKoiUploadFab`, `NoteKoiBottomBar`.
- **States:** independent loading, empty (with next action), compact retry row (when top offline banner is shown), active upload progress, pending/rejected.
- **APIs:** `GET /api/v1/semesters`, `GET /api/v1/semesters/{id}`, `GET /api/v1/teacher/courses` (teachers), `GET /api/v1/notifications` (badge), Room `ReadingProgressDao` & `DownloadedFileDao`, WorkManager `UploadWorker`. *(Urgent-count total reuses `AuthorityBadgeViewModel` as single source of truth — zero duplicate fetches from `HomeViewModel`!)*
- **Tap path:** Course = 1 tap; Continue reading = 1 tap; Inbox = 1 tap; Console = 1 tap; Saved offline = 2–3 taps.
- **Acceptance criteria:** Dual-role users get the redesigned Home + floating glass bar (`"My Space"` label kept; selected-tab-only labels above `1.5x` font scale); zero duplicate offline banners; **at most one urgent-count row** on Home linking to `Console`; pill aligns to exact half-width on both tabs; Back from course returns to Home.

### 1.2 `LibraryScreen` (Guest Landing, Student, Teacher, Authority)
- **Purpose:** Browse, search, and filter Platform notes, current-semester catalog courses, and (Teachers) linked courses.
- **Primary action:** Open a course or resource.
- **Layout:** `NoteKoiTopAppBar` (title + Inbox bell) → sub-mode segmented toggle (`Courses` | `All files`, plus `My courses` for Teachers; Guests see Platform feed directly) → sticky `NoteKoiSearchBar` + active `FilterChip` bar (Dept, Session, Course, College, File type, Sort) + `Clear all` → paginated `LazyColumn` → `NoteKoiPaginationFooter`.
- **Components:** `NoteKoiTopAppBar`, `NoteKoiSearchBar`, `FilterChip`, `NoteKoiCourseCard`, `NoteKoiRedesignedFileRow`, `NoteKoiPaginationFooter`, `FilterBottomSheet` (`NoteKoiServerSearchPickerContent`).
- **States:** loading skeleton, empty with `Clear filters` / `Refresh`, error with `Retry`, offline fallback message pointing to `Saved offline`, pagination footer loading/retry.
- **APIs:** `GET /api/v1/resources`, `GET /api/v1/resources/platform`, `GET /api/v1/semesters`, `GET /api/v1/semesters/{id}`, `GET /api/v1/teacher/courses`, `GET /api/v1/colleges`, `GET /api/v1/departments`, `GET /api/v1/sessions`, `GET /api/v1/courses`.
- **Tap path:** Search = 1 tap; Filter = 1 tap to sheet + apply; Course = 1 tap.
- **Acceptance criteria:** Pickers use server search + pagination (no unbounded RAM loads); active filters visible without opening sheet; last item scrolls clear of `+ Upload` and floating glass bar (`172dp` bottom padding).

### 1.3 `CourseDetailContent`
- **Purpose:** Browse approved files inside one catalog course grouped by category.
- **Primary action:** Open a file.
- **Layout:** `NoteKoiSubScreenTopBar` (course name + dept/semester + CR/Admin `"Categories"` action icon) → horizontal category `FilterChip`s (`All`, category names) → paginated file list (`NoteKoiRedesignedFileRow`) → `NoteKoiPaginationFooter`.
- **States:** loading, empty category (with `"Show all"` / `"Upload"` if active), error with retry, offline.
- **APIs:** `GET /api/v1/resources` (filtered by `courseId` / `semesterCourseId` / `categoryId`), `POST/PATCH/DELETE /api/v1/catalog/{id}/categories` (CR/Admin via shared `CourseCategoriesSheet`).
- **Tap path:** Back returns to caller (Home or Library).
- **Acceptance criteria:** File count matches Home course card; Back from Home-opened course returns directly to Home.

### 1.4 `ResourceDetailScreen`
- **Purpose:** Inspect metadata, versions, provenance, stats, and perform role-permitted actions on one resource.
- **Primary action:** `Open viewer` (filled button).
- **Layout:** `NoteKoiSubScreenTopBar` (overflow `MoreVert` for Report / Edit / Delete / Promote / Request Promotion) → hero summary card (title, file type badge, `Protected` lock badge, audience pill, uploader/college provenance) → primary CTA `Open viewer` + secondary `Save offline` / `Update offline` → Stats strip (views/downloads/offline where allowed) → Version history list → Action sheets (`EditMetadataBottomSheet`, `UploadVersionBottomSheet`, `PublishGrantsBottomSheet`, `RequestPromotionBottomSheet`, `DeleteConfirmationBottomSheet`, `ReportBottomSheet`).
- **States:** loading, deleted/missing/no-permission inline state, offline readable when cached in Room/`ProtectedFileVault`, version upload progress.
- **APIs:** `GET /api/v1/resources/{id}`, `GET /api/v1/resources/{id}/stats`, `GET /api/v1/resources/{id}/versions`, `GET /api/v1/resources/{id}/download`, `PATCH /api/v1/resources/{id}`, `POST /api/v1/resources/{id}/versions`, `POST/DELETE /api/v1/resources/{id}/grants`, `POST /api/v1/resources/{id}/publish`, `POST /api/v1/resources/{id}/promote`, `POST /api/v1/resources/{id}/promotion-requests`, `POST /api/v1/resources/{id}/revoke-platform`, `DELETE /api/v1/resources/{id}`, `POST /api/v1/reports`, `POST /api/v1/deletions/resources/{id}`.
- **Acceptance criteria:** Zero hardcoded `Color(0x...)`; vault/encryption/download logic **untouched**; all overflow actions `≥ 48dp`; destructive delete requires `AlertDialog` or confirmation sheet.

### 1.5 `InAppDocumentViewerScreen`
- **Purpose:** Read PDF/images safely in-app with page tracking, zoom, and screenshot blocking for protected files.
- **Primary action:** Read / zoom / save offline.
- **Layout:** Dedicated `NoteKoiViewerTheme` dark surface tokens (retiring all 30 hardcoded `Color(0x...)`) → compact `TopAppBar` (title, page indicator `X / Y`, Save offline) → protected security strip (when `isProtected`) → lazy `PdfRenderer` pages with pinch/double-tap zoom + subtle diagonal identity watermark.
- **States:** loading stream, render error with Retry / Save offline hint, offline encrypted vault read.
- **APIs:** `GET /api/v1/resources/{id}/download` (or local `ProtectedFileVault` / `EphemeralPreviewCache`), Room `ReadingProgressDao`.
- **Acceptance criteria:** **`FLAG_SECURE` add/clear behavior and `ProtectedFileVault` AES-256-GCM handling strictly unchanged**; zero hardcoded `Color(0x...)` literals; page progress resumes in Home `Continue reading`.

### 1.6 `MySpaceScreen` & `FolderDetailScreen`
- **Purpose:** Personal uploads, teacher folders (up to depth 5), bulk share, teacher promotion requests, and Saved offline files.
- **Primary action:** Upload / open file / organize folder.
- **Layout:** `NoteKoiTopAppBar` → segmented sub-tabs (`Uploads`, `Folders`, `Saved offline` — all with sliding pill or M3 `PrimaryTabRow`) → sticky search/status filter (Uploads) + contextual multi-select bar for Teachers (`Share`, `Move to folder`, `Clear`) → paginated lists (`172dp` bottom padding). `FolderDetailScreen` uses `NoteKoiSubScreenTopBar` + subfolders section + files section + `+ New subfolder` action.
- **States:** loading, empty (with `Upload` / `Create folder` / `Browse Library` CTA), error with retry, offline (Saved offline stays fully usable).
- **APIs:** `GET /api/v1/resources/mine`, `GET/POST/PATCH/DELETE /api/v1/folders`, `POST /api/v1/resources/share`, `GET /api/v1/promotion-requests`, Room `DownloadedFileDao`.
- **Acceptance criteria:** Folder rename/create uses `ModalBottomSheet` (consistent with Admin); destructive delete uses `AlertDialog`; bulk share session picker uses `NoteKoiServerSearchPickerContent` (fixes silent 100-item cap).

### 1.7 `SavedOfflineScreen` (Guest tab & My Space sub-tab)
- **Purpose:** Read locally saved standard and encrypted `Protected` files without network.
- **Primary action:** Open saved file or update outdated offline copy.
- **Layout:** Optional storage summary line → `NoteKoiRedesignedFileRow` list (showing `Saved offline`, `Protected`, and `Update available` badge when `latestKnownVersionNo > versionNo`).
- **APIs:** Room `DownloadedFileDao` (updates trigger `GET /api/v1/resources/{id}/download`).
- **Acceptance criteria:** Works fully offline; outdated indicator pairs icon + text (not color alone).

### 1.8 `InboxScreen`
- **Purpose:** Review notifications (verification, moderation, reports, promotions) and mark read.
- **Primary action:** Tap notification to deep-link to resource, My Space, Library, or Console.
- **Layout:** `NoteKoiSubScreenTopBar` (unread count subtitle + `"Mark all read"` `TextButton`) → paginated `LazyColumn` of notification cards (icon, bold title if unread, body, timestamp `≥ 12sp`, gold unread dot + `"Unread"` label).
- **States:** loading, empty (`"All caught up"` + `Browse Library`), error with retry, offline.
- **APIs:** `GET /api/v1/notifications`, `POST /api/v1/notifications/{id}/read`, `POST /api/v1/notifications/read-all`.
- **Acceptance criteria:** Zero `11sp` timestamps; unread badge updates live on Home/top bar after mark-read.

### 1.9 `ProfileScreen`
- **Purpose:** Identity, institutional scope, active roles, display name edit, local storage meter, preview cache clear, sign out.
- **Primary action:** Save display name or Sign out (danger tonal button).
- **Layout:** Scrollable cards (`Identity`, `Institutional Context`, `Active Governance Roles`, `Account Settings`, `Local Offline Storage`, `Sign out`). Rejection banner pinned at top if `REJECTED` with `Edit & resubmit`.
- **APIs:** `PATCH /api/v1/users/me`, `POST /api/v1/auth/logout`, Room `DownloadedFileDao`.
- **Acceptance criteria:** Zero `11sp` expiry dates; `116dp` bottom padding on phone so Sign out clears the floating glass bar; `SignOutConfirmDialog` uses `AlertDialog`.

---

## 2. Auth & Upload Flows

### 2.1 `AuthFlowScreen` (Login, Register, Verify OTP, Forgot Password, Reset Password)
- **Purpose:** Sign in, create Student/Teacher account, verify email OTP, reset password.
- **Primary action:** Single bottom primary `Button` per step (`Sign in`, `Create account`, `Verify email`, `Send code`, `Reset password`).
- **Layout:** Centered column (`maxWidth = 480dp`), brand mark, step title, `RateLimitBanner` inline when rate-limited, `OutlinedTextField`s with clear `supportingText`, server-searched College/Dept/Session pickers on Register.
- **APIs:** `POST /api/v1/auth/login`, `/register`, `/verify-email`, `/resend-verification`, `/forgot-password`, `/reset-password`, `GET /api/v1/colleges`, `/colleges/{id}/departments`, `/departments/{id}/sessions`.
- **Acceptance criteria:** **Auth/token-refresh logic untouched**; `imePadding()` keeps primary CTA visible; back steps cleanly back to Login/Guest.

### 2.2 `ResubmitProfileDialog` → Full-Screen Form
- **Purpose:** Let rejected Students/Teachers fix registration details and resubmit.
- **Layout:** Full-screen `Scaffold` with `NoteKoiSubScreenTopBar`, rejection reason card at top, editable fields with server-searched pickers, sticky `Resubmit profile` button.
- **APIs:** `PATCH /api/v1/users/me/resubmit`.

### 2.3 `ProgressiveUploadDialog` → Single Scrolling Full-Screen Upload Form
- **Purpose:** Upload a resource with validation, remembering the last used course and audience locally for fast repeat uploads.
- **Layout:** One scrolling full-screen `Scaffold` with `NoteKoiSubScreenTopBar`, `imePadding()`, file picker section, metadata fields, server-searched Course & Session pickers, audience/protected toggles (pre-filled with last remembered course & audience), optional folder picker, inline `FileValidator` messages, and a **sticky bottom `Submit` button**. Enqueues existing `UploadWorker` unchanged.
- **APIs:** `POST /api/v1/auth/upload-token`, `POST /api/v1/resources/uploads/init`, `POST /api/v1/resources/uploads/complete`, `POST /api/v1/resources`, `GET /api/v1/courses`, `GET /api/v1/sessions`, `GET /api/v1/folders`.
- **Acceptance criteria:** **`UploadWorker` and `FileValidator` logic untouched**; last course & audience remembered locally (no new API endpoint); Course/Session pickers paginate and search server-side; background upload progress appears on Home `ActiveUploadCard`.

---

## 3. Unified `Console` Hub (Replaces Hidden Drawer)

- **Purpose:** Single visible entry tab for CR/Co-CR, Sub-Admin, and Platform Admin.
- **Layout:** `BookHeader` (`isAdminTone = true` deep plum `#24102F`) with Platform Health summary (for Platform Admin) → 1 compact grouped card per role tier listing every destination with live count badge (`≥ 12sp`). On tablets (`Expanded`), left list stays visible beside the active console destination.
- **APIs:** single shared `AuthorityBadgeViewModel` calling count-only `pageSize = 1` where supported.

### 3.1 CR / Co-CR Screens (8 destinations, Template 5/6)
1. **Upload Queue** (`CrUploadQueueScreen`) — filter chips (`Pending`, `Claimed`), Claim / Open preview / Approve / Reject (reason sheet). APIs: `GET /api/v1/moderation/queue`, `POST .../open`, `.../approve`, `.../reject`.
2. **Moderation History** (`CrModerationHistoryScreen`) — paginated audit of past CR decisions. API: `GET /api/v1/moderation/history`.
3. **Bulk Promote** (`CrBulkPromoteScreen`) — search + multi-select + sticky confirm bar. API: `POST /api/v1/resources/promote/bulk`.
4. **Student Verification** (`CrStudentVerificationScreen`) — pending student cards with Reg No (`IBM Plex Mono`), Approve / Reject (reason sheet). APIs: `GET /api/v1/users/verification/students`, `POST .../approve`, `.../reject`.
5. **Batch Directory** (`CrBatchDirectoryScreen`) — server-searched paginated student list. API: `GET /api/v1/users/batch`.
6. **Batch Reports** (`CrBatchReportsScreen`) — status filter, Open resource, Resolve / Dismiss / Escalate to Sub-Admin (note sheet). APIs: `GET /api/v1/reports`, `POST .../resolve`, `.../dismiss`, `POST /api/v1/moderation/escalations`.
7. **Course Categories** (`CrCourseCategoriesScreen` → shared `CourseCategoriesSheet`) — Semester/Course picker + CRUD categories. APIs: `GET /api/v1/catalog`, `POST/PATCH/DELETE /api/v1/catalog/{id}/categories`.
8. **Promotion Requests** (`CrPromotionRequestsScreen`) — read-only/action status list for batch promotion requests. API: `GET /api/v1/promotion-requests`, `POST .../approve`, `.../dismiss`.

### 3.2 Sub-Admin Screens (7 destinations, Template 5/6)
*(Note: per locked Step 2 decision, UI keeps deletion approval strictly Sub-Admin only.)*
1. **Teacher Verification** — `GET /api/v1/users/verification/teachers`, `POST .../approve`, `.../reject` (sheet for department assignment).
2. **CR / Co-CR Roles** — filter by role/dept/session, revoke (`AlertDialog`), appoint sheet (`NoteKoiServerSearchPickerContent` for dept/session/student). APIs: `GET/POST /api/v1/users/roles`, `POST .../revoke`.
3. **College Students** — server-searched, paginated directory (`GET /api/v1/users/students`).
4. **College Teachers** — directory + `ManageTeacherDepartmentsSheet` (`GET /api/v1/users/teachers`, `PUT /api/v1/users/teachers/{profileId}/departments`).
5. **Reports** — status filter, Open resource, Resolve / Dismiss with note **sheet** (replacing `AlertDialog`). APIs: `GET /api/v1/reports`, `POST .../resolve`, `.../dismiss`.
6. **Deletion Requests** — Approve / Deny (`AlertDialog` confirm). APIs: `GET /api/v1/deletions/requests`, `POST .../approve`, `.../deny`.
7. **CR Escalations** — Decide sheet. APIs: `GET /api/v1/moderation/escalations`, `POST .../decide`.

### 3.3 Platform Admin Screens (10 → 9 destinations; Health merged into Console Hub)
All CRUD screens share Template 6 (`NoteKoiSearchBar` + active filters + paginated list + `ModalBottomSheet` form + `AlertDialog` delete confirm):
1. **System Health** — merged into top card of Console Hub (`GET /health`).
2. **Colleges** — CRUD + `ManageCollegeDepartmentsSheet` (`GET/POST/PATCH/DELETE /api/v1/colleges`, `.../departments`).
3. **Departments** — CRUD (`GET/POST/PATCH/DELETE /api/v1/departments`).
4. **Sessions** — dept/status filter, paginated CRUD (`GET/POST/PATCH/DELETE /api/v1/sessions`).
5. **Courses** — dept/semester/status filter, paginated CRUD (`GET/POST/PATCH/DELETE /api/v1/courses`).
6. **Semesters 1–8** — list + rename sheet (`GET/PATCH /api/v1/semesters`).
7. **Global Catalog** — semester + dept filter, add/rename/delete catalog entry (`GET/POST/PATCH/DELETE /api/v1/catalog`).
8. **Sub Admins** — college filter, revoke (`AlertDialog`), appoint sheet (`GET /api/v1/users/roles`, `POST /api/v1/users/roles/sub-admin`, `POST .../revoke`).
9. **Resource Overrides** — search + college/dept/audience/state filters, override sheet + force-delete (`AlertDialog` with required reason). APIs: `GET /api/v1/resources`, `PATCH/DELETE /api/v1/admin/resources/{id}`.
10. **Audit Logs** — search + targetType filter, paginated read-only cards (`GET /api/v1/admin/audit-logs`).

### 3.4 Teacher Tools (Integrated into Shared Tabs)
- `LibraryScreen` → `My courses` sub-tab + `TeacherCourseLinkerBottomSheet` (`GET/POST/DELETE /api/v1/teacher/courses`).
- `MySpaceScreen` → `BulkShareBottomSheet` (`POST /api/v1/resources/share`), `TeacherPromotionRequestsSheet` (`GET /api/v1/promotion-requests`), folder CRUD (`GET/POST/PATCH/DELETE /api/v1/folders`).
- `ResourceDetailScreen` → `PublishGrantsBottomSheet` (`POST/DELETE /api/v1/resources/{id}/grants`), `RequestPromotionBottomSheet` (`POST /api/v1/resources/{id}/promotion-requests`).
