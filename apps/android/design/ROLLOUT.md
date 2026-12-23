# NoteKoi Android Redesign — Part 4: Rollout Plan

> Incremental, shippable steps on `redesign/android-ui`. Each step must compile, pass tests, and be visually verified before moving to the next. **No auth, token refresh, `ProtectedFileVault`, `FLAG_SECURE`, or `UploadWorker` logic changes allowed.**

---

## 1. Rollout Order

> **Merge Gate (required before R5):** Confirm your hosting dashboard has no auto-deploy/migration trigger, merge **`fix/scalability`** into local `main` (`--no-ff`), then merge `main` into `redesign/android-ui` and re-run API + Android tests.

| Step | Scope | Files Touched | Key Risks | Verification / Tests | Rollback |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **R1** | **Design hygiene & dead-code cleanup** (`core/ui` floor to `12sp`, remove `AdminScreen.kt` stub & unused `ProfileSettingsSheet` content, move `SignOutConfirmDialog`/`SessionRevokedDialog` into `AuthDialogs.kt`) | `core/ui/.../{Components,FileListRow,ScalePickers}.kt`, `feature/admin/.../AdminScreen.kt`, `feature/auth/.../ProfileSettingsSheet.kt` | Minor badge width bump at `12sp` (`2x` font) | `rg` confirms 0 `<12sp` literals; unit tests | `git revert <R1>` |
| **R2** | **Theme `ResourceDetail` & `InAppDocumentViewer` tokens** (add `NoteKoiViewerTheme` dark tokens, remove all 30 hardcoded `Color(0x...)`) | `core/ui/.../Theme.kt`, `feature/resource/.../ResourceDetailScreen.kt` | Accidentally altering `FLAG_SECURE` or watermark visibility | Screenshot standard + protected PDF; confirm `FLAG_SECURE` diff is empty; unit tests | `git revert <R2>` |
| **R3** | **Shared patterns: unified top bar, no nested `Scaffold`s, single `NoteKoiRedesignedFileRow` prep** | `app/.../MainActivity.kt`, `core/ui/.../RedesignStateViews.kt`, `feature/inbox/.../{Inbox,Profile}Screen.kt`, `feature/library/.../LibraryScreen.kt`, `feature/myspace/.../MySpaceScreens.kt` | Snackbar clipped behind floating bar or inset double-padding | `TabBackStackTest`, Compose UI Back test, Inbox & Course Detail screenshots | `git revert <R3>` |
| **R4** | **Visible `Console` tab, `ConsoleHubScreen` & unified Home** (5th tab with `"My Space"` kept; labels shown **only on selected tab at `fontScale > 1.5x`**; Home shows **at most one urgent-count row** linking to `Console`, all queues & counts live only in `Console`; merge `AdminHealthScreen` into top of Console Hub; deduplicate `AuthorityBadgeViewModel` counts; remove drawer) | `app/.../{MainActivity,AuthorityNavigation}.kt`, `core/ui/.../FileRowAndBottomBar.kt`, `feature/home/.../HomeScreen.kt` | 5-tab crowding at `360dp` or `2x` font; dual-role badge count regressions | `AuthorityNavigationTest`, `AuthorityBackNavigationTest`, `HomeSectionsTest`, Compose UI test for `Console` tab & Back, `360dp` + `2x` font screenshots | `git revert <R4>` |
| **GATE** | **Merge `fix/scalability` → `main` → `redesign/android-ui`** *(after hosting-dashboard sign-off)* | Backend + pagination contracts already built on `fix/scalability` | Auto-push triggering host deploy/migration | Re-run API test suite on throwaway Postgres/Redis + Android tests | `git revert -m 1` |
| **R5** | **Library, Course Detail & server-searched pickers** *(uses `fix/scalability` pagination + college-scoped `fileCount`)* | `feature/library/.../{LibraryScreen,LibraryViewModel}.kt` | Filter reset edge cases; pagination boundaries | `LibraryPaginationTest`, `LibrarySessionResetTest`, Guest & Student manual browse | `git revert <R5>` |
| **R6** | **Profile & Inbox redesign** (tokens, `12sp+` timestamps/expiry, `NoteKoiCompactRetryRow`, `116dp` bottom clearance) | `feature/inbox/.../{ProfileScreen,InboxScreen}.kt` | Long role names / rejection reason wrapping | Light, dark, long-text, `2x` font screenshot tests + manual Inbox deep-link check | `git revert <R6>` |
| **R7** | **My Space, Saved offline & Teacher tools** (migrate rows/dialogs to sheets, server-searched Bulk Share session picker, shared `CourseCategoriesSheet`) | `feature/myspace/.../{MySpaceScreens,MySpaceViewModel}.kt`, `feature/library/.../LibraryScreen.kt` | Multi-select state loss on rotate; offline read regression | `OfflineSaveStatisticsTest`, manual Teacher folder/share + offline read check | `git revert <R7>` |
| **R8** | **Auth steps, full-screen Resubmit & single scrolling Upload form** (one scrolling form with sticky `Submit`, remembers last course & audience locally; `UploadWorker` & `FileValidator` untouched) | `feature/auth/.../AuthScreens.kt`, `feature/upload/.../UploadScreens.kt` | Keyboard (`imePadding`) covering sticky `Submit`; accidental ViewModel edit | `FileValidatorTest`, Compose screenshot tests, manual login/OTP/resubmit/upload check | `git revert <R8>` |
| **R9** | **CR / Co-CR Console screens (8)** (Template 5/6, replace `CategoryNameDialog` with sheet, `NoteKoiRedesignedFileRow`) | `feature/review/.../{CrGovernanceScreens,GovernanceCommon}.kt` | Queue claim/approve/reject state races | `GovernanceLogicTest`, manual CR test | `git revert <R9>` |
| **R10** | **Sub-Admin Console screens (7)** (Template 5/6, replace `ReportDecisionNoteDialog` with sheet, deletions remain Sub-Admin only, server-searched pickers) | `feature/review/.../SubAdminGovernanceScreens.kt` | Appoint CR picker missing students/sessions past cap | `SubAdminReportDecisionTest`, `SubAdminRoleAndFilterHelpersTest`, manual Sub-Admin test | `git revert <R10>` |
| **R11** | **Platform Admin Console screens (9)** (Template 6, unify CRUD sheets, server pagination) | `feature/admin/.../{AdminStructureScreens,AdminGovernanceScreens,AdminCommon}.kt` | Deleting referenced entities (server guard enforced) | `AdminLogicTest`, manual CRUD & force-delete dialog test | `git revert <R11>` |
| **R12** | **Adaptive tablet split-pane + QA pass** (list-detail on `Expanded ≥ 840dp`, TalkBack audit, `2x` font sweep, API 26 + Android 12+ real-blur perf check) | `app/.../MainActivity.kt`, affected feature roots | Tablet rotation state reset | API 26 emulator, tablet emulator, Android 12+ blur frame-rate measurement | `git revert <R12>` |

---

## 2. Test Strategy

### Automated Screenshot Tests (per screen template)
Cover each of the 10 templates in `GUIDELINE.md` across **4 configurations**:
1. **Light theme** (`390×844`, `fontScale = 1.0f`)
2. **Dark theme** (`390×844`, `fontScale = 1.0f`)
3. **2× font scale** (`390×844`, `fontScale = 2.0f`) — verifying `"My Space"` hides unselected tab labels above `1.5x`, no clipped text, and no overlapping buttons.
4. **Narrow phone** (`360×640`, `fontScale = 1.0f`) — verifying 5-tab `NoteKoiBottomBar` fit, `SegmentedSummaryCard` half-width pill alignment, and sticky CTA visibility.

*(Recommended tool: Compose Preview screenshot testing or Paparazzi/Roborazzi added as a test-only dependency once approved — ask before adding any dependency.)*

### Automated Compose UI & Unit Tests
- **Back behavior (`TabBackStackTest` + new Compose UI test):**
  - Open course from Home → Back returns straight to **Home** (not Library root).
  - Open Inbox from Home/Library → Back returns to exact caller tab.
  - Open a Console destination (e.g., CR Upload Queue) → Back returns to **Console Hub** → second Back returns to **Home**.
  - Account switch / sign out clears nested Console and course overlays.
- **`Console` tab UI test:**
  - Student-only sees 4 tabs (`Home`, `Library`, `My Space`, `Profile`) — **no** `Console` tab.
  - CR / Sub-Admin / Platform Admin sees 5 tabs including `Console`.
  - Home shows **at most one urgent-count row**; tapping it switches directly to `Console`.
  - At `fontScale = 2.0f`, only the selected bottom-bar tab shows its text label while all 5 tabs expose TalkBack `contentDescription`.
- **Unit tests:** keep existing **22 suites / 77 tests** green and add tests for Upload last-course/audience persistence and dual-role Home section resolver (single urgent row, zero duplicate queue cards).

### Manual Checks (Required From You)
1. **Password / Auth flows:** Login, Register, OTP verify, Forgot/Reset password (typing credentials yourself).
2. **MIUI / device-restricted settings:** toggling `font_scale = 2.0`, `animator_duration_scale = 0` (reduced motion), airplane mode offline → reconnect, and physical scrolling/press feel.
3. **Protected PDF viewer (`FLAG_SECURE`):** verify screenshots are blocked on a real device and saved encrypted files open offline after restart.
4. **Android 12+ (API 31+) device check:** visually confirm real Haze `RenderEffect` blur on `SegmentedSummaryCard` and `NoteKoiBottomBar` and check scrolling frame rate.
5. **TalkBack walkthrough & physical tablet/foldable check:** focus order, 48dp targets, `"My Space"` tab announcement at `2x` font, and `NavigationRail` split-pane usability.

---

## 3. Risks and Decisions

### Locked Decisions
- **Visible `Console` tab replaces hamburger drawer** for CR/Co-CR, Sub-Admin, and Platform Admin.
- **Home shows at most one urgent-count row** linking to `Console`; all queues and counts live **only** in `Console`.
- **Keep `"My Space"` full label**; show bottom-bar labels **only on the selected tab** when `fontScale > 1.5f`.
- **Single scrolling Upload form** with sticky `Submit` button, remembering last selected course and audience locally; `UploadWorker` & `FileValidator` untouched.
- **Keep CR deletions Sub-Admin only** in the UI (API/doc mismatch tracked separately).
- **Guests start on Library** (no Guest Home).
- **Zero invented endpoints** for R1–R12; `fix/scalability` covers needed pagination and scoped `fileCount`.
- **No auth, token refresh, `ProtectedFileVault`, `FLAG_SECURE`, or `minSdk 26` changes.**

### Risks & Mitigations
| Risk | Impact | Mitigation |
| :--- | :--- | :--- |
| External auto-push triggers hosting deploy/migration on `main` | High | Hard **merge gate** before R5 — wait for your hosting-dashboard verification before merging `fix/scalability` into `main`. |
| 5-tab `NoteKoiBottomBar` crowding on `360dp` phones or `2x` font | Medium | Keep `"My Space"` label; hide unselected labels above `1.5x` font scale; verify with `360dp` + `2x` screenshot tests in R4. |
| Real blur lag on Android 12+ (API 31+) | Medium | Haze `1.1.1` only blurs summary card & bottom bar (never lists/forms). Measure `gfxinfo` on an API 31+ device in R12 and reduce radius/fallback if frames drop. |
| Android 11 and below lacks real pixel blur under Haze `1.1.1` | Low | Documented translucent `fallbackTint` active on API 26–30; RenderScript blur upgrade (newer Haze + Kotlin `2.1+` / Compose) deferred as a separate task. |
| Unbounded pickers / capped badge counts if R5 starts before `fix/scalability` | Medium | `GATE` explicitly merges `fix/scalability` **before R5**. |
| Accidental regression to `FLAG_SECURE` or `ProtectedFileVault` during R2 | High | Separate R2 commit scoped strictly to color tokens; require empty `FLAG_SECURE`/vault diff + manual screenshot-block check. |
| Dual-role state leaks on account switch or sign-out | Medium | Re-run `SessionNavigationIsolationTest` and `AuthorityBackNavigationTest` in R4; clear active tab/Console overlays on `user.id` change. |
| Reminder/draft preference staleness on Upload remembered course | Low | Validate remembered course/audience ID against loaded catalog; gracefully clear if course was deleted or role changed. |

---

## 4. Essential Backend / API Dependencies (For Approval)

1. **Already implemented on `fix/scalability` (awaiting hosting sign-off before merge gate):**
   - Optional `?page=&pageSize=` + `meta.total` on `/colleges`, `/departments`, `/courses`, `/sessions`, `/users/*`, and `/resources/browse/files` (`2665ccc`).
   - College-scoped `fileCount` in `/semesters/{id}` and `/catalog` (`f4aa7c9`).
2. **Optional future endpoint (NOT required for R1–R12, NOT approved yet):**
   - `GET /api/v1/dashboard/counts` — collapses the 4–7 badge count calls into 1 SQL query. Until approved, R4 uses deduplicated `pageSize = 1` calls via `AuthorityBadgeViewModel`.
3. **Deferred separate task (note for `apps/api/SCALABILITY-ISSUES.md` after `fix/scalability` merges):**
   - Real blur on **Android 11 and below (API 26–30)** requires a newer Haze release (RenderScript fallback) and a Kotlin/Compose upgrade.
