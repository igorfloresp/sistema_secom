import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { ChevronLeft, ChevronRight, Lock, Swords } from 'lucide-react'
import clsx from 'clsx'
import { useMe } from '@/auth/AuthProvider'
import { useAgenda } from '@/hooks/consultas'
import { ErroCarga, Esqueleto } from '@/components/Estados'
import { StatusSelo } from '@/components/Selos'
import { dataLonga, hojeIso, hora, isoData, nomeMes } from '@/lib/formato'
import type { PautaResumo } from '@/lib/tipos'

const DIAS = ['dom', 'seg', 'ter', 'qua', 'qui', 'sex', 'sáb']

function gradeDoMes(ano: number, mes: number): Date[] {
  const primeiro = new Date(ano, mes, 1)
  const inicio = new Date(ano, mes, 1 - primeiro.getDay())
  const ultimo = new Date(ano, mes + 1, 0)
  const semanas = Math.ceil((primeiro.getDay() + ultimo.getDate()) / 7)
  return Array.from({ length: semanas * 7 }, (_, i) => new Date(inicio.getFullYear(), inicio.getMonth(), inicio.getDate() + i))
}

function ChipEvento({ p }: { p: PautaResumo }) {
  return (
    <Link
      to={`/pautas/${p.id}`}
      className="flex items-center gap-1 truncate rounded-md px-1.5 py-0.5 text-[11px] font-semibold text-areia-900 hover:brightness-95 dark:text-white"
      style={{ backgroundColor: `${p.secretaria.cor}26`, boxShadow: `inset 2px 0 0 ${p.secretaria.cor}` }}
      title={`${p.secretaria.sigla} · ${p.titulo}`}
    >
      {p.sigilosa && <Lock className="h-3 w-3 shrink-0" />}
      {p.horaEvento && <span className="shrink-0 opacity-70">{hora(p.horaEvento)}</span>}
      <span className="truncate">{p.titulo}</span>
    </Link>
  )
}

export default function Agenda() {
  const me = useMe()
  const hoje = new Date()
  const [cursor, setCursor] = useState({ ano: hoje.getFullYear(), mes: hoje.getMonth() })
  const dias = useMemo(() => gradeDoMes(cursor.ano, cursor.mes), [cursor])
  const inicio = isoData(dias[0])
  const fim = isoData(dias[dias.length - 1])
  const { data, isPending, error, refetch } = useAgenda(inicio, fim)
  const hojeStr = hojeIso()

  const porDia = useMemo(() => {
    const m = new Map<string, PautaResumo[]>()
    for (const e of data?.eventos ?? []) {
      if (!e.dataEvento) continue
      m.set(e.dataEvento, [...(m.get(e.dataEvento) ?? []), e])
    }
    return m
  }, [data])
  const feriados = useMemo(() => new Map((data?.feriados ?? []).map((f) => [f.data, f.nome])), [data])
  const secom = me.papel === 'EDITOR' || me.papel === 'GESTOR'

  const mover = (delta: number) =>
    setCursor((c) => {
      const d = new Date(c.ano, c.mes + delta, 1)
      return { ano: d.getFullYear(), mes: d.getMonth() }
    })

  const anoMes = `${cursor.ano}-${String(cursor.mes + 1).padStart(2, '0')}`
  const diasDoMesComEvento = dias.filter((d) => d.getMonth() === cursor.mes && porDia.has(isoData(d)))

  return (
    <div className="animate-entrar">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="sobretitulo">{secom ? 'Agenda de todas as secretarias' : me.secretaria ? `Agenda · ${me.secretaria.nome}` : 'Sua agenda'}</p>
          <h1 className="titulo-pagina">{nomeMes(anoMes)}</h1>
        </div>
        <div className="flex items-center gap-1">
          <button type="button" className="btn-secundario px-2.5" onClick={() => mover(-1)} aria-label="Mês anterior">
            <ChevronLeft className="h-4 w-4" />
          </button>
          <button type="button" className="btn-secundario" onClick={() => setCursor({ ano: hoje.getFullYear(), mes: hoje.getMonth() })}>
            Hoje
          </button>
          <button type="button" className="btn-secundario px-2.5" onClick={() => mover(1)} aria-label="Próximo mês">
            <ChevronRight className="h-4 w-4" />
          </button>
        </div>
      </div>

      {error && <div className="mt-4"><ErroCarga erro={error} tentar={refetch} /></div>}

      {/* Grade (tablet e desktop) */}
      <div className="cartao mt-6 hidden overflow-hidden md:block">
        <div className="grid grid-cols-7 border-b border-areia-200 bg-areia-50 text-center text-xs font-bold uppercase tracking-wide text-areia-500 dark:border-areia-800 dark:bg-areia-900">
          {DIAS.map((d) => (
            <div key={d} className="py-2">
              {d}
            </div>
          ))}
        </div>
        <div className="grid grid-cols-7">
          {dias.map((d) => {
            const iso = isoData(d)
            const eventos = porDia.get(iso) ?? []
            const foraDoMes = d.getMonth() !== cursor.mes
            const fimDeSemana = d.getDay() === 0 || d.getDay() === 6
            const feriado = feriados.get(iso)
            const choque = secom && eventos.length >= 2
            return (
              <div
                key={iso}
                className={clsx(
                  'min-h-28 border-b border-r border-areia-100 p-1.5 dark:border-areia-800',
                  (fimDeSemana || feriado) && 'bg-areia-50/80 dark:bg-areia-950/40',
                  foraDoMes && 'opacity-40',
                )}
              >
                <div className="mb-1 flex items-center justify-between gap-1">
                  <span
                    className={clsx(
                      'flex h-6 w-6 items-center justify-center rounded-full text-xs font-bold',
                      iso === hojeStr ? 'bg-lagoa-700 text-white' : 'text-areia-600 dark:text-areia-300',
                    )}
                  >
                    {d.getDate()}
                  </span>
                  {choque && (
                    <span title={`${eventos.length} eventos no mesmo dia`} className="flex items-center gap-0.5 text-[10px] font-bold text-fuchsia-700 dark:text-fuchsia-300">
                      <Swords className="h-3 w-3" /> {eventos.length}
                    </span>
                  )}
                </div>
                {feriado && <p className="mb-1 truncate text-[10px] font-bold uppercase text-sol-600" title={feriado}>{feriado}</p>}
                <div className="space-y-1">
                  {eventos.slice(0, 3).map((p) => (
                    <ChipEvento key={p.id} p={p} />
                  ))}
                  {eventos.length > 3 && <p className="px-1 text-[11px] font-semibold text-areia-500">+{eventos.length - 3} eventos</p>}
                </div>
              </div>
            )
          })}
        </div>
      </div>

      {/* Lista (celular) */}
      <div className="mt-6 space-y-4 md:hidden">
        {isPending && <Esqueleto className="h-40" />}
        {data && diasDoMesComEvento.length === 0 && <p className="text-sm text-areia-500">Nenhum evento neste mês.</p>}
        {diasDoMesComEvento.map((d) => {
          const iso = isoData(d)
          const eventos = porDia.get(iso) ?? []
          return (
            <section key={iso}>
              <h2 className={clsx('mb-2 text-sm font-extrabold', iso === hojeStr && 'text-lagoa-700')}>
                {dataLonga(iso)}
                {feriados.get(iso) && <span className="ml-2 text-xs text-sol-600">{feriados.get(iso)}</span>}
                {secom && eventos.length >= 2 && <span className="ml-2 text-xs text-fuchsia-700">· {eventos.length} eventos no dia</span>}
              </h2>
              <div className="space-y-2">
                {eventos.map((p) => (
                  <Link key={p.id} to={`/pautas/${p.id}`} className="cartao flex items-center gap-3 p-3" style={{ boxShadow: `inset 4px 0 0 ${p.secretaria.cor}` }}>
                    <span className="w-12 shrink-0 text-center text-sm font-extrabold">{p.horaEvento ? hora(p.horaEvento) : '—'}</span>
                    <span className="min-w-0 flex-1">
                      <span className="block truncate font-bold">{p.titulo}</span>
                      <span className="text-xs text-areia-500">{p.secretaria.sigla}</span>
                    </span>
                    <StatusSelo status={p.status} />
                  </Link>
                ))}
              </div>
            </section>
          )
        })}
      </div>
    </div>
  )
}
