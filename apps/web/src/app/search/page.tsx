"use client";

import { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useResourceList } from "@/features/resources/hooks";

function SearchContent() {
  const searchParams = useSearchParams();
  const query = searchParams.get("q")?.trim() ?? "";
  const [page, setPage] = useState(1);
  useEffect(() => setPage(1), [query]);
  const results = useResourceList({ keyword: query, page, pageSize: 20 }, Boolean(query));
  const loading = Boolean(query) && (results.isPending || results.isPlaceholderData);
  const resultPage = results.isPlaceholderData ? undefined : results.data;

  return (
    <div className="mx-auto flex max-w-3xl flex-col gap-5">
      <div>
        <h1 className="text-2xl font-semibold">Search resources</h1>
        <p className="text-sm text-muted-foreground">{query ? `Results for “${query}”` : "Enter a resource title, description, or tag in the search bar."}</p>
      </div>
      {loading ? <p role="status">Searching…</p> : null}
      {results.isError ? <p role="alert">Search could not load. Please try again.</p> : null}
      {query && !loading && !results.isError && resultPage?.items.length === 0 ? <p>No resources found. Try a different term.</p> : null}
      {resultPage?.items.map((item) => (
        <Link key={item.id} href={`/resources/${item.id}`} className="rounded-xl border bg-card p-4 hover:border-primary focus-visible:outline focus-visible:outline-2 focus-visible:outline-primary">
          <h2 className="font-semibold">{item.title}</h2>
          <p className="mt-1 text-sm text-muted-foreground">{item.course.name} · {item.department.name} · {item.uploader.name}</p>
          {item.description ? <p className="mt-2 line-clamp-2 text-sm">{item.description}</p> : null}
        </Link>
      ))}
      {resultPage && resultPage.totalPages > 1 ? (
        <nav className="flex items-center gap-3" aria-label="Search results pages">
          <button type="button" className="min-h-12 rounded-md border px-4 disabled:opacity-50" disabled={page <= 1} onClick={() => setPage((current) => current - 1)}>Previous</button>
          <span className="text-sm">Page {page} of {resultPage.totalPages}</span>
          <button type="button" className="min-h-12 rounded-md border px-4 disabled:opacity-50" disabled={page >= resultPage.totalPages} onClick={() => setPage((current) => current + 1)}>Next</button>
        </nav>
      ) : null}
    </div>
  );
}

export default function SearchPage() {
  return <Suspense fallback={<p role="status">Loading search…</p>}><SearchContent /></Suspense>;
}
