import { useState, type ReactNode } from 'react'
import { ArrowDownRight, ArrowUpRight, CheckCircle2, AlertTriangle, Minus, Table2, BarChart3 } from 'lucide-react'
import clsx from 'clsx'
import { dataCurta, dataLonga, pct } from '@/lib/formato'
import type { Relatorio } from '@/lib/tipos'

/** Número de destaque com variação em relação ao mês anterior. */
export function Kpi({ rotulo, valor, anterior, sufixo = '', ajuda, melhorQuandoSobe = true }: { rotulo: string; valor?: number; anterior?: number; sufixo?: string; ajuda?: string; melhorQuandoSobe?: boolean }) {
  const delta = valor != null && anterior != null ? valor - anterior : null
  const bom = delta == null || delta === 0 ? null : (delta > 0) === melhorQuandoSobe
  const Icone = delta == null || delta === 0 ? Minus : delta > 0 ? ArrowUpRight : ArrowDownRight
  return (
    <div className="cartao p-5">
      <p className="text-sm font-semibold text-areia-600 dark:text-areia-400">{rotulo}</p>
      <p className="mt-1 text-4xl font-extrabold tracking-tight">
        {valor == null ? '—' : `${Math.round(valor)}${sufixo}`}
      </p>
      <div className="mt-2 flex items-center gap-2 text-xs">
        {delta != null && (
          <span
            className={clsx(
              'inline-flex items-center gap-0.5 rounded-full px-1.5 py-0.5 font-bold',
              bom === null && 'bg-areia-100 text-areia-600 dark:bg-areia-800 dark:text-areia-300',
              bom === true && 'bg-emerald-50 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-200',
              bom === false && 'bg-red-50 text-red-800 dark:bg-red-950 dark:text-red-200',
            )}
          >
            <Icone className="h-3.5 w-3.5" aria-hidden />
            {delta > 0 ? '+' : ''}
            {Math.round(delta)}
            {sufixo === '%' ? ' p.p.' : ''}
          </span>
        )}
        <span className="text-areia-500">{ajuda ?? 'vs. mês anterior'}</span>
      </div>
    </div>
  )
}

export function Cartao({ titulo, subtitulo, acao, children, className }: { titulo: string; subtitulo?: string; acao?: ReactNode; children: ReactNode; className?: string }) {
  return (
    <section className={clsx('cartao p-5 sm:p-6', className)}>
      <div className="mb-5 flex items-start justify-between gap-3">
        <div>
          <h2 className="text-base font-extrabold">{titulo}</h2>
          {subtitulo && <p className="text-sm text-areia-500">{subtitulo}</p>}
        </div>
        {acao}
      </div>
      {children}
    </section>
  )
}

/** Ranking das secretarias: barra = matérias publicadas (uma série, uma cor); o resto é texto. */
export function RankingSecretarias({ linhas }: { linhas: Relatorio['secretarias'] }) {
  const max = Math.max(1, ...linhas.map((l) => l.publicadas))
  if (linhas.length === 0) return <p className="text-sm text-areia-500">Sem movimento no mês.</p>
  return (
    <table className="w-full text-sm">
      <caption className="sr-only">Secretarias por matérias publicadas no mês</caption>
      <thead className="text-left text-xs uppercase tracking-wide text-areia-500">
        <tr>
          <th className="pb-2 font-bold">Secretaria</th>
          <th className="pb-2 font-bold">Publicadas</th>
          <th className="hidden pb-2 text-right font-bold sm:table-cell">Sugeridas</th>
          <th className="pb-2 text-right font-bold">Eventos no prazo</th>
        </tr>
      </thead>
      <tbody>
        {linhas.map((l) => {
          const antecedenciaRuim = l.percentualAntecedencia != null && l.percentualAntecedencia < 60
          return (
            <tr key={l.secretaria.id} className="group" title={`${l.secretaria.nome}: ${l.publicadas} publicadas, ${l.recebidas} sugeridas`}>
              <td className="w-40 py-1.5 pr-3 font-semibold">{l.secretaria.nome}</td>
              <td className="py-1.5">
                <div className="flex items-center gap-2">
                  <div className="h-3.5 flex-1">
                    <div
                      className="h-full rounded-r transition-all group-hover:brightness-110"
                      style={{ width: `${(l.publicadas / max) * 100}%`, minWidth: l.publicadas ? 4 : 0, backgroundColor: 'var(--serie-1)' }}
                    />
                  </div>
                  <span className="w-6 text-right font-bold tabular-nums">{l.publicadas}</span>
                </div>
              </td>
              <td className="hidden py-1.5 text-right tabular-nums text-areia-600 sm:table-cell dark:text-areia-300">{l.recebidas}</td>
              <td className="py-1.5 text-right">
                {l.eventos === 0 ? (
                  <span className="text-areia-400">—</span>
                ) : (
                  <span className={clsx('inline-flex items-center gap-1 font-semibold tabular-nums', antecedenciaRuim && 'text-red-700 dark:text-red-300')}>
                    {antecedenciaRuim ? <AlertTriangle className="h-3.5 w-3.5" aria-label="Abaixo de 60%" /> : <CheckCircle2 className="h-3.5 w-3.5 text-emerald-600" aria-hidden />}
                    {pct(l.percentualAntecedencia)} <span className="font-normal text-areia-400">({l.eventosComAntecedencia}/{l.eventos})</span>
                  </span>
                )}
              </td>
            </tr>
          )
        })}
      </tbody>
    </table>
  )
}

/** Sugestões recebidas e matérias publicadas por dia: colunas agrupadas, com dica ao passar o mouse e versão em tabela. */
export function AtividadeDiaria({ dias, estatico = false }: { dias: Relatorio['dias']; estatico?: boolean }) {
  const [foco, setFoco] = useState<number | null>(null)
  const [tabela, setTabela] = useState(false)
  const max = Math.max(1, ...dias.map((d) => Math.max(d.recebidas, d.publicadas)))
  const marcas = [0, Math.ceil(max / 2), max]

  const legenda = (
    <div className="flex items-center gap-4 text-xs font-semibold text-areia-600 dark:text-areia-300">
      <span className="inline-flex items-center gap-1.5">
        <span className="h-2.5 w-2.5 rounded-sm" style={{ backgroundColor: 'var(--serie-1)' }} /> Sugestões recebidas
      </span>
      <span className="inline-flex items-center gap-1.5">
        <span className="h-2.5 w-2.5 rounded-sm" style={{ backgroundColor: 'var(--serie-2)' }} /> Matérias publicadas
      </span>
    </div>
  )

  return (
    <div>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
        {legenda}
        {!estatico && (
          <button type="button" className="btn-fantasma nao-imprimir text-xs" onClick={() => setTabela((t) => !t)} aria-pressed={tabela}>
            {tabela ? <BarChart3 className="h-4 w-4" /> : <Table2 className="h-4 w-4" />} {tabela ? 'Ver gráfico' : 'Ver tabela'}
          </button>
        )}
      </div>

      {tabela ? (
        <div className="max-h-72 overflow-y-auto">
          <table className="w-full text-sm">
            <thead className="sticky top-0 bg-white text-left text-xs uppercase text-areia-500 dark:bg-areia-900">
              <tr>
                <th className="py-1">Dia</th>
                <th className="py-1 text-right">Recebidas</th>
                <th className="py-1 text-right">Publicadas</th>
              </tr>
            </thead>
            <tbody>
              {dias.map((d) => (
                <tr key={d.data} className="border-t border-areia-100 dark:border-areia-800">
                  <td className="py-1">{dataLonga(d.data)}</td>
                  <td className="py-1 text-right tabular-nums">{d.recebidas}</td>
                  <td className="py-1 text-right tabular-nums">{d.publicadas}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <div className="relative">
          <div className="flex h-44 gap-2">
            <div className="flex flex-col-reverse justify-between pb-5 text-right text-[10px] tabular-nums text-areia-400">
              {marcas.map((m) => (
                <span key={m}>{m}</span>
              ))}
            </div>
            <div className="relative flex flex-1 items-end gap-[2px] border-b border-areia-200 pb-0 dark:border-areia-700" onMouseLeave={() => setFoco(null)}>
              {[0.5, 1].map((f) => (
                <span key={f} aria-hidden className="absolute inset-x-0 border-t border-dashed border-areia-100 dark:border-areia-800" style={{ bottom: `${f * 100}%` }} />
              ))}
              {dias.map((d, i) => (
                <div
                  key={d.data}
                  className={clsx('relative flex h-full flex-1 items-end justify-center gap-[2px] rounded-sm', foco === i && 'bg-areia-100 dark:bg-areia-800')}
                  onMouseEnter={() => setFoco(i)}
                >
                  <span className="w-full max-w-[6px] rounded-t-[3px]" style={{ height: `${(d.recebidas / max) * 100}%`, backgroundColor: 'var(--serie-1)' }} />
                  <span className="w-full max-w-[6px] rounded-t-[3px]" style={{ height: `${(d.publicadas / max) * 100}%`, backgroundColor: 'var(--serie-2)' }} />
                </div>
              ))}
            </div>
          </div>
          <div className="ml-6 mt-1 flex justify-between text-[10px] text-areia-400">
            {dias
              .filter((_, i) => i % 7 === 0)
              .map((d) => (
                <span key={d.data}>{dataCurta(d.data)}</span>
              ))}
          </div>
          {foco !== null && !estatico && (
            <div
              role="tooltip"
              className="pointer-events-none absolute -top-2 z-10 -translate-x-1/2 rounded-xl bg-areia-900 px-3 py-2 text-xs text-white shadow-flutuante dark:bg-white dark:text-areia-900"
              style={{ left: `calc(1.5rem + ${((foco + 0.5) / dias.length) * 100}% - ${((foco + 0.5) / dias.length) * 1.5}rem)` }}
            >
              <p className="font-bold">{dataLonga(dias[foco].data)}</p>
              <p>{dias[foco].recebidas} recebidas · {dias[foco].publicadas} publicadas</p>
            </div>
          )}
        </div>
      )}
    </div>
  )
}

/** Barra de progresso de uma meta (ex.: % respondido no prazo), com ícone de estado. */
export function Meta({ rotulo, valor, detalhe }: { rotulo: string; valor?: number; detalhe: string }) {
  const ok = valor != null && valor >= 80
  return (
    <div>
      <div className="flex items-baseline justify-between gap-2">
        <p className="text-sm font-semibold">{rotulo}</p>
        <p className="inline-flex items-center gap-1 text-lg font-extrabold tabular-nums">
          {valor != null && (ok ? <CheckCircle2 className="h-4 w-4 text-emerald-600" aria-label="Meta atingida" /> : <AlertTriangle className="h-4 w-4 text-amber-600" aria-label="Abaixo da meta" />)}
          {pct(valor)}
        </p>
      </div>
      <div className="mt-1.5 h-2.5 overflow-hidden rounded-full bg-areia-100 dark:bg-areia-800">
        <div className={clsx('h-full rounded-full', ok ? 'bg-emerald-500' : 'bg-amber-500')} style={{ width: `${valor ?? 0}%` }} />
      </div>
      <p className="mt-1 text-xs text-areia-500">{detalhe}</p>
    </div>
  )
}
