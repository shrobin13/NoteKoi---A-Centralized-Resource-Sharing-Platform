import { cn } from "@/lib/utils";

/**
 * NoteKoi Option A · Stack brand mark (matches Android `notekoi_logo_mark.xml` and `BookHeader`).
 */
export function NoteKoiLogo({ className }: { className?: string }) {
  return (
    <svg
      viewBox="0 0 80 80"
      fill="none"
      aria-hidden="true"
      className={cn("shrink-0 rounded-lg border border-[#2C2F31] bg-black", className)}
    >
      <path
        d="M40 12 L68 26 L40 40 L12 26 Z"
        fill="#FFFFFF"
        stroke="#FFFFFF"
        strokeWidth="4"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path
        d="M12 40 L40 54 L68 40"
        stroke="#A2AAAD"
        strokeWidth="6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path
        d="M12 54 L40 68 L68 54"
        stroke="#5C6366"
        strokeWidth="6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}
