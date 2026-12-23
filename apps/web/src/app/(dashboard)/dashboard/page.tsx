"use client";

import Link from "next/link";
import { Bell, BookOpen, Building2, ClipboardCheck, FileText, LayoutGrid, Plus, Upload, UserRound, Users } from "lucide-react";
import { RequireAuth } from "@/components/auth-guard";
import { useMe } from "@/features/auth/hooks/use-auth";
import { useOpenEscalationTotal, usePendingReportTotal } from "@/features/governance/hooks";
import { useTeacherVerifications } from "@/features/users/hooks";

function DashboardContent() {
  const me = useMe();
  const user = me.data;
  if (!user) return null;

  const profile = user.profile;
  const college = profile?.kind === "student" ? profile.college.name : profile?.kind === "teacher" ? profile.college.name : "";
  const department = profile?.kind === "student" ? profile.department.name : profile?.kind === "teacher" ? profile.departments.map((item) => item.name).join(", ") : "";
  const session = profile?.kind === "student" ? profile.session.name : "";
  const roleLabel = user.roles.some((role) => role.role === "CR" || role.role === "CO_CR") ? "CR" : user.type === "STUDENT" ? "Student" : user.type === "TEACHER" ? "Teacher" : "Admin";

  if (user.roles.some((role) => role.role === "PLATFORM_ADMIN")) {
    const adminShortcuts = [
      { href: "/admin/colleges", title: "Colleges", description: "Create and manage colleges.", icon: Building2 },
      { href: "/admin/departments", title: "Departments", description: "Manage global departments and sessions.", icon: LayoutGrid },
      { href: "/admin/courses", title: "Courses", description: "Maintain the semester course catalog.", icon: BookOpen },
      { href: "/admin/sub-admins", title: "Sub Admins", description: "Appoint administrators for each college.", icon: UserRound },
      { href: "/admin/audit-log", title: "Audit log", description: "Review privileged changes.", icon: ClipboardCheck },
      { href: "/profile", title: "Profile and settings", description: "View your profile and display preferences.", icon: UserRound },
    ] as const;
    return <div className="dashboard-page">
      <section className="welcome-card">
        <h1>Welcome back, {user.name}</h1>
        <p>Manage colleges, academic catalogs and administrator access across NoteKoi.</p>
        <div className="badge-row"><span className="role-chip">Platform Admin</span></div>
      </section>
      <h2 className="shortcuts-title">Shortcuts</h2>
      <div className="shortcuts-grid">{adminShortcuts.map(({ href, title, description, icon: Icon }) => <Link href={href} key={title} className="shortcut-card"><span className="shortcut-icon"><Icon /></span><strong>{title}</strong><span className="shortcut-description">{description}</span></Link>)}</div>
    </div>;
  }

  if (user.roles.some((role) => role.role === "SUB_ADMIN") && profile?.kind === "teacher") {
    return <SubAdminDashboard name={user.name} college={profile.college.name} />;
  }

  const shortcuts = [
    { href: "/semesters", title: "Semesters", description: "Open the notes for each semester, course and teacher.", icon: LayoutGrid },
    { href: "/colleges", title: "Other departments and colleges", description: "Browse what other departments and colleges share.", icon: Building2 },
    { href: "/my-uploads", title: "My uploads", description: "See what is approved, in review or rejected.", icon: Upload },
    { href: "/upload", title: "Upload a file", description: "Add notes to a semester and course.", icon: Plus },
    { href: "/notifications", title: "Notifications", description: "Review results, shares and replies in one place.", icon: Bell },
    { href: "/profile", title: "Profile and settings", description: "Your details, verification and display preferences.", icon: UserRound },
  ] as const;

  if (user.type === "TEACHER" && profile?.kind === "teacher") {
    const teacherShortcuts = [
      { href: "/my-files", title: "My files", description: "Manage your course files and batch permissions.", icon: LayoutGrid },
      { href: "/published", title: "Published", description: "Review files shared with batches or everyone.", icon: Building2 },
      { href: "/platform-files", title: "Platform files", description: "Browse teacher files shared across NoteKoi.", icon: Upload },
      { href: "/my-files", title: "Upload a file", description: "Add a resource to one of your courses.", icon: Plus },
      { href: "/notifications", title: "Notifications", description: "Review your latest updates.", icon: Bell },
      { href: "/profile", title: "Profile and settings", description: "View your profile and display preferences.", icon: UserRound },
    ] as const;
    return <div className="dashboard-page">
      <section className="welcome-card">
        <h1>Welcome back, {user.name}</h1>
        <p>Your teaching resources, ready to share with the right classes.</p>
        <div className="badge-row"><span className="neutral-chip">{profile.college.name}</span>{profile.departments.map((item) => <span className="neutral-chip" key={item.id}>{item.name}</span>)}<span className="role-chip">Teacher</span></div>
      </section>
      <h2 className="shortcuts-title">Shortcuts</h2>
      <div className="shortcuts-grid">{teacherShortcuts.map(({ href, title, description, icon: Icon }) => <Link href={href} key={title} className="shortcut-card"><span className="shortcut-icon"><Icon /></span><strong>{title}</strong><span className="shortcut-description">{description}</span></Link>)}</div>
    </div>;
  }

  return (
    <div className="dashboard-page">
      <section className="welcome-card">
        <h1>Welcome back, {user.name}</h1>
        <p>NoteKoi keeps your class notes organised by semester and course. Files you upload are checked by your CR before your batch can see them.</p>
        <div className="badge-row">
          {college ? <span className="neutral-chip">{college}</span> : null}
          {department ? <span className="neutral-chip">{department}</span> : null}
          {session ? <span className="neutral-chip">{session}</span> : null}
          <span className="role-chip">{roleLabel}</span>
        </div>
      </section>

      <h2 className="shortcuts-title">Shortcuts</h2>
      <div className="shortcuts-grid">
        {shortcuts.map(({ href, title, description, icon: Icon }) => (
          <Link href={href} key={title} className="shortcut-card">
            <span className="shortcut-icon"><Icon /></span>
            <strong>{title}</strong>
            <span className="shortcut-description">{description}</span>
          </Link>
        ))}
      </div>
    </div>
  );
}

function SubAdminDashboard({ name, college }: { name: string; college: string }) {
  const teachers = useTeacherVerifications({ status: "PENDING_VERIFICATION", limit: 100 });
  const reports = usePendingReportTotal();
  const escalations = useOpenEscalationTotal();
  const pendingCount = reports.data !== undefined && escalations.data !== undefined ? reports.data + escalations.data : undefined;
  const shortcuts = [
    { href: "/teachers", title: "Teachers", description: "Verify teacher registrations.", icon: Users, count: teachers.data?.length },
    { href: "/cr-co-cr", title: "CR and Co-CR", description: "Manage representatives for each batch.", icon: ClipboardCheck, count: undefined },
    { href: "/reports", title: "Reports", description: "Review reports and escalations.", icon: FileText, count: pendingCount },
    { href: "/platform-files", title: "Platform files", description: "Browse files shared with everyone.", icon: LayoutGrid, count: undefined },
    { href: "/notifications", title: "Notifications", description: "Review your latest updates.", icon: Bell, count: undefined },
    { href: "/profile", title: "Profile and settings", description: "View your profile and display preferences.", icon: UserRound, count: undefined },
  ] as const;

  return <div className="dashboard-page">
    <section className="welcome-card">
      <h1>Welcome back, {name}</h1>
      <p>Keep teacher registrations, batch representatives and shared resources moving.</p>
      <div className="badge-row"><span className="neutral-chip">{college}</span><span className="role-chip">Sub Admin</span></div>
    </section>
    <h2 className="shortcuts-title">Shortcuts</h2>
    <div className="shortcuts-grid">{shortcuts.map(({ href, title, description, icon: Icon, count }) => <Link href={href} key={title} className="shortcut-card"><span className="shortcut-icon"><Icon /></span>{count && count > 0 ? <span className="shortcut-count" aria-label={`${count} pending`}>{count}</span> : null}<strong>{title}</strong><span className="shortcut-description">{description}</span></Link>)}</div>
  </div>;
}

export default function DashboardPage() {
  return (
    <RequireAuth>
      <DashboardContent />
    </RequireAuth>
  );
}
