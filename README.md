# NoteKoi

**A centralized academic resource-sharing platform for colleges, departments, and student batches.**

NoteKoi gives students and teachers a governed place to discover, upload, moderate, publish, organize, and download academic files. It combines a Next.js web console, a native Android app, and an Express/Prisma REST API with PostgreSQL and Redis.

---

## Contents

- [Why NoteKoi exists](#why-notekoi-exists)
- [Pain points addressed](#pain-points-addressed)
- [Platform overview](#platform-overview)
- [Policies and governance rules](#policies-and-governance-rules)
- [Architecture](#architecture)
- [Project structure](#project-structure)
- [Technology stack](#technology-stack)
- [Prerequisites](#prerequisites)
- [Local setup](#local-setup)
- [Running the project](#running-the-project)
- [Environment configuration](#environment-configuration)
- [Database workflows](#database-workflows)
- [Testing](#testing)
- [API contract](#api-contract)
- [Android app](#android-app)
- [Storage and protected resources](#storage-and-protected-resources)
- [Current implementation boundaries](#current-implementation-boundaries)
- [Troubleshooting](#troubleshooting)

---

## Why NoteKoi exists

Academic material is commonly scattered across messaging apps, personal drives, class groups, and individual folders. That makes resources difficult to discover, easy to misplace or forward, hard to keep current, and difficult to govern across large institutions.

NoteKoi organizes sharing around the institution rather than around individuals or chat threads:

```text
College
  └── Department
       └── Session / Batch
            └── Courses
                 └── Semester catalog entries
                      └── College-scoped categories
                           └── Resources
                                └── Versioned files
```

The system gives each stakeholder a defined place and authority level:

- **Guests** browse public platform resources.
- **Students** use the resources of their batch and, when opted in, other colleges.
- **CRs and Co-CRs** verify and moderate students and resources within their batch.
- **Teachers** publish material and manage their own course links and files.
- **Sub Admins** govern a college, including teacher verification and representative appointments.
- **Platform Admins** manage the global institution hierarchy and have exceptional audit-backed authority.

## Pain points addressed

| Pain point | How NoteKoi addresses it |
|---|---|
| Files are spread across chats and personal storage | Central PostgreSQL metadata, a proxied file layer, and a structured library |
| Users cannot tell whether a file is trustworthy or current | Resource state, moderation, version history, and an approved-current-version rule |
| Any group link may expose content too broadly | Explicit audience types and server-side visibility queries |
| Batch and department ownership is unclear | College, department, session, course, and role-scope relationships |
| Duplicate uploads overwrite useful material | Content hashing and immutable resource versions |
| Students do not know who can act on reports or requests | Escalation from CR to Sub Admin to Platform Admin |
| Teacher and student roles are used interchangeably | Separate profiles, role posts, verification states, and account types |
| Public resources need to coexist with private teaching material | `PRIVATE`, `COLLEGE`, `PERMITTED`, and `PLATFORM` audiences |
| Offline files should not bypass the platform | Standard downloads and Android-only protected-file storage policies |
| Moderation changes need accountability | Audit logging for administrative and governance actions |

## Platform overview

### Web application

The Next.js application provides dashboard, library, course, upload, personal-file, notification, moderation, governance, and administration workflows. Authentication is expected to use the same-origin `/api` proxy so that the web application's httpOnly cookie remains first-party.

### REST API

The Express 5 API is the authority for authentication, permissions, visibility, uploads, moderation, notifications, reports, and audit behavior. Module structure follows a controller/service/route/validation pattern.

### Android application

The Android app is a modular native Kotlin application built with Jetpack Compose and Material 3. It includes role-adaptive navigation, authentication flows, the resource library, uploads, personal space, notifications, review and administration surfaces, and offline file support.

### Data and cache

PostgreSQL stores institutional and resource metadata through Prisma 7. Redis is used for fixed-window rate limiting and JWT revocation/cache behavior. Redis is intentionally provided by Docker Compose; PostgreSQL remains a local developer service.

## Policies and governance rules

### Institutional scope

Institutional data follows these boundaries:

1. Colleges adopt Departments.
2. Departments contain Sessions (batches).
3. Students belong to one College, Department, and Session.
4. Teachers belong to a College and may be assigned to Departments.
5. CR and Co-CR posts belong to one Department and Session.
6. Sub Admin posts belong to one College.
7. Platform Admin is a platform-wide role.

Global Semesters are fixed entries. The Platform Admin manages the global Semester-Course catalog, while CR/Co-CR roles manage college-scoped categories beneath catalog entries.

### Account and profile verification

Every Student or Teacher has an account type and profile verification status:

- `PENDING_VERIFICATION`: profile submission exists but full write access is restricted.
- `ACTIVE`: email verification and profile approval are complete.
- `REJECTED`: the profile can be corrected and resubmitted.
- `SUSPENDED`: account access is suspended.

Email verification and profile verification are separate gates. A logged-in but unverified or inactive user must not be treated as an active participant.

### Role precedence and scope

A Platform Admin passes platform-wide role checks. Sub Admin, CR, Co-CR, Student, and Teacher authorities are then applied according to their active role scope:

- Active means not revoked and not expired.
- CR/Co-CR authority applies only to the assigned College, Department, and Session.
- Sub Admin authority applies only to the assigned College.
- Role checks and scope checks are enforced in the API middleware and are not assumed from client UI.

### Resource audience policy

Every resource has one audience:

| Audience | Intended access |
|---|---|
| `PRIVATE` | The uploader and explicitly authorized moderation/admin workflows |
| `COLLEGE` | Active students in the resource's college, optionally expanded by student cross-college opt-in |
| `PERMITTED` | Active students in explicitly granted Sessions |
| `PLATFORM` | Approved public or platform-wide discovery |

Normal browsing requires all of the following:

1. Resource state is `APPROVED`.
2. The resource has an approved current version.
3. The viewer satisfies the audience matrix.

The server's central visibility implementation is [apps/api/src/lib/visibility.ts](/home/light/Work/working-on/NoteKoi---A-Centralized-Resource-Sharing-Platform/apps/api/src/lib/visibility.ts). Resource list and detail reads should use this matrix rather than implementing independent client-side filtering.

### Resource moderation policy

Student uploads begin in `PENDING` moderation. The relevant CR or Co-CR for the exact College, Department, and Session:

1. Moves the resource to `IN_REVIEW` or decides directly.
2. Approves it, making it eligible under its audience.
3. Rejects it with a reason.

CR/Co-CR uploads are auto-approved. Teacher uploads normally begin `PRIVATE` and may later be published to `PERMITTED` or `PLATFORM`. Platform-authorized actions remain auditable.

Resources and their versions use separate states:

```text
PENDING -> IN_REVIEW -> APPROVED
                    -> REJECTED
APPROVED -> SUPERSEDED when a newer version becomes approved
```

For a student version upload, the previous approved version remains available until the new version is approved. This prevents a moderation delay from removing the only visible copy.

### Deletion and reporting policy

Users may report inappropriate or broken resources. CR, Sub Admin, and Platform Admin decisions are handled at the appropriate scope.

An owner or authorized moderator may request deletion. Direct-deletion authority and the deletion-review workflow are separate:

- Direct owners/moderators can act within their authority.
- A deletion request may require Sub Admin or Platform Admin review.
- Escalations preserve cross-scope reports and deletion requests for higher authority.

Decisions and resolution status must be visible and attributable.

### Protected resource policy

An owner may mark a PDF, PNG, or JPG resource as protected. Protected resources:

- Are intended for in-app Android reading rather than browser download or forwarding.
- Must be checked by the API at download time.
- Must not be exposed through raw storage URLs.
- Use app-private storage and encrypted offline handling on Android.
- Should be wiped on explicit sign-out or server-confirmed revocation/suspension.
- Should use secure viewer windows where screenshots and recents thumbnails must be blocked.

Protected resources are not a substitute for rights management or server-side authorization. The API remains responsible for checking audience and resource state before delivery.

### File policy

- Maximum configured file size: 50 MB.
- Unprotected resources support PDF, DOC, DOCX, PPT, PPTX, PNG, JPG, and JPEG.
- Protected resources support PDF, PNG, JPG, and JPEG only.
- Both MIME type and file extension must be valid.
- File bytes are deduplicated with a content hash.
- Downloads are streamed through the API rather than exposed as raw storage links.
- Google Drive is the production provider; local disk storage is available for development and tests.

### Security policy

- JWT secrets must be at least 32 characters.
- Access tokens and short-lived upload tokens are separate credentials.
- Upload tokens have a default 300-second lifetime and are scoped to upload operations.
- Redis-backed fixed-window limits protect authentication and sensitive endpoints.
- Rate limiting fails closed when Redis is unavailable.
- Production refuses local file storage and disables rate-limit bypass.
- Production requires SMTP and Google Drive configuration.
- `.env` files and service-account keys must remain untracked secrets.
- `/health` reports database and Redis dependencies.

---

## Architecture

```text
┌─────────────────────────┐       ┌─────────────────────────┐
│ Next.js Web (port 3000) │       │ Android (Kotlin/Compose)│
│ Same-origin API proxy   │       │ Bearer authentication   │
└───────────┬─────────────┘       └───────────┬─────────────┘
            │                                   │
            └──────────── REST /api/v1 ─────────┘
                              │
                    ┌─────────▼─────────┐
                    │ Express API (5000)│
                    │ auth / roles      │
                    │ scope / visibility│
                    │ uploads / storage │
                    └────┬──────────┬───┘
                         │          │
                  ┌──────▼──┐  ┌────▼────┐
                  │PostgreSQL│  │ Redis  │
                  │ Prisma   │  │ limits │
                  └──────────┘  └────────┘
                         │
                  ┌──────▼─────────┐
                  │ Local disk or  │
                  │ Google Drive   │
                  └────────────────┘
```

The API uses Zod request validation, Express middleware for authentication and authorization, Prisma for database access, and centralized error envelopes.

## Project structure

```text
.
├── README.md
├── package.json                 # npm workspace scripts
├── pnpm-lock.yaml
├── docker-compose.yml           # Redis infrastructure
├── mise.toml                    # Node 24 runtime configuration
├── apps/
│   ├── api/
│   │   ├── src/
│   │   │   ├── app.ts           # Express app and global middleware
│   │   │   ├── server.ts        # HTTP listener
│   │   │   ├── config/          # Validated environment configuration
│   │   │   ├── routes/          # Module mounting
│   │   │   ├── module/          # Feature controller/service/route/validation
│   │   │   ├── middleware/      # Auth, role, scope, upload, rate-limit, errors
│   │   │   ├── lib/             # Prisma, Redis, JWT, visibility, storage, audit
│   │   │   ├── types/           # Express request augmentations
│   │   │   └── utils/           # Errors and response helpers
│   │   ├── prisma/
│   │   │   ├── schema/          # Split Prisma schema modules
│   │   │   ├── migrations/
│   │   │   └── seed.ts
│   │   ├── generated/prisma/    # Generated Prisma client
│   │   ├── tests/               # Integration tests
│   │   └── storage/             # Local development files
│   ├── web/
│   │   ├── src/app/             # Next.js App Router pages
│   │   ├── src/features/        # Feature APIs, hooks, schemas, components
│   │   ├── src/components/      # App shell and shared UI
│   │   └── src/lib/             # API client, environment, utilities
│   └── android/
│       ├── app/                 # Application shell and MainActivity
│       ├── core/
│       │   ├── auth/            # Session and token handling
│       │   ├── database/        # Room/offline metadata
│       │   ├── model/           # API/domain models
│       │   ├── network/         # Retrofit/OkHttp API layer
│       │   └── ui/              # Material theme and common components
│       ├── feature/
│       │   ├── auth/
│       │   ├── home/
│       │   ├── library/
│       │   ├── resource/
│       │   ├── upload/
│       │   ├── myspace/
│       │   ├── inbox/
│       │   ├── review/
│       │   └── admin/
│       └── docs/                # Android specification and API/user-flow documents
├── docs/
│   ├── diffs.md
│   └── superpowers/
└── packages/                    # Reserved workspace location; currently empty
```

API feature modules include:

`auth`, `admin`, `catalog`, `college`, `course`, `deletion`, `department`, `folder`, `moderation`, `notification`, `report`, `resource`, `semester`, `session`, and `user`.

## Technology stack

| Area | Technology |
|---|---|
| Monorepo | npm workspaces |
| API | Node.js 24, Express 5, TypeScript |
| Validation | Zod 4 |
| Database | PostgreSQL 16+ and Prisma 7 |
| Cache and limits | Redis 7, ioredis |
| Authentication | JWT, rotating refresh-token concepts, bcrypt, Redis token revocation |
| Email | Nodemailer/SMTP |
| File storage | Local disk or Google Drive |
| Web | Next.js 15, React 19, TanStack Query, React Hook Form, Tailwind 4 |
| Android | Kotlin 2.0, Gradle 8.7, Compose, Hilt, Room, Retrofit, OkHttp, WorkManager |
| Tests | Vitest and Supertest |

## Primitives

PostgreSQL schema modules are split by domain:

- `identity_roles.prisma`: users, profiles, and scoped role posts
- `academic_structure.prisma`: colleges, departments, sessions, and courses
- `semesters.prisma`: global semesters, catalog entries, teacher links, and categories
- `resources_and_files.prisma`: resources, versions, physical files, folders, grants, and statistics
- `moderation_and_governance.prisma`: reports, deletions, escalations, comments, and notifications
- `notification_audit.prisma`: notifications and audit logs
- `enums.prisma`: account, resource, moderation, and storage enums

## Prerequisites

- Node.js 24
- npm
- A local PostgreSQL server
- Docker with Docker Compose
- pnpm only if you choose to use existing pnpm lock/workspace tooling
- Android Studio or a JDK 17-compatible Gradle environment for Android work

The API explicitly requires Node 24 (`>=24 <25`). PostgreSQL is **not** defined in Docker Compose.

## Local setup

For complete backend and Android setup commands, including USB and wireless debugging, see [SETUP.md](SETUP.md).

### 1. Start Redis

From the repository root:

```bash
docker compose up -d
docker compose ps
```

Redis is available at `redis://localhost:6379` and persists in the `notekoi-redis-data` volume.

### 2. Configure the API

```bash
cp apps/api/.env.example apps/api/.env
```

Set at least:

```dotenv
NODE_ENV=development
PORT=5000
DATABASE_URL=postgresql://postgres:password@localhost:5432/my_database?schema=public
TEST_DATABASE_URL=postgresql://postgres:password@localhost:5432/my_database_test?schema=public
REDIS_URL=redis://localhost:6379
JWT_SECRET=replace-with-a-long-random-string
JWT_EXPIRES_IN=24h
SEED_PASSWORD=Password123!
```

In development, local disk storage is the credential-free default if Google Drive values are unset.

### 3. Configure the web app

```bash
cp apps/web/.env.example apps/web/.env.local
```

The default configuration proxies browser API calls through Next.js:

```dotenv
NEXT_PUBLIC_API_URL=/api/v1
API_PROXY_TARGET=http://localhost:5000
NEXT_PUBLIC_SHOW_DEMO_ACCOUNTS=false
```

### 4. Install dependencies

```bash
npm install
```

Using pnpm is also possible where appropriate because a pnpm lockfile is present, but the root scripts and API package scripts are written for npm workspaces.

### 5. Generate and migrate the database

```bash
npm run db:generate
npm run db:migrate
npm run db:seed
```

The seed is development-only and refuses to run in production.

### 6. Start the web/API development servers

API and web should be started separately:

```bash
npm run dev:api
npm run dev:web
```

- API: `http://localhost:5000`
- Web: `http://localhost:3000`
- Health: `http://localhost:5000/health`

The root `npm run dev` script currently starts only the API.

## Running the project

| Task | Command |
|---|---|
| Start API | `npm run dev:api` |
| Start web app | `npm run dev:web` |
| Build all workspaces | `npm run build` |
| Type-check workspaces | `npm run typecheck` |
| Lint workspaces | `npm run lint` |
| Run API tests | `npm test` |

Android:

```bash
cd apps/android
./gradlew assembleDebug
./gradlew test
./gradlew connectedAndroidTest
```

## Environment configuration

Key API variables are validated in [apps/api/src/config/index.ts](/home/light/Work/working-on/NoteKoi---A-Centralized-Resource-Sharing-Platform/apps/api/src/config/index.ts). The template is [apps/api/.env.example](/home/light/Work/working-on/NoteKoi---A-Centralized-Resource-Sharing-Platform/apps/api/.env.example).

| Variable | Purpose |
|---|---|
| `DATABASE_URL` | Development PostgreSQL connection |
| `TEST_DATABASE_URL` | Isolated PostgreSQL connection for integration tests |
| `REDIS_URL` | Redis connection |
| `JWT_SECRET` | Access and session-token signing secret |
| `JWT_EXPIRES_IN` | Access-token lifetime |
| `SMTP_*` / `MAIL_FROM` | OTP and password-reset email |
| `STORAGE_PROVIDER` | `GOOGLE_DRIVE` or `LOCAL` |
| `GOOGLE_DRIVE_CLIENT_ID` / `SECRET` / `REFRESH_TOKEN` | Google Drive OAuth 2.0 credentials |
| `GOOGLE_DRIVE_ROOT_FOLDER_ID` | Root Drive folder |
| `LOCAL_STORAGE_DIR` | Local-file directory |
| `MAX_UPLOAD_MB` | Upload limit |
| `UPLOAD_TOKEN_TTL_SECONDS` | Upload-token lifetime |
| `ANDROID_CLIENT_SECRET` | Android protected-download HMAC client check |
| `SEED_PASSWORD` | Development demo-account password |
| `RATE_LIMIT_DISABLED` | Test-only limiter bypass |

Never commit real SMTP credentials, JWT secrets, database credentials, or Drive service-account JSON.

## Database workflows

```bash
npm run db:generate   # generate the Prisma client
npm run db:migrate    # create and apply development migrations
npm run db:status     # report migration status
npm run db:deploy     # deploy migrations to an environment
npm run db:studio     # open Prisma Studio
npm run db:seed       # rebuild the development demo dataset
```

Prisma reads [apps/api/prisma7.config.ts](/home/light/Work/working-on/NoteKoi---A-Centralized-Resource-Sharing-Platform/apps/api/prisma7.config.ts) for the schema directory and migration configuration.

## Testing

API tests use Vitest and Supertest and replace `DATABASE_URL` with `TEST_DATABASE_URL` for integration runs. Run:

```bash
npm test
npm run test:watch --workspace=@repo/api
```

Targeted test files include authentication, resource upload/read/versions/grants/publishing, moderation, governance, reports, deletions, folders, notifications, admin, visibility, upload tokens, Android client checks, and middleware/error behavior.

Tests must not use the development database. Ensure `TEST_DATABASE_URL` points to an isolated disposable database.

## API contract

The API mounts all application routes under `/api/v1`. `/health` is unversioned.

Success responses use:

```json
{
  "success": true,
  "message": "Human-readable status",
  "data": {},
  "meta": {}
}
```

Error responses use:

```json
{
  "success": false,
  "message": "Human-readable error",
  "code": "VALIDATION_ERROR",
  "errors": []
}
```

Primary route families:

- `/api/v1/auth`
- `/api/v1/colleges`
- `/api/v1/departments`
- `/api/v1/sessions`
- `/api/v1/courses`
- `/api/v1/semesters`
- `/api/v1/catalog`
- `/api/v1/teacher/courses`
- `/api/v1/users`
- `/api/v1/folders`
- `/api/v1/resources`
- `/api/v1/moderation`
- `/api/v1/reports`
- `/api/v1/deletions`
- `/api/v1/notifications`
- `/api/v1/admin`

Detailed Android-facing endpoints are documented in [apps/android/docs/api-reference.md](/home/light/Work/working-on/NoteKoi---A-Centralized-Resource-Sharing-Platform/apps/android/docs/api-reference.md).

## Android app

The Android project is a modular Kotlin + Jetpack Compose + Material 3 app (`minSdk = 26`, `compileSdk = 35`) organized into `:app`, `:core:*` (`model`, `auth`, `network`, `database`, `ui`), and `:feature:*` (`auth`, `home`, `library`, `resource`, `upload`, `myspace`, `inbox`, `review`, `admin`) Gradle modules.

Key implemented capabilities:

- State-driven adaptive navigation (`NoteKoiAppShell` with `NavigationBar` / `NavigationRail` and `AuthorityNavigation` drawer)
- Persistent auth sessions via `EncryptedSharedPreferences` (`TokenStore`) and rotating refresh tokens (`TokenRefreshAuthenticator`)
- Email OTP verification, profile verification gates, and rejected-profile resubmission (`ResubmitProfileDialog`)
- Guest public browsing (`PLATFORM`), student batch/college browsing, and teacher `My Courses` / `Platform` browsing
- Background uploads via `WorkManager` (`UploadWorker`) supporting `DIRECT_DRIVE` chunked uploads and multipart fallback
- CR/Co-CR moderation, student verification, category management, and promotion requests
- Sub-Admin teacher verification, role management, and escalation/report/deletion resolution
- Platform Admin institutional CRUD, Sub-Admin appointment, resource overrides, and audit logs
- Room-backed offline reading ledger (`DownloadedFileEntity`, `ReadingProgressEntity`) and Tink `StreamingAead` encrypted private storage (`ProtectedFileVault` + `FLAG_SECURE` viewer)

Android specifications and user flows are in [apps/android/docs/](/home/light/Work/working-on/NoteKoi---A-Centralized-Resource-Sharing-Platform/apps/android/docs/).

## Storage and protected resources

The API stores a `PhysicalFile` once and may link multiple `ResourceVersion` rows to it. This enables content deduplication by hash.

Storage behavior:

- `GOOGLE_DRIVE`: production provider supporting both proxied uploads/downloads and `DIRECT_DRIVE` resumable upload sessions.
- `LOCAL`: development/test provider under `LOCAL_STORAGE_DIR`.
- `S3`: an enum/provider type exists in Prisma for future support, but no runtime driver is implemented.

For protected Android downloads (`isProtected = true`, restricted to PDF, PNG, and JPG), the API verifies HMAC-signed `X-NoteKoi-*` Android client headers (`403 PROTECTED_ANDROID_ONLY` for non-Android clients). The Android app encrypts protected files in app-private storage (`ProtectedFileVault`), renders them in-app under `FLAG_SECURE`, and wipes them on explicit sign-out or `401 TOKEN_REVOKED`.

## Current implementation boundaries

- The `Comment` Prisma model exists, but no comment API routes or client UI are implemented.
- `S3` exists in the `StorageProvider` enum, while runtime storage supports `LOCAL` and `GOOGLE_DRIVE`.
- In `apps/web`, `/admin/*` pages exist under `RequireRole`, but `AppShell` does not link to them; `apps/web/src/features/folders/` and `Resubmit`/profile-edit UI are also not wired into web routes (these workflows are wired in `apps/android`).
- The API exposes `/api/v1/users/me/push-token` for device push tokens, and Android defines the Retrofit endpoint, but Firebase Cloud Messaging (FCM) client registration is not yet wired in `apps/android`.
- The seed script is development-only and is intentionally destructive to its demo namespace: rerunning it rebuilds the demo data.
- `packages/` is reserved for future shared packages and is currently empty.
- The root `npm run dev` command starts only the API; use `npm run dev:web` in a second terminal.

## Troubleshooting

### API refuses to start

The Zod configuration loader validates required environment variables before the server starts. Compare `apps/api/.env` against [apps/api/.env.example](/home/light/Work/working-on/NoteKoi---A-Centralized-Resource-Sharing-Platform/apps/api/.env.example). Verify Node is 24 and `JWT_SECRET` is at least 32 characters.

### Database connection fails

PostgreSQL is external to Docker Compose. Confirm the server is running on port 5432 and `DATABASE_URL` points to the correct database and schema.

### Redis or health check fails

Run:

```bash
docker compose up -d
docker compose logs -f redis
docker compose ps
```

### Port already in use

Change `PORT` for the API or stop the process using the selected port. The web app uses port 3000 by default.

### Production startup fails

Production requires SMTP credentials, Google Drive credentials and root folder, `SEED_PASSWORD`, and `STORAGE_DRIVER` not set to `local`. `RATE_LIMIT_DISABLED=true` is rejected.

### Web cannot authenticate

Use the same-origin `/api/v1` configuration and confirm `API_PROXY_TARGET` reaches the Express server. The Next.js rewrite keeps browser cookies first-party.

### Test database issues

Set `TEST_DATABASE_URL` to a separate database and run migrations there. Never point tests at `DATABASE_URL` or a production database.
