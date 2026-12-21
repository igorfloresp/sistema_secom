import type { ReactNode } from 'react'
import { AlertCircle, Inbox, Loader2 } from 'lucide-react'
import clsx from 'clsx'

export function Esqueleto({ className }: { className?: string }) {
  return <div className={clsx('animate-pulse rounded-xl bg-areia-200/70 dark:bg-areia-800', className)} />
}

export function ListaCarregando({ linhas = 4 }: { linhas?: number }) {
  return (
    <div className="space-y-3" aria-busy="true" aria-label="Carregando">
      {Array.from({ length: linhas }, (_, i) => (
        <Esqueleto key={i} className="h-24" />
      ))}
    </div>
  )
}

export function Girando({ className }: { className?: string }) {
  return <Loader2 aria-hidden className={clsx('h-4 w-4 animate-spin', className)} />
}

export function Vazio({ titulo, texto, acao, icone }: { titulo: string; texto?: string; acao?: ReactNode; icone?: ReactNode }) {
  return (
    <div className="flex flex-col items-center rounded-2xl border-2 border-dashed border-areia-200 px-6 py-12 text-center dark:border-areia-800">
      <div className="mb-3 rounded-2xl bg-lagoa-50 p-3 text-lagoa-600 dark:bg-lagoa-950 dark:text-lagoa-300">
        {icone ?? <Inbox className="h-6 w-6" />}
      </div>
      <p className="font-bold">{titulo}</p>
      {texto && <p className="mt-1 max-w-sm text-sm text-areia-600 dark:text-areia-400">{texto}</p>}
      {acao && <div className="mt-4">{acao}</div>}
    </div>
  )
}

export function ErroCarga({ erro, tentar }: { erro: Error | null; tentar?: () => void }) {
  return (
    <div role="alert" className="flex items-start gap-3 rounded-2xl border border-red-200 bg-red-50 p-4 text-red-900 dark:border-red-900 dark:bg-red-950 dark:text-red-100">
      <AlertCircle className="mt-0.5 h-5 w-5 shrink-0" />
      <div className="flex-1">
        <p className="font-bold">Não foi possível carregar</p>
        <p className="text-sm">{erro?.message}</p>
      </div>
      {tentar && (
        <button type="button" className="btn-secundario" onClick={tentar}>
          Tentar de novo
        </button>
      )}
    </div>
  )
}
