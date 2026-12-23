/**
 * Clean idempotent development seeder for NoteKoi.
 *
 * Seeds two colleges, departments, sessions, semesters 1–8, courses, categories,
 * all 22 `@notekoi.local` demo accounts (matching `apps/web/src/features/auth/demo-accounts.ts`),
 * sample resources across every audience/state, plus sample notification, report, and deletion rows.
 *
 * Refuses to run when `NODE_ENV=production`.
 * Every account uses `SEED_PASSWORD` from `apps/api/.env`.
 */
import { randomUUID } from "node:crypto";
import type {
  AudienceType,
  ProfileVerificationStatus,
  UploaderType,
  UserRoleType,
  VersionState,
} from "../generated/prisma/enums.js";
import { config } from "../src/config/index.js";
import { removeStoredFile, sha256, storeFile } from "../src/lib/drive.js";
import { hashPassword } from "../src/lib/hash.js";
import { prisma } from "../src/lib/prisma.js";

if (config.isProduction) {
  throw new Error("prisma/seed.ts is a development seed and refuses to run with NODE_ENV=production");
}

const seedPassword: string = config.seedPassword ?? "";
if (!seedPassword) {
  throw new Error("SEED_PASSWORD is missing. Add it to apps/api/.env (see .env.example).");
}

const DEMO_DOMAIN = "@notekoi.local";
const emailFor = (localPart: string) => `${localPart}${DEMO_DOMAIN}`;

const MINIMAL_PDF = Buffer.from(
  "%PDF-1.4\n1 0 obj<<>>endobj\n2 0 obj<< /Type /Catalog /Pages 3 0 R >>endobj\n3 0 obj<< /Type /Pages /Kids[4 0 R] /Count 1 >>endobj\n4 0 obj<< /Type /Page /Parent 3 0 R /MediaBox[0 0 300 200] >>endobj\nxref\n0 5\n0000000000 65535 f \n0000000009 00000 n \n0000000027 00000 n \n0000000074 00000 n \n0000000131 00000 n \ntrailer<< /Size 5 /Root 2 0 R >>\nstartxref\n201\n%%EOF\n",
  "utf8",
);

async function resetDemoNamespace(): Promise<void> {
  const demoUsers = await prisma.user.findMany({
    where: { email: { endsWith: DEMO_DOMAIN } },
    select: { id: true },
  });
  const demoUserIds = demoUsers.map((u) => u.id);
  if (demoUserIds.length === 0) return;

  const demoResources = await prisma.resource.findMany({
    where: { uploaderId: { in: demoUserIds } },
    select: { id: true },
  });
  const resourceIds = demoResources.map((r) => r.id);

  const orphanCandidateFiles =
    resourceIds.length > 0
      ? await prisma.physicalFile.findMany({
          where: { versions: { some: { resourceId: { in: resourceIds } } } },
          select: { id: true, storageProvider: true, driveFileId: true },
        })
      : [];

  await prisma.$transaction(async (tx) => {
    await tx.notification.deleteMany({ where: { userId: { in: demoUserIds } } });

    if (resourceIds.length > 0) {
      await tx.resourceStatEvent.deleteMany({ where: { resourceId: { in: resourceIds } } });
      await tx.moderationEscalation.deleteMany({ where: { resourceId: { in: resourceIds } } });
      await tx.report.deleteMany({ where: { resourceId: { in: resourceIds } } });
      await tx.deletionRequest.deleteMany({ where: { resourceId: { in: resourceIds } } });
      await tx.comment.deleteMany({ where: { resourceId: { in: resourceIds } } });
      await tx.resourceBatchGrant.deleteMany({ where: { resourceId: { in: resourceIds } } });
      await tx.resource.updateMany({ where: { id: { in: resourceIds } }, data: { currentVersionId: null } });
      await tx.resourceVersion.deleteMany({ where: { resourceId: { in: resourceIds } } });
      await tx.resource.deleteMany({ where: { id: { in: resourceIds } } });
    }

    await tx.category.deleteMany({ where: { createdById: { in: demoUserIds } } });
    await tx.userRole.deleteMany({ where: { userId: { in: demoUserIds } } });
    await tx.studentProfile.deleteMany({ where: { userId: { in: demoUserIds } } });
    await tx.teacherProfile.deleteMany({ where: { userId: { in: demoUserIds } } });
  });

  for (const file of orphanCandidateFiles) {
    const refs = await prisma.resourceVersion.count({ where: { physicalFileId: file.id } });
    if (refs === 0) {
      await removeStoredFile(file);
      await prisma.physicalFile.deleteMany({ where: { id: file.id } });
    }
  }
}

async function seed(): Promise<void> {
  const passwordHash = await hashPassword(seedPassword);
  const now = new Date();

  await resetDemoNamespace();

  // ── 1. Colleges, Departments, Sessions, Courses ─────────────────────────────
  const collegeA = await prisma.college.upsert({
    where: { name: "NoteKoi Demo College" },
    update: { isActive: true },
    create: { name: "NoteKoi Demo College" },
  });
  const collegeB = await prisma.college.upsert({
    where: { name: "Second Demo College" },
    update: { isActive: true },
    create: { name: "Second Demo College" },
  });

  const cse = await prisma.department.upsert({
    where: { name: "CSE" },
    update: { isActive: true },
    create: { name: "CSE" },
  });
  const eee = await prisma.department.upsert({
    where: { name: "EEE" },
    update: { isActive: true },
    create: { name: "EEE" },
  });

  for (const [collegeId, departmentId] of [
    [collegeA.id, cse.id],
    [collegeA.id, eee.id],
    [collegeB.id, cse.id],
  ] as const) {
    await prisma.collegeDepartment.upsert({
      where: { unique_college_department: { collegeId, departmentId } },
      update: {},
      create: { collegeId, departmentId },
    });
  }

  const upsertSession = (departmentId: string, name: string) =>
    prisma.session.upsert({
      where: { unique_session_department_name: { departmentId, name } },
      update: { isActive: true },
      create: { departmentId, name },
    });

  const cse2021 = await upsertSession(cse.id, "CSE 2021-22");
  const cse2022 = await upsertSession(cse.id, "CSE 2022-23");
  const eee2022 = await upsertSession(eee.id, "EEE 2022-23");

  const upsertCourse = (departmentId: string, name: string, semester: number) =>
    prisma.course.upsert({
      where: { unique_course_department_name: { departmentId, name } },
      update: { isActive: true, semester },
      create: { departmentId, name, semester },
    });

  const dsCourse = await upsertCourse(cse.id, "Data Structures", 3);
  const algoCourse = await upsertCourse(cse.id, "Algorithms", 3);
  const dlCourse = await upsertCourse(cse.id, "Digital Logic", 3);
  const dmCourse = await upsertCourse(cse.id, "Discrete Math", 3);
  const osCourse = await upsertCourse(cse.id, "Operating Systems", 5);
  const circuitCourse = await upsertCourse(eee.id, "Circuit Analysis", 1);
  const deCourse = await upsertCourse(eee.id, "Digital Electronics", 3);

  // ── 2. Users, Profiles, Roles ───────────────────────────────────────────────
  const upsertUser = async (opts: {
    local: string;
    name: string;
    type?: "STUDENT" | "TEACHER" | "PLATFORM_ADMIN";
    emailVerified?: boolean;
    status?: "ACTIVE" | "SUSPENDED";
  }) => {
    const email = emailFor(opts.local);
    return prisma.user.upsert({
      where: { email },
      update: {
        name: opts.name,
        type: opts.type ?? "STUDENT",
        passwordHash,
        emailVerifiedAt: opts.emailVerified === false ? null : now,
        accountStatus: opts.status ?? "ACTIVE",
      },
      create: {
        email,
        name: opts.name,
        type: opts.type ?? "STUDENT",
        passwordHash,
        emailVerifiedAt: opts.emailVerified === false ? null : now,
        accountStatus: opts.status ?? "ACTIVE",
      },
    });
  };

  const upsertStudent = async (opts: {
    local: string;
    name: string;
    collegeId: string;
    departmentId: string;
    sessionId: string;
    regNo: string;
    verification?: ProfileVerificationStatus;
    rejectionReason?: string;
    includeOtherColleges?: boolean;
    emailVerified?: boolean;
    status?: "ACTIVE" | "SUSPENDED";
  }) => {
    const user = await upsertUser({
      local: opts.local,
      name: opts.name,
      emailVerified: opts.emailVerified,
      status: opts.status,
    });
    await prisma.studentProfile.create({
      data: {
        userId: user.id,
        collegeId: opts.collegeId,
        departmentId: opts.departmentId,
        sessionId: opts.sessionId,
        regNo: opts.regNo,
        verificationStatus: opts.verification ?? "ACTIVE",
        rejectedReason: opts.rejectionReason ?? null,
        includeOtherColleges: opts.includeOtherColleges ?? false,
      },
    });
    return user;
  };

  const upsertTeacher = async (opts: {
    local: string;
    name: string;
    collegeId: string;
    departmentIds: string[];
    verification?: ProfileVerificationStatus;
  }) => {
    const user = await upsertUser({ local: opts.local, name: opts.name, type: "TEACHER" });
    const profile = await prisma.teacherProfile.create({
      data: {
        userId: user.id,
        collegeId: opts.collegeId,
        verificationStatus: opts.verification ?? "ACTIVE",
      },
    });
    for (const departmentId of opts.departmentIds) {
      await prisma.teacherDepartment.create({
        data: { teacherProfileId: profile.id, departmentId },
      });
    }
    return { user, profile };
  };

  const admin = await upsertUser({ local: "admin", name: "Platform Admin", type: "PLATFORM_ADMIN" });

  const subAdminA = await upsertTeacher({ local: "subadmin", name: "Dr. Ayesha SubAdmin", collegeId: collegeA.id, departmentIds: [cse.id] });
  const subAdminB = await upsertTeacher({ local: "subadmin-b", name: "Prof. Tariq SubAdmin B", collegeId: collegeB.id, departmentIds: [cse.id] });
  const teacher1 = await upsertTeacher({ local: "teacher1", name: "Dr. Hasan CSE", collegeId: collegeA.id, departmentIds: [cse.id] });
  const teacher2 = await upsertTeacher({ local: "teacher2", name: "Farhana Lecturer", collegeId: collegeA.id, departmentIds: [cse.id] });
  const teacherMulti = await upsertTeacher({ local: "teacher-multi", name: "Dr. Kamal Multi", collegeId: collegeA.id, departmentIds: [cse.id, eee.id] });
  const teacherDiscrete = await upsertTeacher({ local: "teacher-discrete", name: "Nabila Discrete", collegeId: collegeA.id, departmentIds: [cse.id] });
  await upsertTeacher({ local: "teacher-b", name: "Dr. Rafiq College B", collegeId: collegeB.id, departmentIds: [cse.id] });
  await upsertTeacher({ local: "teacher-pending", name: "Pending Teacher", collegeId: collegeA.id, departmentIds: [cse.id], verification: "PENDING_VERIFICATION" });

  const cr = await upsertStudent({ local: "cr", name: "Nadia CR", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2022.id, regNo: "2022-CSE-001" });
  const coCr = await upsertStudent({ local: "cocr", name: "Sami Co-CR", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2022.id, regNo: "2022-CSE-002" });
  const crOld = await upsertStudent({ local: "cr-old", name: "Rashed CR 21", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2021.id, regNo: "2021-CSE-001" });
  const crEee = await upsertStudent({ local: "cr-eee", name: "Mahi CR EEE", collegeId: collegeA.id, departmentId: eee.id, sessionId: eee2022.id, regNo: "2022-EEE-001" });

  const student1 = await upsertStudent({ local: "student1", name: "Arif Student", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2022.id, regNo: "2022-CSE-010" });
  const student2 = await upsertStudent({ local: "student2", name: "Tania Student", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2022.id, regNo: "2022-CSE-011" });
  await upsertStudent({ local: "student-old", name: "Imran Batch 21", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2021.id, regNo: "2021-CSE-010" });
  await upsertStudent({ local: "student-eee", name: "Sadia EEE", collegeId: collegeA.id, departmentId: eee.id, sessionId: eee2022.id, regNo: "2022-EEE-010" });
  await upsertStudent({ local: "student-b", name: "Zayed College B", collegeId: collegeB.id, departmentId: cse.id, sessionId: cse2022.id, regNo: "B-2022-001" });
  const studentBOptIn = await upsertStudent({ local: "student-b-optin", name: "Lina Opt-In B", collegeId: collegeB.id, departmentId: cse.id, sessionId: cse2022.id, regNo: "B-2022-002", includeOtherColleges: true });
  await upsertStudent({ local: "student-pending", name: "Pending Student", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2022.id, regNo: "2022-CSE-099", verification: "PENDING_VERIFICATION" });
  await upsertStudent({ local: "student-rejected", name: "Rejected Student", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2022.id, regNo: "2022-CSE-098", verification: "REJECTED", rejectionReason: "Registration number does not match department roll." });
  await upsertStudent({ local: "student-noemail", name: "Unverified Email", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2022.id, regNo: "2022-CSE-097", emailVerified: false });
  await upsertStudent({ local: "suspended", name: "Suspended Account", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2022.id, regNo: "2022-CSE-096", status: "SUSPENDED" });

  const grantRole = (opts: {
    userId: string;
    role: UserRoleType;
    scope: "PLATFORM" | "COLLEGE" | "DEPARTMENT_SESSION";
    collegeId?: string;
    departmentId?: string;
    sessionId?: string;
    assignedById: string;
  }) =>
    prisma.userRole.create({
      data: {
        userId: opts.userId,
        role: opts.role,
        scope: opts.scope,
        collegeId: opts.collegeId ?? null,
        departmentId: opts.departmentId ?? null,
        sessionId: opts.sessionId ?? null,
        assignedById: opts.assignedById,
      },
    });

  await grantRole({ userId: admin.id, role: "PLATFORM_ADMIN", scope: "PLATFORM", assignedById: admin.id });
  await grantRole({ userId: subAdminA.user.id, role: "SUB_ADMIN", scope: "COLLEGE", collegeId: collegeA.id, assignedById: admin.id });
  await grantRole({ userId: subAdminB.user.id, role: "SUB_ADMIN", scope: "COLLEGE", collegeId: collegeB.id, assignedById: admin.id });
  await grantRole({ userId: cr.id, role: "CR", scope: "DEPARTMENT_SESSION", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2022.id, assignedById: subAdminA.user.id });
  await grantRole({ userId: coCr.id, role: "CO_CR", scope: "DEPARTMENT_SESSION", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2022.id, assignedById: subAdminA.user.id });
  await grantRole({ userId: crOld.id, role: "CR", scope: "DEPARTMENT_SESSION", collegeId: collegeA.id, departmentId: cse.id, sessionId: cse2021.id, assignedById: subAdminA.user.id });
  await grantRole({ userId: crEee.id, role: "CR", scope: "DEPARTMENT_SESSION", collegeId: collegeA.id, departmentId: eee.id, sessionId: eee2022.id, assignedById: subAdminA.user.id });

  // ── 3. Semesters, Catalog Links, Categories ─────────────────────────────────
  const semesters = await Promise.all(
    Array.from({ length: 8 }, (_, idx) => idx + 1).map((number) =>
      prisma.semester.upsert({
        where: { number },
        update: {},
        create: { number, name: `Semester ${number}` },
      }),
    ),
  );
  const semByNum = new Map(semesters.map((s) => [s.number, s]));

  const linkSemesterCourse = async (semNum: number, courseId: string, teacherProfileId: string) => {
    const sem = semByNum.get(semNum)!;
    const sc = await prisma.semesterCourse.upsert({
      where: { unique_semester_course: { semesterId: sem.id, courseId } },
      update: {},
      create: { semesterId: sem.id, courseId },
    });
    await prisma.semesterCourseTeacher.upsert({
      where: { unique_semester_course_teacher: { semesterCourseId: sc.id, teacherProfileId } },
      update: {},
      create: { semesterCourseId: sc.id, teacherProfileId },
    });
    return sc;
  };

  const scDs = await linkSemesterCourse(3, dsCourse.id, teacher1.profile.id);
  const scAlgo = await linkSemesterCourse(3, algoCourse.id, teacher2.profile.id);
  await linkSemesterCourse(3, dlCourse.id, teacherMulti.profile.id);
  await linkSemesterCourse(3, dmCourse.id, teacherDiscrete.profile.id);
  await linkSemesterCourse(5, osCourse.id, teacherMulti.profile.id);
  await linkSemesterCourse(1, circuitCourse.id, teacherMulti.profile.id);
  await linkSemesterCourse(3, deCourse.id, teacherMulti.profile.id);

  const categories = new Map<string, string>();
  for (const sc of [scDs, scAlgo]) {
    for (const name of ["Student notes", "Question bank", "Assignments", "Books"]) {
      const cat = await prisma.category.upsert({
        where: { unique_category_course_college_name: { semesterCourseId: sc.id, collegeId: collegeA.id, name } },
        update: { createdById: cr.id },
        create: { semesterCourseId: sc.id, collegeId: collegeA.id, name, createdById: cr.id },
      });
      categories.set(`${sc.courseId}:${name}`, cat.id);
    }
  }

  // ── 4. Resources across Audiences & States ──────────────────────────────────
  const samples: Array<{
    key: string;
    title: string;
    uploaderId: string;
    uploaderType: UploaderType;
    collegeId: string;
    departmentId: string;
    courseId: string;
    sessionId: string | null;
    audience: AudienceType;
    state: Extract<VersionState, "PENDING" | "APPROVED" | "REJECTED">;
    semesterCourseId?: string;
    categoryId?: string;
    grantSessionIds?: string[];
    resourceType?: string;
  }> = [
    { key: "private-pending", title: "Draft Lecture Notes", uploaderId: teacher1.user.id, uploaderType: "TEACHER", collegeId: collegeA.id, departmentId: cse.id, courseId: dsCourse.id, sessionId: null, audience: "PRIVATE", state: "PENDING" },
    { key: "private-approved", title: "Algorithm Complexity Handout", uploaderId: teacherMulti.user.id, uploaderType: "TEACHER", collegeId: collegeA.id, departmentId: cse.id, courseId: algoCourse.id, sessionId: null, audience: "PRIVATE", state: "APPROVED" },
    { key: "private-rejected", title: "OS Draft Rejected", uploaderId: subAdminA.user.id, uploaderType: "TEACHER", collegeId: collegeA.id, departmentId: cse.id, courseId: osCourse.id, sessionId: null, audience: "PRIVATE", state: "REJECTED" },
    { key: "college-pending", title: "Binary Search Trees Notes", uploaderId: student1.id, uploaderType: "STUDENT", collegeId: collegeA.id, departmentId: cse.id, courseId: dsCourse.id, sessionId: cse2022.id, audience: "COLLEGE", state: "PENDING", semesterCourseId: scDs.id, categoryId: categories.get(`${dsCourse.id}:Student notes`) },
    { key: "college-approved", title: "Dynamic Programming Sheet", uploaderId: student2.id, uploaderType: "STUDENT", collegeId: collegeA.id, departmentId: cse.id, courseId: algoCourse.id, sessionId: cse2022.id, audience: "COLLEGE", state: "APPROVED", semesterCourseId: scAlgo.id, categoryId: categories.get(`${algoCourse.id}:Student notes`) },
    { key: "college-rejected", title: "College B Rejected Note", uploaderId: studentBOptIn.id, uploaderType: "STUDENT", collegeId: collegeB.id, departmentId: cse.id, courseId: dsCourse.id, sessionId: cse2022.id, audience: "COLLEGE", state: "REJECTED" },
    { key: "permitted-pending", title: "Process Scheduling Slides", uploaderId: student1.id, uploaderType: "STUDENT", collegeId: collegeA.id, departmentId: cse.id, courseId: osCourse.id, sessionId: cse2022.id, audience: "PERMITTED", state: "PENDING", grantSessionIds: [cse2022.id], resourceType: "SLIDES" },
    { key: "permitted-approved", title: "Trees and Graphs Slides", uploaderId: teacher1.user.id, uploaderType: "TEACHER", collegeId: collegeA.id, departmentId: cse.id, courseId: dsCourse.id, sessionId: null, audience: "PERMITTED", state: "APPROVED", grantSessionIds: [cse2021.id, cse2022.id], semesterCourseId: scDs.id, resourceType: "SLIDES" },
    { key: "permitted-rejected", title: "Graph Theory Rejected", uploaderId: teacherMulti.user.id, uploaderType: "TEACHER", collegeId: collegeA.id, departmentId: cse.id, courseId: algoCourse.id, sessionId: null, audience: "PERMITTED", state: "REJECTED", grantSessionIds: [cse2021.id] },
    { key: "platform-pending", title: "Midterm Question Bank", uploaderId: cr.id, uploaderType: "STUDENT", collegeId: collegeA.id, departmentId: cse.id, courseId: dsCourse.id, sessionId: cse2022.id, audience: "PLATFORM", state: "PENDING", semesterCourseId: scDs.id, categoryId: categories.get(`${dsCourse.id}:Question bank`), resourceType: "QUESTION_BANK" },
    { key: "platform-approved", title: "Sorting & Searching Guide", uploaderId: cr.id, uploaderType: "STUDENT", collegeId: collegeA.id, departmentId: cse.id, courseId: algoCourse.id, sessionId: cse2022.id, audience: "PLATFORM", state: "APPROVED", semesterCourseId: scAlgo.id, categoryId: categories.get(`${algoCourse.id}:Question bank`), resourceType: "QUESTION_BANK" },
    { key: "platform-rejected", title: "Unformatted Scan", uploaderId: subAdminA.user.id, uploaderType: "TEACHER", collegeId: collegeA.id, departmentId: cse.id, courseId: osCourse.id, sessionId: null, audience: "PLATFORM", state: "REJECTED" },
  ];

  let approvedCollegeResourceId: string | null = null;
  let approvedPlatformResourceId: string | null = null;

  for (const sample of samples) {
    const buffer = Buffer.concat([MINIMAL_PDF, Buffer.from(`\n% ${sample.key}\n`, "utf8")]);
    const contentHash = sha256(buffer);
    let file = await prisma.physicalFile.findUnique({ where: { contentHash }, select: { id: true } });

    if (!file) {
      const fileId = randomUUID();
      const stored = await storeFile({
        buffer,
        fileName: `${sample.key}.pdf`,
        mimeType: "application/pdf",
        fileId,
      });
      file = await prisma.physicalFile.create({
        data: {
          id: fileId,
          contentHash,
          sizeBytes: BigInt(buffer.length),
          mimeType: "application/pdf",
          storageProvider: stored.provider,
          driveFileId: stored.provider === "GOOGLE_DRIVE" ? stored.fileId : null,
          driveFolderId: stored.folderId,
          driveWebViewLink: stored.webViewLink,
          driveWebContentLink: stored.webContentLink,
        },
        select: { id: true },
      });
    }

    const resource = await prisma.resource.create({
      data: {
        uploaderId: sample.uploaderId,
        uploaderType: sample.uploaderType,
        collegeId: sample.collegeId,
        departmentId: sample.departmentId,
        courseId: sample.courseId,
        semesterCourseId: sample.semesterCourseId ?? null,
        categoryId: sample.categoryId ?? null,
        sessionId: sample.sessionId,
        title: sample.title,
        description: `Seeded ${sample.state.toLowerCase()} ${sample.audience.toLowerCase()} sample`,
        tags: `demo,${sample.audience.toLowerCase()},${sample.state.toLowerCase()}`,
        resourceType: sample.resourceType ?? "NOTES",
        audience: sample.audience,
        state: sample.state,
      },
      select: { id: true },
    });

    const version = await prisma.resourceVersion.create({
      data: {
        resourceId: resource.id,
        versionNo: 1,
        physicalFileId: file.id,
        state: sample.state,
        rejectionReason: sample.state === "REJECTED" ? "Seeded rejection for moderation demo." : null,
        uploadedById: sample.uploaderId,
      },
      select: { id: true },
    });

    await prisma.resource.update({
      where: { id: resource.id },
      data: { currentVersionId: version.id },
    });

    if (sample.grantSessionIds?.length) {
      await prisma.resourceBatchGrant.createMany({
        data: sample.grantSessionIds.map((sessionId) => ({
          resourceId: resource.id,
          collegeId: sample.collegeId,
          departmentId: sample.departmentId,
          sessionId,
          grantedById: sample.uploaderId,
        })),
        skipDuplicates: true,
      });
    }

    if (sample.key === "college-approved") approvedCollegeResourceId = resource.id;
    if (sample.key === "platform-approved") approvedPlatformResourceId = resource.id;
  }

  // ── 5. Sample Notification, Report, Deletion Request ────────────────────────
  await prisma.notification.create({
    data: {
      userId: cr.id,
      type: "RESOURCE_APPROVED",
      payload: {
        title: "Sample college resource published",
        body: "Dynamic Programming Sheet is live for CSE 2022-23.",
      },
    },
  });

  if (approvedCollegeResourceId) {
    await prisma.report.create({
      data: {
        resourceId: approvedCollegeResourceId,
        reporterId: student1.id,
        reason: "Sample report for Sub-Admin review queue",
        status: "PENDING",
      },
    });
  }

  if (approvedPlatformResourceId) {
    await prisma.deletionRequest.create({
      data: {
        resourceId: approvedPlatformResourceId,
        requesterId: cr.id,
        reason: "Sample deletion request for Sub-Admin queue",
        status: "PENDING",
      },
    });
  }

  console.log("✔ NoteKoi seed complete: 2 colleges, 2 departments, 8 semesters, 7 courses, 23 @notekoi.local accounts, 12 resources.");
  console.log("  Sign in with any @notekoi.local account using SEED_PASSWORD from apps/api/.env.");
}

seed()
  .catch((error: unknown) => {
    console.error("[seed] failed:", error);
    process.exitCode = 1;
  })
  .finally(async () => {
    await prisma.$disconnect();
  });
