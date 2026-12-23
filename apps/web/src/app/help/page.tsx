import Link from "next/link";

export const metadata = { title: "Help — NoteKoi" };

export default function HelpPage() {
  return (
    <div className="mx-auto flex max-w-3xl flex-col gap-6">
      <div>
        <h1 className="text-2xl font-semibold">Help</h1>
        <p className="text-sm text-muted-foreground">Find, share, and follow your course resources.</p>
      </div>
      <section className="rounded-xl border bg-card p-5">
        <h2 className="text-lg font-semibold">Find a resource</h2>
        <p className="mt-2 text-sm text-muted-foreground">Use the search bar to find resources by title, description, or tag. Open a result to see its details and available file.</p>
        <Link href="/search" className="mt-3 inline-block text-sm font-medium text-primary underline underline-offset-4">Open search</Link>
      </section>
      <section className="rounded-xl border bg-card p-5">
        <h2 className="text-lg font-semibold">Share a resource</h2>
        <p className="mt-2 text-sm text-muted-foreground">Choose a course and upload a file. Your uploads show their review status while they move through moderation.</p>
        <Link href="/my-uploads" className="mt-3 inline-block text-sm font-medium text-primary underline underline-offset-4">View my uploads</Link>
      </section>
      <section className="rounded-xl border bg-card p-5">
        <h2 className="text-lg font-semibold">Follow decisions</h2>
        <p className="mt-2 text-sm text-muted-foreground">Notifications show when a resource is approved, rejected, shared, or removed.</p>
        <Link href="/notifications" className="mt-3 inline-block text-sm font-medium text-primary underline underline-offset-4">View notifications</Link>
      </section>
    </div>
  );
}
