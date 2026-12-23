import request from "supertest";
import { beforeAll, describe, expect, it, vi } from "vitest";
import app from "../src/app.js";
import { prisma } from "../src/lib/prisma.js";
import { hashPassword } from "../src/lib/hash.js";

const mailBox = vi.hoisted(() => ({ sent: [] as { to: string; code: string }[] }));
vi.mock("../src/lib/mailer.js", () => ({
  sendOtpEmail: async (input: { to: string; name: string; code: string; purpose: string }) => { mailBox.sent.push(input); },
}));
vi.mock("../src/lib/redis.js", async () => {
  const { createRedisMock } = await import("./helpers/redis-mock.js");
  return createRedisMock();
});

const describeWithDatabase = process.env.TEST_DATABASE_URL ? describe : describe.skip;
const runId = `${Date.now().toString(36)}${Math.floor(Math.random() * 10_000)}`;
const password = "Pass1234!";
const api = () => request(app);

const cookieFrom = (setCookie: unknown) => {
  const cookie = ((setCookie ?? []) as string[]).find((value) => value.startsWith("accessToken="));
  if (!cookie) throw new Error("Login did not set the accessToken cookie");
  return cookie.split(";")[0] as string;
};

const signUpStudent = async (label: string, sessionId: string, departmentId: string, collegeId: string) => {
  const email = `catalog-${label}-${runId}@test.local`;
  const registration = await api().post("/api/v1/auth/register").send({
    role: "STUDENT", name: label, email, password, collegeId, departmentId, sessionId, regNo: `CAT-${label}-${runId}`,
  });
  expect(registration.status).toBe(201);
  const userId = String(registration.body.data.userId);
  await prisma.user.update({ where: { id: userId }, data: { emailVerifiedAt: new Date() } });
  const login = await api().post("/api/v1/auth/login").send({ email, password });
  expect(login.status).toBe(200);
  await prisma.studentProfile.update({ where: { userId }, data: { verificationStatus: "ACTIVE", verifiedAt: new Date() } });
  return { userId, cookie: cookieFrom(login.headers["set-cookie"]) };
};

const signUpTeacher = async (label: string, collegeId: string, departmentId: string) => {
  const email = `catalog-teacher-${label}-${runId}@test.local`;
  const registration = await api().post("/api/v1/auth/register").send({
    role: "TEACHER", name: `Catalog Teacher ${label}`, email, password, collegeId, departmentIds: [departmentId],
  });
  expect(registration.status).toBe(201);
  const userId = String(registration.body.data.userId);
  await prisma.user.update({ where: { id: userId }, data: { emailVerifiedAt: new Date() } });
  const login = await api().post("/api/v1/auth/login").send({ email, password });
  expect(login.status).toBe(200);
  const profile = await prisma.teacherProfile.update({ where: { userId }, data: { verificationStatus: "ACTIVE", verifiedAt: new Date() } });
  return { userId, profileId: profile.id, cookie: cookieFrom(login.headers["set-cookie"]) };
};

const createResource = (input: {
  uploaderId: string;
  uploaderType: "STUDENT" | "TEACHER";
  collegeId: string;
  departmentId: string;
  courseId: string;
  semesterCourseId: string;
  categoryId?: string;
  sessionId?: string;
}) => prisma.resource.create({
  data: {
    uploaderId: input.uploaderId,
    uploaderType: input.uploaderType,
    collegeId: input.collegeId,
    departmentId: input.departmentId,
    sessionId: input.sessionId ?? null,
    courseId: input.courseId,
    semesterCourseId: input.semesterCourseId,
    categoryId: input.categoryId,
    title: `Catalog fixture ${runId}`,
    resourceType: "NOTES",
    audience: input.uploaderType === "TEACHER" ? "PRIVATE" : "COLLEGE",
    state: "PENDING",
  },
});

describeWithDatabase("global semester and course catalog API", () => {
  let collegeAId: string;
  let collegeBId: string;
  let cseId: string;
  let eeeId: string;
  let cseSessionId: string;
  let eeeSessionId: string;
  let semester3Id: string;
  let semester4Id: string;
  let cseCourseId: string;
  let eeeCourseId: string;
  let entryId: string;
  let eeeEntryId: string;
  let admin: { userId: string; cookie: string };
  let crA: { userId: string; cookie: string };
  let crB: { userId: string; cookie: string };
  let crEee: { userId: string; cookie: string };
  let student: { userId: string; cookie: string };
  let teacher: { userId: string; profileId: string; cookie: string };
  let teacherB: { userId: string; profileId: string; cookie: string };
  let subAdminA: { userId: string; profileId: string; cookie: string };

  beforeAll(async () => {
    if (!process.env.TEST_DATABASE_URL) return;
    const colleges = await Promise.all([
      prisma.college.create({ data: { name: `Catalog College A ${runId}` } }),
      prisma.college.create({ data: { name: `Catalog College B ${runId}` } }),
    ]);
    collegeAId = colleges[0]!.id;
    collegeBId = colleges[1]!.id;
    const departments = await Promise.all([
      prisma.department.create({ data: { name: `Catalog CSE ${runId}` } }),
      prisma.department.create({ data: { name: `Catalog EEE ${runId}` } }),
    ]);
    cseId = departments[0]!.id;
    eeeId = departments[1]!.id;
    await prisma.collegeDepartment.createMany({
      data: [
        { collegeId: collegeAId, departmentId: cseId },
        { collegeId: collegeAId, departmentId: eeeId },
        { collegeId: collegeBId, departmentId: cseId },
      ],
    });
    const sessions = await Promise.all([
      prisma.session.create({ data: { departmentId: cseId, name: `Catalog CSE Batch ${runId}` } }),
      prisma.session.create({ data: { departmentId: eeeId, name: `Catalog EEE Batch ${runId}` } }),
    ]);
    cseSessionId = sessions[0]!.id;
    eeeSessionId = sessions[1]!.id;
    const semester3 = await prisma.semester.findUniqueOrThrow({ where: { number: 3 } });
    const semester4 = await prisma.semester.findUniqueOrThrow({ where: { number: 4 } });
    semester3Id = semester3.id;
    semester4Id = semester4.id;
    const courses = await Promise.all([
      prisma.course.create({ data: { departmentId: cseId, name: `Catalog Algorithms ${runId}` } }),
      prisma.course.create({ data: { departmentId: eeeId, name: `Catalog Circuits ${runId}` } }),
    ]);
    cseCourseId = courses[0]!.id;
    eeeCourseId = courses[1]!.id;

    const email = `catalog-admin-${runId}@test.local`;
    const user = await prisma.user.create({
      data: { name: "Catalog Admin", email, passwordHash: await hashPassword(password), type: "PLATFORM_ADMIN", emailVerifiedAt: new Date() },
    });
    await prisma.userRole.create({ data: { userId: user.id, role: "PLATFORM_ADMIN", scope: "PLATFORM" } });
    const login = await api().post("/api/v1/auth/login").send({ email, password });
    expect(login.status).toBe(200);
    admin = { userId: user.id, cookie: cookieFrom(login.headers["set-cookie"]) };

    crA = await signUpStudent("CR-A", cseSessionId, cseId, collegeAId);
    crB = await signUpStudent("CR-B", cseSessionId, cseId, collegeBId);
    crEee = await signUpStudent("CR-EEE", eeeSessionId, eeeId, collegeAId);
    student = await signUpStudent("Student", cseSessionId, cseId, collegeAId);
    await Promise.all([
      prisma.userRole.create({ data: { userId: crA.userId, role: "CR", scope: "DEPARTMENT_SESSION", collegeId: collegeAId, departmentId: cseId, sessionId: cseSessionId } }),
      prisma.userRole.create({ data: { userId: crB.userId, role: "CR", scope: "DEPARTMENT_SESSION", collegeId: collegeBId, departmentId: cseId, sessionId: cseSessionId } }),
      prisma.userRole.create({ data: { userId: crEee.userId, role: "CR", scope: "DEPARTMENT_SESSION", collegeId: collegeAId, departmentId: eeeId, sessionId: eeeSessionId } }),
    ]);
    teacher = await signUpTeacher("A", collegeAId, cseId);
    teacherB = await signUpTeacher("B", collegeBId, cseId);
    subAdminA = await signUpTeacher("SubAdminA", collegeAId, cseId);
    await prisma.userRole.create({
      data: { userId: subAdminA.userId, role: "SUB_ADMIN", scope: "COLLEGE", collegeId: collegeAId },
    });
  });

  it("returns the eight fixed semesters and limits semester edits to Platform Admin", async () => {
    expect((await api().get("/api/v1/semesters")).status).toBe(401);
    expect((await api().get("/api/v1/semesters").set("Cookie", student.cookie)).body.data).toHaveLength(8);
    expect((await api().post("/api/v1/semesters").set("Cookie", crA.cookie).send({ name: "New semester" })).status).toBe(403);
    expect((await api().patch(`/api/v1/semesters/${semester3Id}`).set("Cookie", crA.cookie).send({ name: "Changed" })).status).toBe(403);
    expect((await api().delete(`/api/v1/semesters/${semester3Id}`).set("Cookie", crA.cookie)).status).toBe(403);
    expect((await api().delete(`/api/v1/semesters/${semester3Id}`).set("Cookie", admin.cookie)).status).toBe(403);
    const renamed = await api().patch(`/api/v1/semesters/${semester4Id}`).set("Cookie", admin.cookie).send({ name: `Semester four ${runId}` });
    expect(renamed.status).toBe(200);
    expect(renamed.body.data.number).toBe(4);
    await prisma.semester.update({ where: { id: semester4Id }, data: { name: "Semester 4" } });
  });

  it("lets only Platform Admin add, rename, and remove catalog entries", async () => {
    const body = { semesterId: semester3Id, departmentId: cseId, courseId: cseCourseId };
    expect((await api().get("/api/v1/catalog").query(body)).status).toBe(401);
    expect((await api().post("/api/v1/catalog").set("Cookie", crA.cookie).send(body)).status).toBe(403);
    expect((await api().post("/api/v1/catalog").set("Cookie", teacher.cookie).send(body)).status).toBe(403);
    const added = await api().post("/api/v1/catalog").set("Cookie", admin.cookie).send(body);
    expect(added.status).toBe(201);
    entryId = String(added.body.data.id);
    expect((await api().post("/api/v1/catalog").set("Cookie", admin.cookie).send(body)).status).toBe(409);

    const list = await api().get("/api/v1/catalog").set("Cookie", crA.cookie).query({ semesterId: semester3Id, departmentId: cseId });
    expect(list.status).toBe(200);
    expect(list.body.data[0]).toMatchObject({ id: entryId, courseId: cseCourseId, teacherNames: [] });

    const renamed = await api().patch(`/api/v1/catalog/${entryId}`).set("Cookie", admin.cookie).send({ name: `Renamed Algorithms ${runId}` });
    expect(renamed.status).toBe(200);
    expect((await prisma.course.findUniqueOrThrow({ where: { id: cseCourseId } })).name).toBe(`Renamed Algorithms ${runId}`);

    const eeeEntry = await api().post("/api/v1/catalog").set("Cookie", admin.cookie).send({
      semesterId: semester3Id, departmentId: eeeId, courseId: eeeCourseId,
    });
    expect(eeeEntry.status).toBe(201);
    eeeEntryId = String(eeeEntry.body.data.id);
    expect((await api().delete(`/api/v1/catalog/${eeeEntryId}`).set("Cookie", admin.cookie)).status).toBe(200);

    const removable = await prisma.course.create({ data: { departmentId: cseId, name: `Unused ${runId}` } });
    const unusedEntry = await api().post("/api/v1/catalog").set("Cookie", admin.cookie).send({
      semesterId: semester4Id, departmentId: cseId, courseId: removable.id,
    });
    expect(unusedEntry.status).toBe(201);
    expect((await api().delete(`/api/v1/catalog/${unusedEntry.body.data.id}`).set("Cookie", admin.cookie)).status).toBe(200);

    const newCourseEntry = await api().post("/api/v1/catalog").set("Cookie", admin.cookie).send({
      semesterId: semester4Id, departmentId: cseId, newCourseName: `New catalog course ${runId}`,
    });
    expect(newCourseEntry.status).toBe(201);
    const newCourse = await prisma.course.findUniqueOrThrow({ where: { id: newCourseEntry.body.data.courseId } });
    expect(newCourse).toMatchObject({ departmentId: cseId, name: `New catalog course ${runId}` });
    expect((await api().delete(`/api/v1/catalog/${newCourseEntry.body.data.id}`).set("Cookie", admin.cookie)).status).toBe(200);

    const catalogAudit = await prisma.auditLog.findMany({
      where: { actorId: admin.userId, action: { startsWith: "CATALOG_ENTRY_" } },
      select: { action: true },
    });
    expect(catalogAudit.map((entry) => entry.action)).toEqual(expect.arrayContaining([
      "CATALOG_ENTRY_CREATED", "CATALOG_ENTRY_RENAMED", "CATALOG_ENTRY_REMOVED",
    ]));
  });

  it("lets teachers link only catalog entries in their departments and blocks removal with files", async () => {
    const body = { semesterId: semester3Id, departmentId: cseId, courseId: cseCourseId };
    expect((await api().get("/api/v1/teacher/courses")).status).toBe(401);
    expect((await api().post("/api/v1/teacher/courses").set("Cookie", teacher.cookie).send({ ...body, departmentId: eeeId })).status).toBe(403);
    const linked = await api().post("/api/v1/teacher/courses").set("Cookie", teacher.cookie).send(body);
    expect(linked.status).toBe(201);
    expect((await api().post("/api/v1/teacher/courses").set("Cookie", teacher.cookie).send(body)).status).toBe(409);
    const catalog = await api().get("/api/v1/catalog").set("Cookie", crA.cookie).query({ semesterId: semester3Id, departmentId: cseId });
    expect(catalog.body.data.find((entry: { id: string }) => entry.id === entryId).teacherNames).toEqual(["Catalog Teacher A"]);
    expect((await api().get("/api/v1/teacher/courses").set("Cookie", teacher.cookie)).body.data).toHaveLength(1);

    expect((await api().post("/api/v1/teacher/courses").set("Cookie", teacherB.cookie).send(body)).status).toBe(201);
    const collegeBCatalog = await api().get("/api/v1/catalog").set("Cookie", crB.cookie).query({ semesterId: semester3Id, departmentId: cseId });
    expect(collegeBCatalog.body.data.find((entry: { id: string }) => entry.id === entryId).teacherNames).toEqual(["Catalog Teacher B"]);
    expect((await api().delete(`/api/v1/teacher/courses/${entryId}`).set("Cookie", teacherB.cookie)).status).toBe(200);

    const file = await createResource({ uploaderId: teacher.userId, uploaderType: "TEACHER", collegeId: collegeAId, departmentId: cseId, courseId: cseCourseId, semesterCourseId: entryId });
    expect((await api().get("/api/v1/teacher/courses").set("Cookie", teacher.cookie)).body.data[0].fileCount).toBe(1);
    expect((await api().delete(`/api/v1/teacher/courses/${entryId}`).set("Cookie", teacher.cookie)).status).toBe(409);
    await prisma.resource.update({ where: { id: file.id }, data: { state: "DELETED" } });
    expect((await api().delete(`/api/v1/teacher/courses/${entryId}`).set("Cookie", teacher.cookie)).status).toBe(200);
  });

  it("scopes categories to a CR's college and department and protects non-empty categories", async () => {
    expect((await api().post(`/api/v1/catalog/${entryId}/categories`).send({ name: "Student notes" })).status).toBe(401);
    expect((await api().post(`/api/v1/catalog/${entryId}/categories`).set("Cookie", student.cookie).send({ name: "Student notes" })).status).toBe(403);
    const collegeBCategory = await api().post(`/api/v1/catalog/${entryId}/categories`).set("Cookie", crB.cookie).send({ name: "Student notes" });
    expect(collegeBCategory.status).toBe(201);
    expect((await api().post(`/api/v1/catalog/${entryId}/categories`).set("Cookie", crEee.cookie).send({ name: "Student notes" })).status).toBe(403);
    expect((await api().post(`/api/v1/catalog/${entryId}/categories`).set("Cookie", crA.cookie).send({ name: "Sir's slides" })).status).toBe(400);
    const created = await api().post(`/api/v1/catalog/${entryId}/categories`).set("Cookie", crA.cookie).send({ name: "Student notes" });
    expect(created.status).toBe(201);
    const categoryId = String(created.body.data.id);
    expect((await api().patch(`/api/v1/catalog/${entryId}/categories/${categoryId}`).set("Cookie", crB.cookie).send({ name: "Changed" })).status).toBe(403);

    const file = await createResource({
      uploaderId: student.userId, uploaderType: "STUDENT", collegeId: collegeAId, departmentId: cseId,
      courseId: cseCourseId, semesterCourseId: entryId, categoryId, sessionId: cseSessionId,
    });
    const blocked = await api().delete(`/api/v1/catalog/${entryId}/categories/${categoryId}`).set("Cookie", crA.cookie);
    expect(blocked.status).toBe(409);
    expect(blocked.body.message).toBe("Only an empty category can be removed. Delete its files first.");
    // Server-side enforcement: Sub-Admin and Platform Admin cannot delete a CR category with files either
    expect((await api().delete(`/api/v1/catalog/${entryId}/categories/${categoryId}`).set("Cookie", subAdminA.cookie)).status).toBe(403);
    expect((await api().delete(`/api/v1/catalog/${entryId}/categories/${categoryId}`).set("Cookie", admin.cookie)).status).toBe(403);
    expect((await api().patch(`/api/v1/catalog/${entryId}/categories/${categoryId}`).set("Cookie", crA.cookie).send({ name: "Class notes" })).status).toBe(200);
    await prisma.resource.update({ where: { id: file.id }, data: { state: "DELETED" } });
    expect((await api().delete(`/api/v1/catalog/${entryId}/categories/${categoryId}`).set("Cookie", crA.cookie)).status).toBe(200);
  });

  it("refuses catalog removal while live files remain and preserves the course itself", async () => {
    const entry = await prisma.semesterCourse.upsert({
      where: { unique_semester_course: { semesterId: semester4Id, courseId: cseCourseId } },
      update: {},
      create: { semesterId: semester4Id, courseId: cseCourseId },
    });
    const [file, link, category] = await Promise.all([
      createResource({ uploaderId: student.userId, uploaderType: "STUDENT", collegeId: collegeAId, departmentId: cseId, courseId: cseCourseId, semesterCourseId: entry.id, sessionId: cseSessionId }),
      prisma.semesterCourseTeacher.create({ data: { semesterCourseId: entry.id, teacherProfileId: teacher.profileId } }),
      prisma.category.create({ data: { semesterCourseId: entry.id, collegeId: collegeAId, name: `Cleanup category ${runId}`, createdById: crA.userId } }),
    ]);
    const blocked = await api().delete(`/api/v1/catalog/${entry.id}`).set("Cookie", admin.cookie);
    expect(blocked.status).toBe(409);
    expect(blocked.body.message).toBe("Empty this course first (delete its files)");
    // Server-side enforcement: CR and Sub-Admin cannot delete a catalog entry with files either
    expect((await api().delete(`/api/v1/catalog/${entry.id}`).set("Cookie", crA.cookie)).status).toBe(403);
    expect((await api().delete(`/api/v1/catalog/${entry.id}`).set("Cookie", subAdminA.cookie)).status).toBe(403);
    await prisma.resource.update({ where: { id: file.id }, data: { state: "DELETED" } });
    expect((await api().delete(`/api/v1/catalog/${entry.id}`).set("Cookie", admin.cookie)).status).toBe(200);
    expect(await prisma.course.findUnique({ where: { id: cseCourseId } })).not.toBeNull();
    expect(await prisma.semesterCourseTeacher.findUnique({ where: { id: link.id } })).toBeNull();
    expect(await prisma.category.findUnique({ where: { id: category.id } })).toBeNull();
  });

  it("scopes fileCount and teacherLinks per caller across two colleges without breaking admin delete guards", async () => {
    const entry = await prisma.semesterCourse.upsert({
      where: { unique_semester_course: { semesterId: semester4Id, courseId: cseCourseId } },
      update: {},
      create: { semesterId: semester4Id, courseId: cseCourseId },
    });

    const createApprovedResource = async (input: {
      uploaderId: string;
      uploaderType: "STUDENT" | "TEACHER";
      collegeId: string;
      audience: "COLLEGE" | "PLATFORM" | "PRIVATE";
      state?: "APPROVED" | "PENDING" | "DELETED";
      withSuperseded?: boolean;
    }) => {
      const resource = await prisma.resource.create({
        data: {
          uploaderId: input.uploaderId,
          uploaderType: input.uploaderType,
          collegeId: input.collegeId,
          departmentId: cseId,
          sessionId: input.uploaderType === "STUDENT" ? cseSessionId : null,
          courseId: cseCourseId,
          semesterCourseId: entry.id,
          title: `Vis ${input.audience} ${input.state ?? "APPROVED"} ${runId}`,
          resourceType: "NOTES",
          audience: input.audience,
          state: input.state ?? "APPROVED",
        },
      });
      if (input.withSuperseded) {
        await prisma.resourceVersion.create({
          data: {
            resourceId: resource.id,
            versionNo: 1,
            externalUrl: "https://example.com/old",
            state: "SUPERSEDED",
            uploadedById: input.uploaderId,
          },
        });
      }
      const current = await prisma.resourceVersion.create({
        data: {
          resourceId: resource.id,
          versionNo: input.withSuperseded ? 2 : 1,
          externalUrl: "https://example.com/current",
          state: input.state === "PENDING" ? "PENDING" : "APPROVED",
          uploadedById: input.uploaderId,
        },
      });
      await prisma.resource.update({ where: { id: resource.id }, data: { currentVersionId: current.id } });
      return resource;
    };

    const studentB = await signUpStudent("VisB", cseSessionId, cseId, collegeBId);
    const created = await Promise.all([
      createApprovedResource({ uploaderId: student.userId, uploaderType: "STUDENT", collegeId: collegeAId, audience: "COLLEGE", withSuperseded: true }),
      createApprovedResource({ uploaderId: studentB.userId, uploaderType: "STUDENT", collegeId: collegeBId, audience: "COLLEGE" }),
      createApprovedResource({ uploaderId: teacher.userId, uploaderType: "TEACHER", collegeId: collegeAId, audience: "PRIVATE" }),
      createApprovedResource({ uploaderId: teacherB.userId, uploaderType: "TEACHER", collegeId: collegeBId, audience: "PRIVATE" }),
      createApprovedResource({ uploaderId: student.userId, uploaderType: "STUDENT", collegeId: collegeAId, audience: "COLLEGE", state: "PENDING" }),
      createApprovedResource({ uploaderId: student.userId, uploaderType: "STUDENT", collegeId: collegeAId, audience: "COLLEGE", state: "DELETED" }),
      createApprovedResource({ uploaderId: teacher.userId, uploaderType: "TEACHER", collegeId: collegeAId, audience: "PLATFORM" }),
    ]);

    try {
      const semA = await api().get(`/api/v1/semesters/${semester4Id}`).set("Cookie", student.cookie);
      const semB = await api().get(`/api/v1/semesters/${semester4Id}`).set("Cookie", studentB.cookie);
      const semTeacherA = await api().get(`/api/v1/semesters/${semester4Id}`).set("Cookie", teacher.cookie);
      const catA = await api().get("/api/v1/catalog").set("Cookie", student.cookie).query({ semesterId: semester4Id, departmentId: cseId });
      const catAdmin = await api().get("/api/v1/catalog").set("Cookie", admin.cookie).query({ semesterId: semester4Id, departmentId: cseId });

      const findCourse = (res: { body: { data: { courses?: { id: string; fileCount: number }[] } } }) =>
        res.body.data.courses?.find((c) => c.id === entry.id)?.fileCount;
      const findCatalog = (res: { body: { data: { id: string; fileCount: number }[] } }) =>
        res.body.data.find((c) => c.id === entry.id)?.fileCount;

      // College A student sees own APPROVED COLLEGE (1, not 2 despite superseded v1) + PLATFORM (1) = 2
      expect(findCourse(semA)).toBe(2);
      expect(findCatalog(catA)).toBe(2);
      // College B student sees own APPROVED COLLEGE (1) + PLATFORM (1) = 2
      expect(findCourse(semB)).toBe(2);
      // Teacher A sees own PRIVATE (1) + PLATFORM (1) = 2 (never Teacher B PRIVATE or College A/B student files)
      expect(findCourse(semTeacherA)).toBe(2);
      // Platform Admin keeps non-deleted total (6) in /catalog so Remove guard matches backend delete check
      expect(findCatalog(catAdmin)).toBe(6);
    } finally {
      await prisma.resource.updateMany({ where: { id: { in: created.map((r) => r.id) } }, data: { currentVersionId: null } });
      await prisma.resourceVersion.deleteMany({ where: { resourceId: { in: created.map((r) => r.id) } } });
      await prisma.resource.deleteMany({ where: { id: { in: created.map((r) => r.id) } } });
    }
  });
});