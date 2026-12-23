# NoteKoi Android Redesign — Part 1: Audit

> Scope: read-only audit of `apps/android/` on branch `redesign/android-ui` at commit `d7387fe`. No feature code modified. All paths, counts, and endpoints verified directly against the codebase.

---

## 1. Screen, Dialog, Sheet & Overlay Inventory by Role

Status legend:
- **Redesigned** — uses Royal Plum & Gold tokens + Step 4/5 components + floating glass bar/motion.
- **Legacy** — uses pre-redesign Material 3 layouts, older card/row/picker patterns, or hardcoded colors/sizes.
- **Shared** — used across multiple roles (marked with current status).
- **Dead / Unused** — exists in source but not wired into navigation.

### 1.1 Guest (Unauthenticated)
| Surface | Kind | File | Status |
| :--- | :--- | :--- | :--- |
| `LibraryScreen` (Platform feed) | Tab screen (`LIBRARY`) | `feature/library/.../LibraryScreen.kt` | Legacy (Shared) |
| `CourseDetailContent` | Nested screen | `feature/library/.../LibraryScreen.kt:962` | Legacy (Shared) |
| `FilterBottomSheet` | Modal bottom sheet | `feature/library/.../LibraryScreen.kt:1251` | Legacy (Shared) |
| `ResourceDetailScreen` | Full screen overlay | `feature/resource/.../ResourceDetailScreen.kt:77` | Legacy (Shared) |
| `InAppDocumentViewerScreen` | Full screen overlay (`FLAG_SECURE` when protected) | `feature/resource/.../ResourceDetailScreen.kt:1017` | Legacy (Shared) |
| `SavedOfflineScreen` (`SAVED_OFFLINE` & `ACCOUNT` tabs) | Tab screen | `feature/myspace/.../MySpaceScreens.kt:1663` | Legacy (Shared) — **note:** `ACCOUNT` tab renders `SavedOfflineScreen` if reached (`MainActivity.kt:648`), normally intercepted to open `AuthFlowScreen` |
| `AuthFlowScreen` (`LoginSection`, `RegisterSection`, `VerifyOtpSection`, `ForgotPasswordSection`, `ResetPasswordSection`) | Full screen overlay | `feature/auth/.../AuthScreens.kt:59` | Legacy |
| `RateLimitBanner` | Inline banner | `feature/auth/.../AuthScreens.kt:319` | Legacy |
| `SessionRevokedDialog` | AlertDialog | `feature/auth/.../ProfileSettingsSheet.kt:428` | Legacy (Shared) |

### 1.2 Pending / Rejected Verification (Student or Teacher)
| Surface | Kind | File | Status |
| :--- | :--- | :--- | :--- |
| `HomeScreen` (with `VerificationPending` / `VerificationRejected` banner) | Tab screen | `feature/home/.../HomeScreen.kt` | Redesigned (student-only) / Legacy (teacher) |
| `ResubmitProfileDialog` (`ResubmitProfileContent`) | Dialog / modal form | `feature/auth/.../AuthScreens.kt:1354` | Legacy (Shared) |
| `LibraryScreen` (Platform browse only) | Tab screen | `feature/library/.../LibraryScreen.kt` | Legacy (Shared) |
| `ProfileScreen` (with rejection banner + resubmit CTA) | Tab screen | `feature/inbox/.../ProfileScreen.kt:37` | Legacy (Shared) |
| `InboxScreen` | Full screen overlay | `feature/inbox/.../InboxScreen.kt:112` | Legacy (Shared) |
| `SavedOfflineScreen` | Tab screen | `feature/myspace/.../MySpaceScreens.kt:1663` | Legacy (Shared) |

### 1.3 Student (Active, Student-Only)
| Surface | Kind | File | Status |
| :--- | :--- | :--- | :--- |
| `HomeScreen` (`StudentHeroHeader`, `SegmentedSummaryCard`, `ContinueCard`, `StudentCoursesPreview`, `ActiveUploadCard`, single `NetworkOfflineBanner`, compact retry rows) | Tab screen (`HOME`) | `feature/home/.../HomeScreen.kt` | **Redesigned** |
| Floating `NoteKoiBottomBar` + positioned `NoteKoiUploadFab` | Persistent shell chrome | `app/.../MainActivity.kt` + `core/ui/.../FileRowAndBottomBar.kt` | **Redesigned** |
| `LibraryScreen` (Catalog Courses / All Files / Search) | Tab screen (`LIBRARY`) | `feature/library/.../LibraryScreen.kt:76` | Legacy (Shared) |
| `CourseDetailContent` | Nested screen | `feature/library/.../LibraryScreen.kt:962` | Legacy (Shared) |
| `FilterBottomSheet` | Modal bottom sheet | `feature/library/.../LibraryScreen.kt:1251` | Legacy (Shared) |
| `MySpaceScreen` (Uploads, Folders, Saved offline tabs) | Tab screen (`MY_SPACE`) | `feature/myspace/.../MySpaceScreens.kt` | Legacy (Shared) |
| `FolderDetailScreen` | Nested screen | `feature/myspace/.../MySpaceScreens.kt:1392` | Legacy (Shared) |
| `FolderPickerBottomSheet` | Modal bottom sheet | `feature/myspace/.../MySpaceScreens.kt:1833` | Legacy (Shared) |
| Create/Edit/Delete Folder & Delete Resource dialogs | AlertDialogs (×4) | `feature/myspace/.../MySpaceScreens.kt:112,154,191,1675,2051` | Legacy (Shared) |
| `ProfileScreen` | Tab screen (`PROFILE`) | `feature/inbox/.../ProfileScreen.kt:37` | Legacy (Shared) |
| `InboxScreen` | Full screen overlay | `feature/inbox/.../InboxScreen.kt:112` | Legacy (Shared) |
| `ProgressiveUploadDialog` (`UploadResourceContent`) | Full-screen dialog/Scaffold | `feature/upload/.../UploadScreens.kt:215` | Legacy (Shared) |
| `ResourceDetailScreen` + `InAppDocumentViewerScreen` | Full screen overlays | `feature/resource/.../ResourceDetailScreen.kt` | Legacy (Shared) |
| `EditMetadataBottomSheet`, `UploadVersionBottomSheet`, `DeleteConfirmationBottomSheet`, `ReportBottomSheet` | Modal bottom sheets | `feature/resource/.../ResourceDetailScreen.kt:1479–2038` | Legacy (Shared) |
| `SignOutConfirmDialog` | AlertDialog | `feature/auth/.../ProfileSettingsSheet.kt:361` | Legacy (Shared) |

### 1.4 CR / Co-CR (Dual-role: Student + Authority Drawer)
All Student surfaces (currently using **Legacy** `HomeScreen` sections + legacy `NavigationBar` because `isStudentOnlyUser(user)` returns `false` when CR/Co-CR role is present), **plus** 8 drawer screens in `feature/review/`:

| Surface | Kind | File | Status |
| :--- | :--- | :--- | :--- |
| `NoteKoiAuthorityDrawerContent` | Modal/Permanent Drawer | `app/.../AuthorityNavigation.kt:279` | Legacy (Shared) |
| `CrUploadQueueScreen` | Console screen | `feature/review/.../CrGovernanceScreens.kt:62` | Legacy |
| `CrModerationHistoryScreen` | Console screen | `feature/review/.../CrGovernanceScreens.kt:233` | Legacy |
| `CrBulkPromoteScreen` | Console screen | `feature/review/.../CrGovernanceScreens.kt:389` | Legacy |
| `CrStudentVerificationScreen` | Console screen | `feature/review/.../CrGovernanceScreens.kt:600` | Legacy |
| `CrBatchDirectoryScreen` | Console screen | `feature/review/.../CrGovernanceScreens.kt:733` | Legacy |
| `CrBatchReportsScreen` | Console screen | `feature/review/.../CrGovernanceScreens.kt:872` | Legacy |
| `CrCourseCategoriesScreen` + `CategoryNameDialog` | Console screen + AlertDialog | `feature/review/.../CrGovernanceScreens.kt:1045,1296` | Legacy |
| `CrPromotionRequestsScreen` | Console screen | `feature/review/.../CrGovernanceScreens.kt:1354` | Legacy |
| `ManageCategoriesBottomSheet` | Modal bottom sheet | `feature/library/.../LibraryScreen.kt:1459` | Legacy |
| Shared moderation sheets/dialogs (`GovernanceCommon.kt`: 2 sheets + 1 AlertDialog) | Sheets / Dialog | `feature/review/.../GovernanceCommon.kt:239,320,396` | Legacy (Shared) |

### 1.5 Teacher (Faculty)
All Student-like root tabs (`Home`, `Library`, `My Space`, `Profile`) with Teacher-specific modes:
- `HomeScreen` — `LegacyContinueReading` + `LegacyCoursesList` (linked courses), Legacy `NavigationBar`.
- `LibraryScreen` — adds `MY_COURSES` sub-tab + `TeacherCourseLinkerBottomSheet` (`LibraryScreen.kt:1604`).
- `MySpaceScreen` — adds `BulkShareBottomSheet` (`MySpaceScreens.kt:1871`), `TeacherPromotionRequestsSheet` (`MySpaceScreens.kt:1898`), and folder management.
- `ResourceDetailScreen` — adds `PublishGrantsBottomSheet` (`ResourceDetailScreen.kt:1751`) and `RequestPromotionBottomSheet` (`ResourceDetailScreen.kt:1882`).

### 1.6 Sub-Admin (College Governance, often Teacher + Sub-Admin)
Root tabs (Legacy `HomeScreen` with `LegacySubAdminCard` + `LegacyActivityFeed`) **plus** 7 drawer screens in `feature/review/SubAdminGovernanceScreens.kt`:
| Surface | Kind | File | Status |
| :--- | :--- | :--- | :--- |
| `SubAdminTeacherVerificationScreen` + `TeacherVerifySheet` | Console + Sheet | `SubAdminGovernanceScreens.kt:55,176` | Legacy |
| `SubAdminRolesScreen` + `AppointCrSheet` | Console + Sheet | `SubAdminGovernanceScreens.kt:280,601` | Legacy |
| `SubAdminStudentsScreen` | Console screen | `SubAdminGovernanceScreens.kt:870` | Legacy |
| `SubAdminTeachersScreen` + `ManageTeacherDepartmentsSheet` | Console + Sheet | `SubAdminGovernanceScreens.kt:1116,1334` | Legacy |
| `SubAdminReportsScreen` + `ReportDecisionNoteDialog` | Console + AlertDialog | `SubAdminGovernanceScreens.kt:1371,1539` | Legacy |
| `SubAdminDeletionsScreen` | Console screen | `SubAdminGovernanceScreens.kt:1623` | Legacy |
| `SubAdminEscalationsScreen` | Console screen | `SubAdminGovernanceScreens.kt:1823` | Legacy |

### 1.7 Platform Admin (Global Governance)
Root tabs (Legacy `HomeScreen` with `LegacyPlatformAdminCard` + `LegacyActivityFeed`) **plus** 10 drawer screens in `feature/admin/`:
| Surface | Kind | File | Status |
| :--- | :--- | :--- | :--- |
| `AdminHealthScreen` | Console screen | `AdminStructureScreens.kt:58` | Legacy |
| `AdminCollegesScreen` + `CollegeFormSheet` + `ManageCollegeDepartmentsSheet` | Console + 2 Sheets | `AdminStructureScreens.kt:573,786,849` | Legacy |
| `AdminDepartmentsScreen` + `DepartmentFormSheet` | Console + Sheet | `AdminStructureScreens.kt:1000,1187` | Legacy |
| `AdminSessionsScreen` + `SessionFormSheet` | Console + Sheet | `AdminStructureScreens.kt:1250,1497` | Legacy |
| `AdminCoursesScreen` + `CourseFormSheet` | Console + Sheet | `AdminStructureScreens.kt:1626,1900` | Legacy |
| `AdminSemestersScreen` | Console + AlertDialog | `AdminStructureScreens.kt:2021,2048` | Legacy |
| `AdminCatalogScreen` + `AddCatalogCourseSheet` | Console + Sheet + AlertDialog | `AdminStructureScreens.kt:2160,2253,2402` | Legacy |
| `AdminSubAdminsScreen` + `AppointSubAdminSheet` | Console + Sheet | `AdminGovernanceScreens.kt:64,321` | Legacy |
| `AdminOverridesScreen` + `AdminOverrideResourceSheet` | Console + Sheet | `AdminGovernanceScreens.kt:550,901` | Legacy |
| `AdminAuditLogsScreen` | Console screen | `AdminGovernanceScreens.kt:1147` | Legacy |
| Shared `AdminFilterBottomSheet` + Confirm `AlertDialog` | Sheet / Dialog | `AdminCommon.kt:291,348`, `AdminStructureScreens.kt:498` | Legacy (Shared) |

### 1.8 Dead / Unused Code Found
- `feature/admin/.../AdminScreen.kt` (2 lines: obsolete comment only).
- `feature/auth/.../ProfileSettingsSheet.kt` (`ProfileSettingsBottomSheet` / `ProfileSettingsContent` unused — only `SignOutConfirmDialog` and `SessionRevokedDialog` are wired into `MainActivity.kt`).

---

## 2. Inconsistency Audit (with File Evidence)

### Pattern A — Hardcoded Colors (30 sites, all in one file)
- `feature/resource/.../ResourceDetailScreen.kt` contains **30 hardcoded `Color(0x...)` values** from the old dark-green Pine theme:
  - Viewer chrome/background: `0xFF101310`, `0xFF1A1F1A`, `0xFF2E332E`, `0xFF4F554F` (`ResourceDetailScreen.kt:1080–1435`)
  - Mint accent & text: `0xFF89D6A8`, `0xFFEFF2ED`, `0xFFB0B5AF` (`ResourceDetailScreen.kt:1092–1465`)
  - Protected banner purple: `0xFF4F378B`, `0xFFE9DDFF`, `0xFF22095D` (`ResourceDetailScreen.kt:1365–1419`)
  - PDF page paper: `0xFFFAF9F5`, `0xFF1F241F` (`ResourceDetailScreen.kt:1251,2237,2243`)
- All other scanned files have `0` hardcoded `Color(0x...)` literals.

### Pattern B — Text Below `12sp` Minimum (16 sites across 7 files)
| File | Count | Lines / Context |
| :--- | ---: | :--- |
| `core/ui/.../Components.kt` | 5 | `218` (`11.5.sp`), `256` (`10.sp`), `394` (`11.5.sp`), `747` (`10.sp`), `815` (`10.sp`) — legacy badges/subtitles |
| `core/ui/.../ScalePickers.kt` | 4 | `170, 432, 705, 834` (`11.sp`) — picker chips/counts |
| `core/ui/.../FileListRow.kt` | 3 | `121, 266, 752` (`11.sp`) — legacy file row metadata/badges |
| `app/.../AuthorityNavigation.kt` | 1 | `440` (`11.sp`) — drawer badge count |
| `feature/inbox/.../InboxScreen.kt` | 1 | `353` (`11.sp`) — notification timestamp |
| `feature/inbox/.../ProfileScreen.kt` | 1 | `319` (`11.sp`) — role expiry date |
| `feature/myspace/.../MySpaceScreens.kt` | 1 | `713` (`10.sp`) — upload badge |

### Pattern C — Top Bars & Nested Scaffolds
- **5 different top-bar approaches:**
  1. `BookHeader` (custom curved plum header) — Student Home only (`HomeScreen.kt`).
  2. `NoteKoiTopAppBar` — outer shell for Library, My Space, Profile, and all Authority Consoles (`MainActivity.kt:460`).
  3. `NoteKoiSubScreenTopBar` — Inbox overlay (`MainActivity.kt:303`) and Course Detail (`LibraryScreen.kt:990`).
  4. Raw Material `TopAppBar` — `ResourceDetailScreen.kt:130`, `InAppDocumentViewerScreen` (`ResourceDetailScreen.kt:1320`), `FolderDetailScreen` (`MySpaceScreens.kt:1397`).
  5. Double `Scaffold` nesting — `AdminDestinationHost`, `ReviewDestinationHost`, `LibraryScreen`, `MySpaceScreens`, `UploadScreens` each mount inner `Scaffold`s inside `MainActivity`'s outer `Scaffold`, causing inconsistent inset handling and snackbar positioning.
- **Note:** `LibraryScreen.kt:119,264` also hides/duplicates top-bar chrome depending on mode.

### Pattern D — Dialog vs. Bottom Sheet Inconsistency
- **Create/Edit forms** use `NoteKoiModalBottomSheet` in Admin (`CollegeFormSheet`, `DepartmentFormSheet`, `SessionFormSheet`, `CourseFormSheet`, `AddCatalogCourseSheet`) and Resource (`EditMetadataBottomSheet`, `UploadVersionBottomSheet`), **but** `AlertDialog` in CR (`CategoryNameDialog`, `CrGovernanceScreens.kt:1306`) and My Space (folder rename/create dialogs, `MySpaceScreens.kt:112–191`), and a **full-screen `Scaffold` dialog** for Upload (`UploadScreens.kt:215`).
- **Decision/Reject notes** use `NoteKoiModalBottomSheet` for Teacher Verify (`SubAdminGovernanceScreens.kt:176`) and `ReportBottomSheet` (`ResourceDetailScreen.kt:2038`), **but** `AlertDialog` for `ReportDecisionNoteDialog` (`SubAdminGovernanceScreens.kt:1539`) and `GovernanceCommon.kt:396`.
- **Destructive confirms** mix `AlertDialog` (`SignOutConfirmDialog`, `AdminCommon.kt:291`, `MySpaceScreens.kt:1675,2051`) with `NoteKoiModalBottomSheet` (`DeleteConfirmationBottomSheet`, `ResourceDetailScreen.kt:1975`).

### Pattern E — Cards, List Rows & Corner Radii Drift
- **Two competing file-row components:** legacy `NoteKoiFileRow` (`FileListRow.kt`) vs. redesigned `NoteKoiRedesignedFileRow` (`FileRowAndBottomBar.kt`).
- **Corner radii drift across 15 files:** `RoundedCornerShape` appears **272 times** in `feature/` mixing `6.dp`, `8.dp`, `10.dp`, `12.dp`, `14.dp`, `16.dp`, `18.dp`, `22.dp`, `28.dp`, and `999.dp` instead of `NoteKoiTokens.radii` (`xs`–`xl`, `pill`).
- **Button heights/styles:** `NoteKoiUploadFab` uses `12.dp` corner + `primaryContainer`; `SegmentedSummaryCard` uses pill button + `adminHeader` fill; `ProfileScreen` uses `10.dp` corner `Button`; legacy screens mix `OutlinedButton`, `TextButton`, and `FilledTonalButton`.

### Pattern F — Empty, Error & Offline States
- Redesigned Student Home uses `NoteKoiSectionState` + single top `NetworkOfflineBanner` + `NoteKoiCompactRetryRow`.
- Legacy screens mix `NoteKoiEmptyState` (`Components.kt`), `NoteKoiInlineStateCard` (`RedesignStateViews.kt`), raw `LinearProgressIndicator` (`HomeScreen.kt` legacy), and ad-hoc `Text("Unable to render document")`.

### Pattern G — Navigation Chrome Split
- **Student-only phone:** floating glass `NoteKoiBottomBar` + positioned `NoteKoiUploadFab` + `BookHeader`.
- **CR / Teacher / Sub-Admin / Platform Admin phone:** old Material 3 `NavigationBar` + `NoteKoiTopAppBar` + legacy `HomeScreen` + hidden hamburger drawer for all 7–10 console screens.
- Dual-role users (e.g., Teacher + Sub-Admin or Student + CR) do **not** get the redesigned Home or floating glass bar.

### Pattern H — Search, Filters & Unbounded Pickers
- Admin structure screens (`Colleges`, `Departments`, `Courses`) fetch all rows client-side (`visibleCount = 20` slicing).
- `UploadScreens` and `ResourceDetailScreen` session pickers omit pagination/department scoping.
- `HomeViewModel` and `AuthorityBadgeViewModel` duplicate badge count requests (`listModerationQueue`, `listPendingStudents`, `listPendingTeachers`, `listReports`) on Home load; `AuthorityBadgeViewModel` also fetches full default page payloads just to read `meta?.total ?: data.size` (note: `fix/scalability` addresses server-side pagination/`meta.total` separately).

---

## 3. Top 5 Tasks per Role (Current vs. Target Tap Counts)

*(Starting from each role's landing screen; excludes typing and OS file-picker taps. Rollout step numbers match `ROLLOUT.md`.)*

### Guest
| Task | Current Taps | Target Taps | Achieved? | Step / Note |
| :--- | :--- | :--- | :--- | :--- |
| 1. Browse/search a public note | **3** (Library → Search/Filter → Tap note) | **2** | **Yes** | R5 (inline search bar always visible on Library) |
| 2. Read a PDF/file | **2** (Tap note → Open viewer) | **2** | **Yes** | R2 (keeps explicit metadata/security view first) |
| 3. Check saved offline files | **2** (Saved offline tab → Tap file) | **2** | **Yes** | R7 (empty state adds `Browse Library` CTA) |
| 4. Filter by college/dept/course | **5–6** (Library → Filters → 3 pickers → Apply) | **4** | **Partial** | R5 (sticky chips cut repeat taps; first multi-level filter still needs picker selections) |
| 5. Sign in / Register | **3** (Account tab → Switch → Submit) | **3** | **Yes** | R8 |

### Pending / Rejected
| Task | Current Taps | Target Taps | Achieved? | Step / Note |
| :--- | :--- | :--- | :--- | :--- |
| 1. See verification status & reason | **0** (Home banner) | **0** | **Yes** | Done (Step 5) |
| 2. Resubmit rejected profile | **2** (Banner CTA → Submit) | **2** | **Yes** | R8 (full-screen form replaces cramped dialog) |
| 3. Browse Platform Library | **1** (Banner CTA or Library tab) | **1** | **Yes** | Done / R5 |
| 4. Check Inbox notice | **2** (Home bell → Tap item) | **2** | **Yes** | R6 |
| 5. Sign out | **3+** (Profile → Scroll → Sign out → Confirm) | **3** | **Yes** | R6 (clean `116dp` bottom clearance) |

### Student
| Task | Current Taps | Target Taps | Achieved? | Step / Note |
| :--- | :--- | :--- | :--- | :--- |
| 1. Open a current-semester course | **1** (Home → Course card) | **1** | **Yes** | Done (Step 5) |
| 2. Resume last-read note | **1** (Home → Continue reading) | **1** | **Yes** | Done (Step 5) |
| 3. Upload a note | **5+** (FAB → Pick → Course/Session/Cat → Submit) | **3** | **Partial** | R8 (single scrolling form remembers last course & audience; picking a new file + new course still adds taps) |
| 4. Save note offline / reopen offline | **2** save / **3** reopen (Summary → Open → File) | **2** save / **2** reopen | **Partial** | R7 (save = 2; reopen via Home summary `Saved offline` → `Open` → File stays 3 unless opened directly from `My Space`) |
| 5. Check notifications / Inbox | **2** (Home bell → Tap item) | **2** | **Yes** | R6 |

### CR / Co-CR
| Task | Current Taps | Target Taps | Achieved? | Step / Note |
| :--- | :--- | :--- | :--- | :--- |
| 1. Approve/reject pending upload | **4–5** (Hamburger → Queue → Claim/Open → Action) | **3** | **Yes** | R4 + R9 (Home urgent row or `Console` tab → Upload Queue → Action) |
| 2. Verify pending student | **3** (Hamburger → Student Verif → Action) | **3** | **Yes** | R4 + R9 (`Console` tab removes hidden drawer) |
| 3. Resolve/escalate batch report | **4** (Hamburger → Reports → Action → Note) | **3–4** | **Partial** | R9 (reason sheet required for audit trail) |
| 4. Manage course categories | **5** (Hamburger → Categories → 2 pickers → Edit) | **3** | **Yes** | R5/R7/R9 (shared `CourseCategoriesSheet` right from Course Detail) |
| 5. Bulk promote notes | **3+** (Hamburger → Bulk Promote → Select → Confirm) | **3+** | **Yes** | R9 (selection count scales with user choice) |

### Teacher
| Task | Current Taps | Target Taps | Achieved? | Step / Note |
| :--- | :--- | :--- | :--- | :--- |
| 1. Open a linked course | **1** (Home → Course card) | **1** | **Yes** | R4 (migrated onto redesigned unified Home) |
| 2. Upload slides & grant sessions | **5+** (Upload → Detail → Grants → Pick → Save) | **4** | **Partial** | R8 (remembers last course/audience; session grants still live on Detail) |
| 3. Bulk share uploads to session | **5** (My Space → Select → Share → Session → Save) | **4** | **Yes** | R7 (server-searched picker eliminates scrolling) |
| 4. Organize files in folders | **3** (My Space → Folders → Open/Create) | **3** | **Yes** | R7 |
| 5. Request Platform promotion | **3** (Detail → Request Promotion → Submit) | **3** | **Yes** | R2/R7 |

### Sub-Admin
| Task | Current Taps | Target Taps | Achieved? | Step / Note |
| :--- | :--- | :--- | :--- | :--- |
| 1. Verify pending teacher | **4** (Hamburger → Teacher Verif → Sheet → Action) | **3** | **Yes** | R4 + R10 (direct via `Console` tab) |
| 2. Appoint/revoke CR or Co-CR | **7** (Hamburger → Roles → Appoint → 3 pickers → Save) | **5** | **Partial** | R10 (dept/session/student scoping requires explicit selection) |
| 3. Resolve college report | **5** (Hamburger → Reports → Action → Dialog → Confirm) | **4** | **Partial** | R10 (mandatory decision note preserved for audit) |
| 4. Approve/deny deletion request | **3** (Hamburger → Deletions → Action) | **3** | **Yes** | R4 + R10 |
| 5. Decide CR escalation | **3** (Hamburger → Escalations → Decide) | **3** | **Yes** | R4 + R10 |

### Platform Admin
| Task | Current Taps | Target Taps | Achieved? | Step / Note |
| :--- | :--- | :--- | :--- | :--- |
| 1. Check system health | **1–2** (Home or Hamburger → Health) | **1** | **Yes** | R4 (merged into top card of `Console` Hub) |
| 2. Create/edit academic entity | **4+** (Hamburger → Entity → FAB → Form → Save) | **4** | **Yes** | R11 |
| 3. Appoint/revoke Sub-Admin | **5** (Hamburger → Sub Admins → Appoint → Pick → Save) | **5** | **Yes** | R11 |
| 4. Override / force-delete resource | **4** (Hamburger → Overrides → Search → Sheet) | **4** | **Yes** | R11 |
| 5. Audit recent actions | **3** (Hamburger → Audit Logs → Search/Filter) | **3** | **Yes** | R11 |
