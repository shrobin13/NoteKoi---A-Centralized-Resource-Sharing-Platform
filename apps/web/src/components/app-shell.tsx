"use client";

import { useTheme } from "next-themes";
import {
  Bell,
  Building2,
  BookOpen,
  ClipboardCheck,
  ChevronDown,
  CircleHelp,
  Home,
  LayoutGrid,
  LogOut,
  Menu,
  Moon,
  Search,
  Globe2,
  Settings,
  Sun,
  Upload,
  UserRound,
  X,
} from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { useLogout, useMe } from "@/features/auth/hooks/use-auth";
import { useMarkAllNotificationsRead, useNotifications, useUnreadNotificationCount } from "@/features/notifications/hooks";
import { cn } from "@/lib/utils";
import { useFixedSemesters } from "@/features/academic/hooks";

const AUTH_ROUTES = ["/login", "/register", "/verify-email", "/forgot-password", "/reset-password"];

function initials(name: string) {
  return name.trim().charAt(0).toUpperCase() || "U";
}

export function AppShell({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const queryClient = useQueryClient();
  const me = useMe();
  const semesters = useFixedSemesters(Boolean(me.data));
  const unread = useUnreadNotificationCount(Boolean(me.data));
  const notifications = useNotifications(1, false, Boolean(me.data));
  const markAll = useMarkAllNotificationsRead();
  const logout = useLogout();
  const { resolvedTheme, setTheme } = useTheme();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const [themeReady, setThemeReady] = useState(false);
  const [search, setSearch] = useState("");

  useEffect(() => setThemeReady(true), []);

  const isAuthPage = AUTH_ROUTES.some((route) => pathname === route);
  if (isAuthPage) return <>{children}</>;

  const user = me.data;
  const profile = user?.profile;
  const isPlatformAdmin = user?.roles.some((role) => role.role === "PLATFORM_ADMIN") ?? false;
  const isSubAdmin = user?.roles.some((role) => role.role === "SUB_ADMIN") ?? false;
  const department = profile?.kind === "student" ? profile.department.name : profile?.kind === "teacher" ? profile.departments.map((item) => item.name).join(", ") : "";
  const session = profile?.kind === "student" ? profile.session.name : "";
  const sessionLabel = session.startsWith(`${department}, `)
    ? session.slice(department.length + 2)
    : session.startsWith(`${department} `)
      ? session.slice(department.length + 1)
      : session;
  const isCr = user?.roles.some((role) => role.role === "CR" || role.role === "CO_CR") ?? false;
  const profileCaption = isPlatformAdmin ? "Platform Admin" : [department, sessionLabel].filter(Boolean).join(", ");
  const mobileTitle = pathname === "/profile" ? "Profile" : pathname === "/help" ? "Help" : pathname === "/search" ? "Search" : isPlatformAdmin
    ? pathname === "/dashboard" ? "Dashboard" : pathname.startsWith("/admin/colleges") ? "Colleges" : pathname.startsWith("/admin/sessions") ? "Sessions" : pathname.startsWith("/admin/departments") ? "Departments" : pathname.startsWith("/admin/courses") ? "Courses" : pathname.startsWith("/admin/sub-admins") ? "Sub Admins" : pathname.startsWith("/admin/audit-log") ? "Audit log" : pathname.startsWith("/admin/governance") ? "Governance" : "Dashboard"
    : isSubAdmin ? pathname === "/dashboard" ? "Dashboard" : pathname === "/teachers" ? "Teachers" : pathname === "/cr-co-cr" ? "CR and Co-CR" : pathname === "/reports" ? "Reports" : pathname === "/platform-files" ? "Platform files" : pathname === "/my-files" ? "My files" : pathname === "/published" ? "Published" : "NoteKoi"
    : pathname === "/dashboard" ? "Dashboard" : pathname === "/my-files" ? "My files" : pathname === "/published" ? "Published" : pathname === "/platform-files" ? "Platform files" : pathname === "/students" ? "Students" : pathname === "/review-queue" ? "Review queue" : pathname.startsWith("/courses") || pathname.startsWith("/semesters") ? "Semesters" : "NoteKoi";
  const onLogout = async () => {
    try {
      await logout.mutateAsync();
      await queryClient.invalidateQueries();
      toast.success("Signed out");
      router.push("/login");
    } catch {
      toast.error("Could not sign out. Please try again.");
    }
  };

  const sidebar = (
    <div className="flex h-full flex-col px-3 py-4">
      <Link href={user ? "/dashboard" : "/"} className="flex h-[44px] items-center gap-2 px-3 pb-4" aria-label="NoteKoi home">
        <span className="grid size-7 place-items-center rounded-lg bg-primary text-[14px] font-bold text-primary-foreground">N</span>
        <span className="text-[18px] font-bold leading-none">NoteKoi</span>
      </Link>

      <nav className="flex min-h-0 flex-1 flex-col gap-1 overflow-y-auto" aria-label="Main navigation" onClick={() => setDrawerOpen(false)}>
        {!user ? <>
          <Link href="/" className={cn("shell-nav-item", pathname === "/" && "active")}><Home /><span>Home</span></Link>
          <Link href="/search" className={cn("shell-nav-item", pathname === "/search" && "active")}><Search /><span>Search resources</span></Link>
          <Link href="/login" className="shell-nav-item"><UserRound /><span>Sign in</span></Link>
        </> : isPlatformAdmin ? <>
          <Link href="/dashboard" className={cn("shell-nav-item", pathname === "/dashboard" && "active")}><Home /><span>Dashboard</span></Link>
          <Link href="/admin/colleges" className={cn("shell-nav-item", pathname.startsWith("/admin/colleges") && "active")}><Building2 /><span>Colleges</span></Link>
          <Link href="/admin/departments" className={cn("shell-nav-item", pathname.startsWith("/admin/departments") && "active")}><LayoutGrid /><span>Departments</span></Link>
          <Link href="/admin/sessions" className={cn("shell-nav-item", pathname === "/admin/sessions" && "active")}><LayoutGrid /><span>Sessions</span></Link>
          <Link href="/admin/courses" className={cn("shell-nav-item", pathname.startsWith("/admin/courses") && "active")}><BookOpen /><span>Courses</span></Link>
          <Link href="/admin/sub-admins" className={cn("shell-nav-item", pathname.startsWith("/admin/sub-admins") && "active")}><UserRound /><span>Sub Admins</span></Link>
          <Link href="/admin/audit-log" className={cn("shell-nav-item", pathname.startsWith("/admin/audit-log") && "active")}><ClipboardCheck /><span>Audit log</span></Link>
          <Link href="/admin/governance" className={cn("shell-nav-item", pathname === "/admin/governance" && "active")}><ClipboardCheck /><span>Governance</span></Link>
        </> : isSubAdmin ? <>
          <Link href="/dashboard" className={cn("shell-nav-item", pathname === "/dashboard" && "active")}><Home /><span>Dashboard</span></Link>
          <Link href="/teachers" className={cn("shell-nav-item", pathname === "/teachers" && "active")}><UserRound /><span>Teachers</span></Link>
          <Link href="/cr-co-cr" className={cn("shell-nav-item", pathname === "/cr-co-cr" && "active")}><ClipboardCheck /><span>CR and Co-CR</span></Link>
          <Link href="/reports" className={cn("shell-nav-item", pathname === "/reports" && "active")}><ClipboardCheck /><span>Reports</span></Link>
          <Link href="/admin/verifications" className={cn("shell-nav-item", pathname === "/admin/verifications" && "active")}><ClipboardCheck /><span>Verifications</span></Link>
          <Link href="/admin/roles" className={cn("shell-nav-item", pathname === "/admin/roles" && "active")}><UserRound /><span>Roles</span></Link>
          <Link href="/admin/moderation" className={cn("shell-nav-item", pathname === "/admin/moderation" && "active")}><ClipboardCheck /><span>Moderation</span></Link>
          <Link href="/admin/governance" className={cn("shell-nav-item", pathname === "/admin/governance" && "active")}><ClipboardCheck /><span>Governance</span></Link>
          <Link href="/platform-files" className={cn("shell-nav-item", pathname === "/platform-files" && "active")}><Globe2 /><span>Platform files</span></Link>
          <div className="shell-nav-group">Teaching</div>
          <Link href="/my-files" className={cn("shell-nav-item", pathname === "/my-files" && "active")}><Upload /> <span>My files</span></Link>
          <Link href="/published" className={cn("shell-nav-item", pathname === "/published" && "active")}><BookOpen /> <span>Published</span></Link>
        </> : user?.type === "TEACHER" ? <>
          <Link href="/dashboard" className={cn("shell-nav-item", pathname === "/dashboard" && "active")}><Home /> <span>Dashboard</span></Link>
          <Link href="/my-files" className={cn("shell-nav-item", pathname === "/my-files" && "active")}><Upload /> <span>My files</span></Link>
          <Link href={semesters.data?.[0] ? `/semesters/${semesters.data[0].id}` : "/semesters"} className={cn("shell-nav-item", pathname.startsWith("/semesters") && "active")}><LayoutGrid /> <span>Semesters</span><ChevronDown className="ml-auto" /></Link>
          {semesters.data?.map((semester) => <Link key={semester.id} href={`/semesters/${semester.id}`} className={cn("semester-link", pathname === `/semesters/${semester.id}` && "active")}>{semester.name}</Link>)}
          <Link href="/published" className={cn("shell-nav-item", pathname === "/published" && "active")}><BookOpen /> <span>Published</span></Link>
          <Link href="/platform-files" className={cn("shell-nav-item", pathname === "/platform-files" && "active")}><Globe2 /> <span>Platform files</span></Link>
        </> : <>
        <Link href="/dashboard" className={cn("shell-nav-item", pathname === "/dashboard" && "active")}>
          <Home /> <span>Dashboard</span>
        </Link>
        <Link href={semesters.data?.[0] ? `/semesters/${semesters.data[0].id}` : "/semesters"} className={cn("shell-nav-item", pathname.startsWith("/semesters") && "active")}>
          <LayoutGrid /> <span>Semesters</span><ChevronDown className="ml-auto" />
        </Link>
        {semesters.data?.map((semester) => <Link key={semester.id} href={`/semesters/${semester.id}`} className={cn("semester-link", pathname === `/semesters/${semester.id}` && "active")}>{semester.name}</Link>)}
        <Link href="/colleges" className={cn("shell-nav-item", pathname.startsWith("/colleges") && "active")}>
          <Building2 /> <span>Other departments and colleges</span>
        </Link>
        <Link href="/my-uploads" className={cn("shell-nav-item", pathname === "/my-uploads" && "active")}>
          <Upload /> <span>My uploads</span>
        </Link>
        {user?.type === "STUDENT" ? <Link href="/students" className={cn("shell-nav-item", pathname === "/students" && "active")}>
          <UserRound /> <span>Students</span>
        </Link> : null}
        {isCr ? <Link href="/review-queue" className={cn("shell-nav-item", pathname === "/review-queue" && "active")}>
          <ClipboardCheck /> <span>Review queue</span>
        </Link> : null}
        {isCr ? <>
          <Link href="/admin/verifications" className={cn("shell-nav-item", pathname === "/admin/verifications" && "active")}><ClipboardCheck /><span>Verifications</span></Link>
          <Link href="/admin/moderation" className={cn("shell-nav-item", pathname === "/admin/moderation" && "active")}><ClipboardCheck /><span>Moderation</span></Link>
          <Link href="/admin/governance" className={cn("shell-nav-item", pathname === "/admin/governance" && "active")}><ClipboardCheck /><span>Governance</span></Link>
        </> : null}
        </>}
      </nav>

      {user ? (
        <div className="relative border-t border-border pt-3">
          {profileOpen ? (
            <div className="profile-popup">
              <Link href="/profile" onClick={() => { setProfileOpen(false); setDrawerOpen(false); }}>Profile and settings</Link>
              <Link href="/help" onClick={() => { setProfileOpen(false); setDrawerOpen(false); }}>Help</Link>
              <div className="my-1 border-t border-border" />
              <button type="button" className="text-destructive" onClick={() => void onLogout()}>Log out</button>
            </div>
          ) : null}
          <button type="button" className="profile-row" onClick={() => setProfileOpen((value) => !value)}>
            <span className="profile-avatar">{initials(user.name)}</span>
            <span className="min-w-0 flex-1 text-left">
              <span className="block truncate text-[13px] font-bold">{user.name}</span>
              <span className="block truncate text-[12px] text-muted-foreground">{profileCaption}</span>
            </span>
            <ChevronDown className="size-4 shrink-0" />
          </button>
        </div>
      ) : null}
    </div>
  );

  return (
    <div className="app-shell">
      <aside className="app-sidebar">{sidebar}</aside>

      {drawerOpen ? (
        <div className="mobile-drawer" role="dialog" aria-modal="true">
          <button type="button" aria-label="Close menu" className="drawer-backdrop" onClick={() => setDrawerOpen(false)} />
          <aside className="drawer-panel">
            {sidebar}
            <button type="button" className="drawer-close" aria-label="Close menu" onClick={() => setDrawerOpen(false)}><X /></button>
          </aside>
        </div>
      ) : null}

      <header className="app-topbar">
        <button type="button" className="mobile-menu-button" aria-label="Open menu" onClick={() => setDrawerOpen(true)}><Menu /></button>
        <form className="relative min-w-0 flex-1" role="search" onSubmit={(event) => {
          event.preventDefault();
          const query = search.trim();
          if (query) router.push(`/search?q=${encodeURIComponent(query)}`);
        }}>
          <Search className="global-search-icon" />
          <input className="global-search" aria-label="Search resources" placeholder="Search resources" value={search} onChange={(event) => setSearch(event.target.value)} />
        </form>
        <span className="topbar-spacer" />
        <button type="button" className="topbar-icon-button" aria-label="Toggle dark mode" onClick={() => setTheme(resolvedTheme === "dark" ? "light" : "dark")}>
          {themeReady && resolvedTheme === "dark" ? <Sun /> : <Moon />}
        </button>
        <div className="relative">
          <button type="button" className="topbar-icon-button" aria-label="Notifications" onClick={() => setNotificationsOpen((value) => !value)}>
            <Bell />
            {(unread.data ?? 0) > 0 ? <span className="notification-dot" /> : null}
          </button>
          {notificationsOpen ? (
            <div className="bell-panel">
              <div className="bell-header"><strong>Notifications</strong><button type="button" onClick={() => markAll.mutate()} disabled={!unread.data}>Mark all as read</button></div>
              <div className="notification-strip">UNREAD</div>
              {(notifications.data?.items.filter((item) => !item.readAt) ?? []).map((item) => (
                <Link href={item.payload.resourceId ? `/resources/${item.payload.resourceId}` : "/notifications"} key={item.id} className="notification-item unread" onClick={() => setNotificationsOpen(false)}>
                  <strong>{item.type.includes("APPROVED") ? "Approved" : item.type.includes("REJECTED") ? "Rejected" : "Shared"}</strong>
                  <span>{item.payload.resourceTitle ?? item.payload.reason ?? "Resource update"}</span>
                  <small>{new Date(item.createdAt).toLocaleString()}</small>
                </Link>
              ))}
              <div className="notification-strip">READ</div>
              {(notifications.data?.items.filter((item) => item.readAt) ?? []).map((item) => (
                <Link href={item.payload.resourceId ? `/resources/${item.payload.resourceId}` : "/notifications"} key={item.id} className="notification-item" onClick={() => setNotificationsOpen(false)}>
                  <strong>{item.type.includes("APPROVED") ? "Approved" : item.type.includes("REJECTED") ? "Rejected" : "Shared"}</strong>
                  <span>{item.payload.resourceTitle ?? item.payload.reason ?? "Resource update"}</span>
                  <small>{new Date(item.createdAt).toLocaleString()}</small>
                </Link>
              ))}
              <Link href="/notifications" className="notification-item" onClick={() => setNotificationsOpen(false)}>View all notifications</Link>
            </div>
          ) : null}
        </div>
        <div className="mobile-page-title">{mobileTitle}</div>
      </header>

      <main className="app-main"><div className="app-content">{children}</div></main>

      <nav className="mobile-tabs" aria-label="Mobile navigation">
        {!user ? <>
          <Link href="/" className={pathname === "/" ? "active" : ""}><Home />Home</Link>
          <Link href="/search" className={pathname === "/search" ? "active" : ""}><Search />Search</Link>
          <Link href="/login"><UserRound />Sign in</Link>
        </> : isPlatformAdmin ? <>
          <Link href="/dashboard" className={pathname === "/dashboard" ? "active" : ""}><Home />Home</Link>
          <Link href="/admin/colleges" className={pathname.startsWith("/admin/colleges") || pathname.startsWith("/admin/departments") || pathname.startsWith("/admin/sessions") ? "active" : ""}><Building2 />Colleges</Link>
          <Link href="/admin/courses" className={pathname.startsWith("/admin/courses") ? "active" : ""}><BookOpen />Courses</Link>
          <Link href="/admin/sub-admins" className={pathname.startsWith("/admin/sub-admins") || pathname.startsWith("/admin/audit-log") ? "active" : ""}><UserRound />Admins</Link>
        </> : isSubAdmin ? <>
          <Link href="/dashboard" className={pathname === "/dashboard" ? "active" : ""}><Home />Home</Link>
          <Link href="/teachers" className={pathname === "/teachers" ? "active" : ""}><UserRound />Teachers</Link>
          <Link href="/cr-co-cr" className={pathname === "/cr-co-cr" ? "active" : ""}><ClipboardCheck />CRs</Link>
          <Link href="/reports" className={pathname === "/reports" ? "active" : ""}><ClipboardCheck />Reports</Link>
        </> : user?.type === "TEACHER" ? <>
          <Link href="/dashboard" className={pathname === "/dashboard" ? "active" : ""}><Home />Home</Link>
          <Link href="/my-files" className={pathname === "/my-files" ? "active" : ""}><Upload />Files</Link>
          <Link href={semesters.data?.[0] ? `/semesters/${semesters.data[0].id}` : "/semesters"} className={pathname.startsWith("/semesters") ? "active" : ""}><LayoutGrid />Semesters</Link>
          <Link href="/published" className={pathname === "/published" ? "active" : ""}><BookOpen />Published</Link>
        </> : <>
        <Link href="/dashboard" className={pathname === "/dashboard" ? "active" : ""}><Home />Home</Link>
        <Link href={semesters.data?.[0] ? `/semesters/${semesters.data[0].id}` : "/semesters"} className={pathname.startsWith("/semesters") || pathname.startsWith("/courses") ? "active" : ""}><LayoutGrid />Semesters</Link>
        <Link href="/colleges" className={pathname.startsWith("/colleges") ? "active" : ""}><Building2 />Others</Link>
        {isCr ? <Link href="/review-queue" className={pathname === "/review-queue" ? "active" : ""}><ClipboardCheck />Queue</Link> : user?.type === "STUDENT" ? <Link href="/students" className={pathname === "/students" ? "active" : ""}><UserRound />Students</Link> : <Link href="/upload" className={pathname === "/upload" ? "active" : ""}><Upload />Uploads</Link>}
        </>}
      </nav>

    </div>
  );
}
