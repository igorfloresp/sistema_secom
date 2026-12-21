import clsx from 'clsx'
import { Archive, Check, MessageCircleQuestion } from 'lucide-react'
import type { StatusPauta } from '@/lib/tipos'

const ETAPAS = ['Enviada', 'Em análise', 'Em produção', 'Publicada'] as const

const POSICAO: Record<StatusPauta, number> = {
  NOVA: 0,
  EM_ANALISE: 1,
  AGUARDANDO_SECRETARIA: 1,
  EM_PRODUCAO: 2,
  PUBLICADA: 3,
  ARQUIVADA: -1,
}

/** Linha de progresso no estilo "rastreio de encomenda". */
export function Progresso({ status, compacto = false }: { status: StatusPauta; compacto?: boolean }) {
  if (status === 'ARQUIVADA') {
    return (
      <div className="flex items-center gap-2 text-sm font-semibold text-areia-500">
        <Archive className="h-4 w-4" /> Pauta arquivada
      </div>
    )
  }
  const atual = POSICAO[status]
  const aguardando = status === 'AGUARDANDO_SECRETARIA'
  return (
    <ol className="flex w-full items-start" aria-label="Andamento da pauta">
      {ETAPAS.map((etapa, i) => {
        const feita = i < atual || (i === atual && status === 'PUBLICADA')
        const corrente = i === atual && status !== 'PUBLICADA'
        return (
          <li key={etapa} className="relative flex flex-1 flex-col items-center" aria-current={corrente ? 'step' : undefined}>
            {i > 0 && (
              <span
                aria-hidden
                className={clsx('absolute right-1/2 top-3 h-0.5 w-full -translate-y-1/2', i <= atual ? 'bg-lagoa-500' : 'bg-areia-200 dark:bg-areia-700')}
              />
            )}
            <span
              className={clsx(
                'relative z-10 flex h-6 w-6 items-center justify-center rounded-full text-[11px] font-extrabold ring-4 ring-white dark:ring-areia-900',
                feita && 'bg-lagoa-600 text-white',
                corrente && !aguardando && 'animate-brilho bg-lagoa-600 text-white',
                corrente && aguardando && 'bg-amber-400 text-amber-950',
                !feita && !corrente && 'bg-areia-200 text-areia-500 dark:bg-areia-700 dark:text-areia-300',
              )}
            >
              {feita ? <Check className="h-3.5 w-3.5" /> : corrente && aguardando ? <MessageCircleQuestion className="h-3.5 w-3.5" /> : i + 1}
            </span>
            {!compacto && (
              <span
                className={clsx(
                  'mt-1.5 text-center text-[11px] font-bold leading-tight sm:text-xs',
                  feita || corrente ? 'text-areia-800 dark:text-areia-100' : 'text-areia-400',
                )}
              >
                {corrente && aguardando ? 'Aguardando você' : etapa}
              </span>
            )}
          </li>
        )
      })}
    </ol>
  )
}
