export function Logo({ className = 'h-9 w-9' }: { className?: string }) {
  return (
    <svg viewBox="0 0 64 64" className={className} aria-hidden>
      <rect width="64" height="64" rx="16" fill="#0b4f55" />
      <g transform="translate(6.4 6.4) scale(0.8)">
        <circle cx="44" cy="16" r="7" fill="#fb8a3c" />
        <path d="M6 38C14 30 22 30 32 36S50 40 58 34V42C50 48 42 50 32 44S14 38 6 46Z" fill="#7bcbc8" />
        <path d="M6 49C14 41 22 41 32 47S50 51 58 45V53C50 59 42 61 32 55S14 49 6 57Z" fill="#d6f1ef" />
      </g>
    </svg>
  )
}

export function Marca() {
  return (
    <div className="flex items-center gap-2.5">
      <Logo />
      <div className="leading-tight">
        <p className="text-[15px] font-extrabold tracking-tight">Pautas</p>
        <p className="text-[11px] font-semibold text-areia-500 dark:text-areia-400">Secom · Lagoa Serena</p>
      </div>
    </div>
  )
}
