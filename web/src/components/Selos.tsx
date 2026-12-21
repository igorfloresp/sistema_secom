import clsx from 'clsx'
import { AlarmClock, CalendarClock, CheckCircle2, Lock, Megaphone, PartyPopper, Pause, Wrench, FileText, Sparkles, AlertTriangle, XCircle } from 'lucide-react'
import { COR_STATUS, ROTULO_SLA, ROTULO_STATUS, ROTULO_TIPO } from '@/lib/rotulos'
import { duracao, prazo as fmtPrazo, dataCurta } from '@/lib/formato'
import type { LucideIcon } from 'lucide-react'
import type { EstadoSla, Secretaria, SituacaoSla, StatusPauta, TipoPauta } from '@/lib/tipos'

export function StatusSelo({ status, className }: { status: StatusPauta; className?: string }) {
  return (
    <span className={clsx('inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-bold ring-1 ring-inset', COR_STATUS[status], className)}>
      {ROTULO_STATUS[status]}
    </span>
  )
}

export function SecretariaChip({ secretaria, nome = false }: { secretaria: Secretaria; nome?: boolean }) {
  return (
    <span className="inline-flex items-center gap-1.5 text-xs font-bold text-areia-700 dark:text-areia-200" title={secretaria.nome}>
      <span aria-hidden className="h-2.5 w-2.5 rounded-full" style={{ backgroundColor: secretaria.cor }} />
      {nome ? secretaria.nome : secretaria.sigla}
    </span>
  )
}

const ICONE_TIPO = { EVENTO: PartyPopper, CAMPANHA: Megaphone, SERVICO: Wrench, COMUNICADO: FileText, OUTRO: Sparkles }

export function TipoIcone({ tipo, className }: { tipo: TipoPauta; className?: string }) {
  const Icone = ICONE_TIPO[tipo]
  return <Icone aria-label={ROTULO_TIPO[tipo]} className={clsx('h-4 w-4', className)} />
}

const ICONE_SLA: Partial<Record<EstadoSla, LucideIcon>> = {
  NO_PRAZO: CalendarClock,
  ATENCAO: AlarmClock,
  ATRASADA: AlertTriangle,
  PAUSADA: Pause,
  CUMPRIDA: CheckCircle2,
  DESCUMPRIDA: XCircle,
}

/** Semáforo do prazo de resposta da Secom (2 dias úteis). */
export function SlaSelo({ sla, compacto = false }: { sla: SituacaoSla; compacto?: boolean }) {
  if (sla.estado === 'NAO_SE_APLICA') return null
  const estilos: Record<string, string> = {
    NO_PRAZO: 'bg-emerald-50 text-emerald-800 ring-emerald-200 dark:bg-emerald-950 dark:text-emerald-200 dark:ring-emerald-800',
    ATENCAO: 'bg-amber-50 text-amber-900 ring-amber-300 dark:bg-amber-950 dark:text-amber-200 dark:ring-amber-700',
    ATRASADA: 'bg-red-50 text-red-800 ring-red-300 dark:bg-red-950 dark:text-red-200 dark:ring-red-800',
    PAUSADA: 'bg-slate-100 text-slate-700 ring-slate-200 dark:bg-slate-800 dark:text-slate-200 dark:ring-slate-700',
    CUMPRIDA: 'bg-emerald-50 text-emerald-800 ring-emerald-200 dark:bg-emerald-950 dark:text-emerald-200 dark:ring-emerald-800',
    DESCUMPRIDA: 'bg-red-50 text-red-800 ring-red-200 dark:bg-red-950 dark:text-red-200 dark:ring-red-800',
  }
  const Icone = ICONE_SLA[sla.estado]
  let texto: string = ROTULO_SLA[sla.estado]
  if (sla.estado === 'NO_PRAZO' || sla.estado === 'ATENCAO') texto = compacto ? `${duracao(sla.restanteSeg)}` : `Responder até ${fmtPrazo(sla.prazo!)}`
  if (sla.estado === 'ATRASADA') texto = `Vencido há ${duracao(-sla.restanteSeg)}`
  if (sla.estado === 'PAUSADA') texto = compacto ? 'Pausado' : 'Prazo pausado: aguardando a secretaria'
  return (
    <span
      className={clsx(
        'inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-xs font-bold ring-1 ring-inset',
        estilos[sla.estado],
        sla.estado === 'ATRASADA' && 'animate-pulse',
      )}
      title={`Prazo de resposta da Secom: ${ROTULO_SLA[sla.estado]}`}
    >
      {Icone && <Icone aria-hidden className="h-3.5 w-3.5" />}
      {texto}
    </span>
  )
}

export function SigilosaSelo({ ate }: { ate?: string }) {
  return (
    <span className="inline-flex items-center gap-1 rounded-full bg-areia-900 px-2 py-0.5 text-xs font-bold text-white dark:bg-white dark:text-areia-900">
      <Lock aria-hidden className="h-3 w-3" /> Sigilosa{ate ? ` até ${dataCurta(ate)}` : ''}
    </span>
  )
}

export function ForaDoPrazoSelo({ dias }: { dias?: number }) {
  return (
    <span
      className="inline-flex items-center gap-1 rounded-full bg-sol-50 px-2 py-0.5 text-xs font-bold text-sol-600 ring-1 ring-inset ring-sol-400/40"
      title="Eventos devem chegar com pelo menos 5 dias úteis de antecedência"
    >
      <AlarmClock aria-hidden className="h-3 w-3" /> {dias ?? 0} {dias === 1 ? 'dia útil' : 'dias úteis'} de antecedência
    </span>
  )
}
