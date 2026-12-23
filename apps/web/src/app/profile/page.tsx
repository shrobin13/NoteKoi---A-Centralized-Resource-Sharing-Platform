"use client";

import Link from "next/link";
import { useTheme } from "next-themes";
import { RequireAuth } from "@/components/auth-guard";
import { useMe } from "@/features/auth/hooks/use-auth";

function ProfileContent() {
  const { data: user } = useMe();
  const { theme, setTheme } = useTheme();
  if (!user) return null;

  const profile = user.profile;
  const details = profile?.kind === "student" ? [
    ["College", profile.college.name],
    ["Department", profile.department.name],
    ["Session", profile.session.name],
    ["Registration number", profile.regNo],
  ] : profile?.kind === "teacher" ? [
    ["College", profile.college.name],
    ["Departments", profile.departments.map((department) => department.name).join(", ") || "None assigned"],
  ] : [];

  return (
    <div className="mx-auto flex max-w-3xl flex-col gap-6">
      <div>
        <h1 className="text-2xl font-semibold">Profile and settings</h1>
        <p className="text-sm text-muted-foreground">Your account details and display preference.</p>
      </div>
      <section className="rounded-xl border bg-card p-5" aria-labelledby="account-heading">
        <h2 id="account-heading" className="mb-4 text-lg font-semibold">Account</h2>
        <dl className="grid gap-4 sm:grid-cols-2">
          {([
            ["Name", user.name],
            ["Email", user.email],
            ["Account status", user.accountStatus],
            ["Email verification", user.emailVerifiedAt ? "Verified" : "Not verified"],
          ] as const).map(([label, value]) => (
            <div key={label}><dt className="text-sm text-muted-foreground">{label}</dt><dd className="font-medium">{value}</dd></div>
          ))}
          {details.map(([label, value]) => <div key={label}><dt className="text-sm text-muted-foreground">{label}</dt><dd className="font-medium">{value}</dd></div>)}
          {profile ? <div><dt className="text-sm text-muted-foreground">Profile verification</dt><dd className="font-medium">{profile.verificationStatus.replaceAll("_", " ")}</dd></div> : null}
          {user.roles.length > 0 ? <div><dt className="text-sm text-muted-foreground">Roles</dt><dd className="font-medium">{user.roles.map((role) => role.role.replaceAll("_", " ")).join(", ")}</dd></div> : null}
        </dl>
      </section>
      <section className="rounded-xl border bg-card p-5" aria-labelledby="appearance-heading">
        <h2 id="appearance-heading" className="mb-2 text-lg font-semibold">Appearance</h2>
        <label htmlFor="theme-select" className="mb-2 block text-sm text-muted-foreground">Color theme</label>
        <select id="theme-select" className="min-h-12 rounded-md border bg-background px-3" value={theme ?? "system"} onChange={(event) => setTheme(event.target.value)}>
          <option value="system">Use device setting</option>
          <option value="light">Light</option>
          <option value="dark">Dark</option>
        </select>
      </section>
      <Link href="/help" className="text-sm font-medium text-primary underline underline-offset-4">Get help using NoteKoi</Link>
    </div>
  );
}

export default function ProfilePage() {
  return <RequireAuth><ProfileContent /></RequireAuth>;
}
