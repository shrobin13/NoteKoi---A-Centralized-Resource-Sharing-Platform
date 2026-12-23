# NoteKoi Android Redesign — Part 2: Design Guideline

> Follows Material 3 and Android adaptive/accessibility best practices, built strictly on the Royal Plum & Gold token system (`core/ui/theme/Theme.kt`, `Type.kt`). All new screens must adhere to this guideline.

---

## 1. Information Architecture

### Root Tabs (Phone: floating glass `NoteKoiBottomBar` | Tablet: `NavigationRail`)

| Role | Tabs (max 4–5) | Why |
| :--- | :--- | :--- |
| **Guest** | `Library`, `Saved offline`, `Account` | No Home (decision locked); fast path to public notes and sign-in. |
| **Student / Pending / Rejected** | `Home`, `Library`, `My Space`, `Profile` | Core study loop; Pending/Rejected still get safe public browse + profile resubmit. |
| **Teacher** | `Home`, `Library`, `My Space`, `Profile` | Same mental model; Teacher tools (`My Courses`, `Folders`, `Bulk Share`, `Grants`) live naturally inside Library/My Space/Detail. |
| **CR / Co-CR / Sub-Admin / Platform Admin** | `Home`, `Library`, `My Space`, `Console`, `Profile` | **5th visible `Console` tab** (see decision below). Keep the label **`"My Space"`** (never shortened); at **font scale `> 1.5x`**, show text labels **only on the selected tab** while keeping TalkBack `contentDescription` on every tab. |

### Decision: Visible `Console` Tab vs. Hidden Hamburger Drawer
- **Approved direction: Replace the hidden hamburger drawer with a visible `Console` tab (5th tab, `Icons.Outlined.AdminPanelSettings`) for CR/Co-CR, Sub-Admin, and Platform Admin.**
- **Strict separation:** **Home shows at most one compact urgent-count row linking directly to `Console`** (e.g., `"4 items need review"` → opens `Console`). All queues, moderation cards, and detailed counts live **only** inside `Console`.
- **Why:**
  1. Material 3 recommends 3–5 top-level bottom-bar destinations; keeping `"My Space"` intact and showing labels only on the selected tab when `fontScale > 1.5f` keeps 5 tabs legible even on `360dp` phones at `2x` font.
  2. Governance queues are daily primary workflows — burying them behind a hamburger hides pending counts and adds an extra tap.
  3. On `Console`, a unified **Console Hub** displays one compact card per role tier (CR / Sub-Admin / Platform Admin) with live count rows.
  4. On tablets (`Expanded`), the `NavigationRail` stays on the left and opens the Console Hub in a **list-detail** split pane.
  5. **Remove the drawer** once `Console` ships so authority tools live in exactly one place.

### Where Core Utilities Live
- **Upload:** single persistent extended `+ Upload` FAB on `Home`, `Library`, and `My Space` for active, online users (positioned above the floating bar on phone; bottom-end on tablet). Hidden on `Console`, `Profile`, `Viewer`, `Inbox`, and when offline/pending/rejected.
- **Inbox (Notifications):** circular bell icon with live gold unread badge inside `BookHeader` (Home) and top bar (Library/My Space/Console). Opens full-screen `InboxScreen`.
- **Search:**
  - Home: read-only pill `NoteKoiSearchBar` → jumps to `Library` with search focused.
  - Library / Console lists: live debounced (350ms) server-query `NoteKoiSearchBar`.
- **Profile & Settings:** dedicated `Profile` tab (name edit, institutional context, active roles, offline storage meter, preview cache clear, sign out).

---

## 2. Standard Screen Templates (10)

| # | Template | Layout Rules | Core Components |
| :--- | :--- | :--- | :--- |
| 1 | **Dashboard (`Home`, `Console Hub`)** | Edge-to-edge `BookHeader` (plum for Student/Teacher/CR; deeper `adminHeader` plum for Sub-Admin/Platform Admin) → overlapping `GlassSurface` `SegmentedSummaryCard` → independent `LazyColumn` sections with stable keys. Home shows **at most one urgent-count row** linking to `Console`; queues and counts live only in `Console`. Zero shortcut grid on Student Home. | `BookHeader`, `GlassSurface`, `SegmentedSummaryCard`, `ContinueCard`, `NoteKoiCourseCard`, `NoteKoiCompactRetryRow` |
| 2 | **List with Filters (`Library`, directories, logs)** | Unified top bar → sticky search bar + active filter chip row (horizontal scroll, showing count & clear-all) → paginated `LazyColumn` with stable keys + `NoteKoiPaginationFooter`. | `NoteKoiSearchBar`, `FilterChip`, `NoteKoiRedesignedFileRow`, `NoteKoiPaginationFooter`, `FilterBottomSheet` |
| 3 | **Detail (`ResourceDetail`, `CourseDetail`)** | Compact `NoteKoiSubScreenTopBar` → summary hero card (badges + metadata) → single primary CTA (`Open viewer` / `Save offline`) + secondary icon row → scrollable sections (versions, stats, grants, actions). | `NoteKoiSubScreenTopBar`, `NoteKoiRedesignedFileRow`, `NoteKoiInlineStateCard`, `FlowRow` badges |
| 4 | **Form (full-screen vs. sheet)** | **≤ 4 fields:** `ModalBottomSheet` (scroll-safe, `imePadding()`). **> 4 fields or multi-step/file picker (Upload, Auth, Resubmit):** full-screen `Scaffold` with back/close button and sticky bottom primary CTA. | `OutlinedTextField`, `NoteKoiServerSearchPickerContent`, sticky `Button` |
| 5 | **Moderation Queue (approve / reject)** | Status filter tabs (`Pending`, `Approved`, `Rejected`) → cards with provenance metadata, Claim/Open preview button, `Approve` primary, `Reject` outlined/danger opening a required-reason sheet. | `SegmentedButton` / chips, moderation card, decision sheet |
| 6 | **Admin CRUD (`Colleges`, `Depts`, `Sessions`, `Courses`, `Semesters`, `Catalog`)** | Search + status filter bar → paginated rows with `Edit` / overflow menu → `+ Add` FAB opening form sheet → destructive delete disabled or server-guarded with explicit inline explanation if still referenced. | `NoteKoiSearchBar`, `NoteKoiPaginationFooter`, CRUD form sheet, confirm dialog |
| 7 | **Settings & Profile** | Scrollable `LazyColumn` of grouped `Surface` cards (Identity, Institutional Context, Roles, Account Settings, Local Storage, Sign Out). No glass blur. | `NoteKoiSubScreenTopBar` / tab top bar, `Surface`, `LinearProgressIndicator` |
| 8 | **Auth Steps** | Branded centered column (max width `480dp` on tablet), logo mark, clear step title, concise helper text, inline `RateLimitBanner`, sticky primary CTA, single link to switch flow. | `OutlinedTextField`, `RateLimitBanner`, `Button`, `TextButton` |
| 9 | **Document Viewer (`FLAG_SECURE`)** | Dark token surface (`colorScheme.surfaceContainerLowest` in dark viewer theme / dedicated `NoteKoiViewerTheme` tokens — **no hardcoded `Color(0x...)`**), compact top bar with title + page count + zoom reset, subtle diagonal identity watermark for protected files, pinch/double-tap zoom. **Preserve `FLAG_SECURE` & vault behavior exactly.** | `NoteKoiViewerTheme`, `TopAppBar`, `CircularProgressIndicator` |
| 10 | **Upload Flow** | **One scrolling full-screen form** with `NoteKoiSubScreenTopBar`, `imePadding()`, inline `FileValidator` validation, server-searched Course & Session pickers, **remembers last selected course and audience locally**, and a **sticky bottom `Submit` button**. Background progress shows via `ActiveUploadCard` on Home. Keeps `UploadWorker` & validation logic unchanged. | `NoteKoiSubScreenTopBar`, `NoteKoiServerSearchPickerContent`, sticky `Button` |

---

## 3. Surface Rules: Dialog vs. Sheet vs. Full Screen vs. Snackbar vs. Inline

| Need | Use | Never Use |
| :--- | :--- | :--- |
| Destructive confirmation (Sign out, Delete, Force-delete, Revoke) | `AlertDialog` (short text, Cancel + Danger verb) | Bottom sheet or snackbar |
| Quick action menu / ≤ 4-field form / Reject reason / Filters / Picker | `ModalBottomSheet` (`skipPartiallyExpanded = true`, `imePadding()`) | `AlertDialog` |
| Complex flow (> 4 fields, file selection, multi-step, reading/editing) | Full-screen `Scaffold` with `NoteKoiSubScreenTopBar` | `ModalBottomSheet` or `AlertDialog` |
| Transient confirmation / undo-less result ("Uploaded", "Saved offline", "Marked all read") | `Snackbar` (above floating bottom bar via `bottom = 84.dp`) | `AlertDialog` |
| Field validation error, section fetch error, rate-limit countdown | Inline message (`supportingText` or `NoteKoiCompactRetryRow`) | `Snackbar` or blocking dialog |

### Single Top-Bar Pattern & Back Behavior
- **Root tabs (except Student/Redesigned Home):** `NoteKoiTopAppBar` (title + role scope subtitle + search/inbox bell). Remove nested double `Scaffold`s inside `AdminDestinationHost`, `ReviewDestinationHost`, `LibraryScreen`, and `MySpaceScreen`.
- **Sub-screens & overlays:** `NoteKoiSubScreenTopBar` with explicit `ArrowBack` returning to the exact caller (e.g., opening a course from Home → Back returns straight to Home; opening a resource from Inbox → Back returns to Inbox).
- **Root Back:** pops tab history back to start tab (`Home` for signed-in, `Library` for Guest), then exits app.

---

## 4. States & Standard Copy

| State | Visual Pattern | Copy Rule (Example) |
| :--- | :--- | :--- |
| **Loading** | Shimmer/placeholder skeleton rows (cards: `NoteKoiLoadingCard`) — never a blocking full-screen spinner after first load | `"Loading courses…"` / `"Searching…"` |
| **Empty** | Centered subtle icon + 1-line title + 1-line hint + **1 clear next action** | `"No matching notes"` / `"Try a shorter keyword or clear filters."` → `[Clear filters]` |
| **Error (full section)** | `NoteKoiInlineStateCard` (only when section is primary screen content) | `"Couldn't load courses"` / `"Please try again."` → `[Retry]` |
| **Error (secondary section / when offline banner already shown)** | `NoteKoiCompactRetryRow` — **never stack multiple full error/offline cards** | `"Couldn't load courses"` → `[Retry]` |
| **Offline** | Single request-driven `NetworkOfflineBanner` at top of Home (clears on next successful call; no stale connectivity banner) | `"You are offline"` / `"Saved files remain readable offline."` → `[Open Saved offline]` |
| **No permission** | Neutral card explaining scope | `"Restricted to college Sub-Admin"` / `"Contact your Sub-Admin for access."` |
| **Pending verification** | Amber warning banner at top of Home + Profile badge; Library stays browsable | `"Verification pending"` / `"Your CR is reviewing your account. Browse Platform notes meanwhile."` |
| **Rejected** | Error banner with exact server reason + single CTA | `"Profile needs updates"` / `"<rejectedReason>"` → `[Edit & resubmit]` |

---

## 5. Lists, Pagination, Search & Pickers

- **Server pagination:** every list uses `page`/`pageSize` (or cursor), stable `id` tie-breaker (matching `fix/scalability`), and `NoteKoiPaginationFooter` displaying `"Showing X of Y"` when `meta.total` is known or `"Showing X+"` when unknown.
- **No unbounded client fetches:** pickers for **Colleges, Departments, Sessions, Courses, Students, and Teachers** MUST use `NoteKoiServerSearchPickerContent` with 350ms debounced server search and Load More (never pull 4,500 courses into RAM).
- **Sticky filters:** pinned row below search bar with horizontally scrolling `FilterChip`s; active filters show tinted `primaryContainer` + concise label (e.g., `CSE`, `2023-24`, `PDF`) and a trailing `Clear all` chip when ≥ 2 filters are active.
- **Long text:** titles `maxLines = 2` + `Ellipsis`; badges wrap inside `FlowRow` (never overflow horizontally or shrink below `12sp`).

---

## 6. Visual Rules

- **Type scale (`core/ui/theme/Type.kt`):** Headings `Outfit`; Body/UI `DM Sans`; Codes/IDs/Badges `IBM Plex Mono`. **Hard floor: `12sp`** (zero `10sp`, `11sp`, or `11.5sp` anywhere).
- **Spacing grid:** `4dp` base unit via `NoteKoiTokens.spacing` (`xxs=2`, `xs=4`, `sm=8`, `md=12`, `lg=16`, `xl=20`, `xxl=24`, `section=24`). Screen horizontal margin `16dp`.
- **Corner radii:** strictly `NoteKoiTokens.radii` (`sm=8`, `md=12`, `lg=16`, `xl=20`, `pill=999`, bottom bar `32dp`). Retires ad-hoc `6/10/14/18/22dp` literals.
- **Elevation & Glass:**
  - **Use `GlassSurface` + Haze ONLY on:** (1) overlapping `SegmentedSummaryCard` over `BookHeader`, and (2) floating `NoteKoiBottomBar`. *(Note: Haze `1.1.1` runs native `RenderEffect` blur on API 31+ and translucent `fallbackTint` on API 26–30; RenderScript blur on API ≤ 30 is a separate Kotlin/Compose upgrade task.)*
  - **NEVER use glass/blur on:** dense text cards, lists, forms, dialogs, sheets, or the document viewer.
- **Color roles:** use `MaterialTheme.colorScheme` + `NoteKoiTokens.colors` only. **Zero `Color(0x...)` in feature modules.**
  - Active/Primary: Royal Plum (`#3B1250` light) / lifted plum dark.
  - Admin header tone: Deep Plum (`#24102F`).
  - Pending / Warning: `warningContainer` / `onWarningContainer`.
  - Success / Approved / Saved offline: `successContainer` / `onSuccessContainer`.
  - Danger / Reject / Delete / Revoke: `error` / `errorContainer`.
  - Protected Vault: `tertiaryContainer` / `onTertiaryContainer` + lock icon.
- **Icons:** Material `Icons.Outlined.*` (prefer `AutoMirrored` variants where available).
- **One primary action per screen:** filled `Button` reserved for the single most important action; secondary actions use `OutlinedButton`, `FilledTonalButton`, or `TextButton`.

---

## 7. Motion

- **Hero book:** vertical float `+3dp → -6dp`, `6000ms` each way, `FastOutSlowInEasing`, reversing. Turning pages rotate around spine `-5° → 8°` at `3500ms` and `4500ms` out of step.
- **Press feedback:** `Modifier.pressScale(0.92f)` with `Spring.DampingRatioMediumBouncy`, `Spring.StiffnessMedium` on interactive cards, buttons, FAB, and tabs.
- **Segmented toggle pill:** `450ms` `CubicBezierEasing(0.34f, 1.35f, 0.64f, 1f)` clipped inside the track, pill width strictly `(trackWidth - 2 * padding) / tabCount`.
- **Transitions:** list → detail fade-through (`250ms`); modal sheets standard M3 slide. Avoid expensive cross-screen shared-element image transitions for PDFs.
- **Reduced motion:** live `rememberIsReducedMotionEnabled()` (`ANIMATOR_DURATION_SCALE == 0f`) disables floating/rotating animations, press scaling, and snaps the segmented pill immediately.

---

## 8. Accessibility

- **Touch targets:** minimum `48dp × 48dp` on every icon button, chip, tab, overflow menu, and CTA.
- **Contrast:** ≥ `4.5:1` for body/secondary text (including over `GlassSurface` light & dark fallbacks) and ≥ `3:1` for large text/icons.
- **TalkBack:** concise `contentDescription` on icon-only controls (`"Inbox, 3 unread"`, `"More actions for <title>"`); group badges with their parent card semantically where helpful.
- **Focus order:** top bar → primary banner → header/search → summary → main content → FAB → bottom bar.
- **Font scale up to `2x`:** no fixed heights on text containers; `ShortcutGrid` drops from 4 to 2 columns at `≥ 1.5x`; segmented tab labels wrap up to 2 lines; **`NoteKoiBottomBar` keeps `"My Space"` intact and shows labels only on the selected tab when `fontScale > 1.5f`**.
- **Color-independent status:** every status badge pairs color with an icon and/or explicit text (`Pending`, `Approved`, `Rejected`, `Protected`, `Saved offline`).

---

## 9. Adaptive Layouts

| Window Class | Navigation | Content Layout |
| :--- | :--- | :--- |
| **Compact (`< 600dp`, phone)** | Floating glass `NoteKoiBottomBar` | Single column, `16dp` margins, edge-to-edge scrolling behind bottom bar (`172dp` bottom padding where Upload FAB is shown, `116dp` otherwise). |
| **Medium (`600–839dp`, foldable / small tablet)** | Left `NavigationRail` | Centered max-width `680dp` column (forms/auth `480dp`) or 2-column course grid. |
| **Expanded (`≥ 840dp`, tablet)** | Left `NavigationRail` | **List-detail split pane** for Library (course list ↔ files), Inbox (list ↔ detail), My Space (folders ↔ items), and Console (destinations ↔ active queue/CRUD). |

---

## 10. Writing Guidelines

- **Tone:** calm, concise, student-friendly, zero backend jargon (avoid `"HTTP 500"`, `"Prisma"`, `"JWT"` in UI copy).
- **Button verbs:** short active verbs (`Open`, `Retry`, `Save`, `Upload`, `Approve`, `Reject`, `Revoke`, `Escalate`, `Clear filters`, `Edit & resubmit`). Avoid `"OK"`, `"Submit"`, `"Click here"`.
- **Error messages:** state what failed + next step (`"Couldn't load courses. Retry in a moment."`), never blame the user.
- **Numbers & plurals:** always pluralize properly (`"1 course"`, `"2 courses"`, `"1 file"`, `"3 files"`).
