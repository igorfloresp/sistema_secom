import { Link } from 'react-router-dom'
import { CalendarDays, MapPin, Swords } from 'lucide-react'
import clsx from 'clsx'
import { dataLonga, hora } from '@/lib/formato'
import type { PautaResumo } from '@/lib/tipos'
import { ForaDoPrazoSelo, SecretariaChip, SigilosaSelo, SlaSelo, StatusSelo, TipoIcone } from '../Selos'

interface Props {
  pauta: PautaResumo
  mostrarSla?: boolean
  mostrarStatus?: boolean
  destaque?: boolean
  className?: string
}

export function CartaoPauta({ pauta: p, mostrarSla = true, mostrarStatus = true, destaque, className }: Props) {
  return (
    <Link
      to={`/pautas/${p.id}`}
      className={clsx(
        'cartao group block p-4 transition hover:-translate-y-0.5 hover:border-lagoa-300 hover:shadow-flutuante dark:hover:border-lagoa-700',
        destaque && 'border-amber-300 ring-2 ring-amber-200 dark:border-amber-700 dark:ring-amber-900',
        className,
      )}
    >
      <div className="flex items-center justify-between gap-2">
        <SecretariaChip secretaria={p.secretaria} />
        <span className="text-[11px] font-semibold text-areia-400">{p.protocolo}</span>
      </div>
      <p className="mt-2 flex items-start gap-2 font-bold leading-snug group-hover:text-lagoa-800 dark:group-hover:text-lagoa-200">
        <TipoIcone tipo={p.tipo} className="mt-0.5 shrink-0 text-areia-400" />
        <span className="line-clamp-2">{p.titulo}</span>
      </p>
      {(p.dataEvento || p.local) && (
        <p className="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-areia-600 dark:text-areia-400">
          {p.dataEvento && (
            <span className="inline-flex items-center gap-1">
              <CalendarDays className="h-3.5 w-3.5" /> {dataLonga(p.dataEvento)}
              {p.horaEvento && `, ${hora(p.horaEvento)}`}
            </span>
          )}
          {p.local && (
            <span className="inline-flex min-w-0 items-center gap-1">
              <MapPin className="h-3.5 w-3.5 shrink-0" /> <span className="truncate">{p.local}</span>
            </span>
          )}
        </p>
      )}
      <div className="mt-3 flex flex-wrap items-center gap-1.5">
        {mostrarStatus && <StatusSelo status={p.status} />}
        {mostrarSla && <SlaSelo sla={p.sla} compacto />}
        {p.foraDoPrazo && <ForaDoPrazoSelo dias={p.antecedenciaDiasUteis} />}
        {p.sigilosa && <SigilosaSelo ate={p.embargoAte} />}
        {(p.conflitos ?? 0) > 0 && (
          <span className="inline-flex items-center gap-1 rounded-full bg-fuchsia-50 px-2 py-0.5 text-xs font-bold text-fuchsia-800 ring-1 ring-inset ring-fuchsia-200 dark:bg-fuchsia-950 dark:text-fuchsia-200 dark:ring-fuchsia-800">
            <Swords className="h-3 w-3" /> Choque de agenda
          </span>
        )}
        {p.jornalista && <span className="ml-auto text-xs font-semibold text-areia-500">✍ {p.jornalista.nome.split(' ')[0]}</span>}
      </div>
    </Link>
  )
}
