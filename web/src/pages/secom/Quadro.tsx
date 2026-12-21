import { useMemo, useState, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import {
  DndContext, DragOverlay, KeyboardSensor, PointerSensor, TouchSensor, useDraggable, useDroppable, useSensor, useSensors,
  type DragEndEvent, type DragStartEvent,
} from '@dnd-kit/core'
import { useQueryClient } from '@tanstack/react-query'
import { AlarmClock, AlertTriangle, Archive, LayoutGrid, List, MessageCircleQuestion, Search, Sparkles } from 'lucide-react'
import clsx from 'clsx'
import { usePautas, useSecretarias } from '@/hooks/consultas'
import { ConviteAvisos } from '@/components/AvisosNoCelular'
import { CartaoPauta } from '@/components/pauta/CartaoPauta'
import { DialogosAcao, type TipoDialogo } from '@/components/pauta/DialogosAcao'
import { ErroCarga, Esqueleto } from '@/components/Estados'
import { SecretariaChip, SlaSelo, StatusSelo } from '@/components/Selos'
import { useToast } from '@/components/Toast'
import { enviar, ErroApi } from '@/lib/api'
import { dataCurta, relativo } from '@/lib/formato'
import { ROTULO_STATUS } from '@/lib/rotulos'
import type { PautaResumo, StatusPauta } from '@/lib/tipos'

type Destino = StatusPauta | 'ARQUIVAR'

const COLUNAS: { status: StatusPauta; titulo: string; dica: string }[] = [
  { status: 'NOVA', titulo: 'Novas', dica: 'Chegaram e ninguém assumiu' },
  { status: 'EM_ANALISE', titulo: 'Em análise', dica: 'Alguém da Secom está avaliando' },
  { status: 'AGUARDANDO_SECRETARIA', titulo: 'Com a secretaria', dica: 'Prazo pausado até responderem' },
  { status: 'EM_PRODUCAO', titulo: 'Em produção', dica: 'Aprovadas, com jornalista' },
  { status: 'PUBLICADA', titulo: 'Publicadas', dica: 'Últimos 30 dias' },
]

/** Para onde cada coluna pode ir e o que acontece ao soltar. */
function transicao(de: StatusPauta, para: Destino): 'analisar' | TipoDialogo | null {
  const triagem = de === 'NOVA' || de === 'EM_ANALISE'
  if (para === 'EM_ANALISE' && de === 'NOVA') return 'analisar'
  if (para === 'AGUARDANDO_SECRETARIA' && triagem) return 'perguntar'
  if (para === 'EM_PRODUCAO' && triagem) return 'aprovar'
  if (para === 'PUBLICADA' && de === 'EM_PRODUCAO') return 'publicar'
  if (para === 'ARQUIVAR' && (triagem || de === 'AGUARDANDO_SECRETARIA')) return 'arquivar'
  return null
}

const peso = (p: PautaResumo) => (p.sla.estado === 'ATRASADA' ? 0 : p.sla.estado === 'ATENCAO' ? 1 : 2)

function ordenar(status: StatusPauta, lista: PautaResumo[]) {
  const copia = [...lista]
  if (status === 'NOVA' || status === 'EM_ANALISE') return copia.sort((a, b) => peso(a) - peso(b) || a.sla.restanteSeg - b.sla.restanteSeg)
  if (status === 'EM_PRODUCAO') return copia.sort((a, b) => (a.dataEvento ?? '9999').localeCompare(b.dataEvento ?? '9999'))
  if (status === 'PUBLICADA') return copia.sort((a, b) => (b.publicadaEm ?? '').localeCompare(a.publicadaEm ?? ''))
  return copia.sort((a, b) => a.atualizadaEm.localeCompare(b.atualizadaEm))
}

function Arrastavel({ pauta }: { pauta: PautaResumo }) {
  const { attributes, listeners, setNodeRef, isDragging } = useDraggable({ id: pauta.id, data: { pauta } })
  return (
    <div ref={setNodeRef} {...listeners} {...attributes} aria-roledescription="pauta arrastável" className={clsx('touch-manipulation', isDragging && 'opacity-30')}>
      <CartaoPauta pauta={pauta} mostrarStatus={false} mostrarSla={pauta.status === 'NOVA' || pauta.status === 'EM_ANALISE' || pauta.status === 'AGUARDANDO_SECRETARIA'} />
    </div>
  )
}

function Coluna({ id, titulo, dica, total, valida, ativa, children }: { id: Destino; titulo: string; dica: string; total: number; valida: boolean; ativa: boolean; children: ReactNode }) {
  const { setNodeRef, isOver } = useDroppable({ id, disabled: ativa && !valida })
  return (
    <section
      ref={setNodeRef}
      aria-label={titulo}
      className={clsx(
        'flex w-[82vw] shrink-0 snap-start flex-col rounded-2xl bg-areia-100/80 p-3 transition sm:w-72 xl:w-auto xl:flex-1 dark:bg-areia-900/60',
        ativa && valida && 'outline-dashed outline-2 outline-offset-2 outline-lagoa-400',
        ativa && !valida && 'opacity-50',
        isOver && valida && 'bg-lagoa-50 outline-lagoa-600 dark:bg-lagoa-950',
      )}
    >
      <header className="mb-3 px-1">
        <div className="flex items-center justify-between">
          <h2 className="text-sm font-extrabold">{titulo}</h2>
          <span className="rounded-full bg-white px-2 text-xs font-bold text-areia-600 dark:bg-areia-800 dark:text-areia-300">{total}</span>
        </div>
        <p className="text-xs text-areia-500">{dica}</p>
      </header>
      <div className="flex min-h-24 flex-1 flex-col gap-2.5">{children}</div>
    </section>
  )
}

function ZonaArquivar({ ativa, valida }: { ativa: boolean; valida: boolean }) {
  const { setNodeRef, isOver } = useDroppable({ id: 'ARQUIVAR', disabled: !valida })
  if (!ativa) return null
  return (
    <div
      ref={setNodeRef}
      className={clsx(
        'fixed inset-x-4 bottom-24 z-40 flex items-center justify-center gap-2 rounded-2xl border-2 border-dashed p-5 text-sm font-bold transition lg:bottom-6 lg:left-72',
        valida ? 'border-red-300 bg-red-50/95 text-red-800 dark:bg-red-950/95 dark:text-red-200' : 'border-areia-300 bg-areia-100/95 text-areia-400',
        isOver && valida && 'scale-[1.02] border-red-500 bg-red-100',
      )}
    >
      <Archive className="h-5 w-5" /> {valida ? 'Solte aqui para arquivar' : 'Esta pauta não pode ser arquivada'}
    </div>
  )
}

function Resumo({ pautas }: { pautas: PautaResumo[] }) {
  const atrasadas = pautas.filter((p) => p.sla.estado === 'ATRASADA').length
  const atencao = pautas.filter((p) => p.sla.estado === 'ATENCAO').length
  const comSecretaria = pautas.filter((p) => p.status === 'AGUARDANDO_SECRETARIA').length
  const novasHoje = pautas.filter((p) => p.status === 'NOVA' && Date.now() - new Date(p.criadaEm).getTime() < 86400000).length
  const itens = [
    { n: atrasadas, rotulo: 'com prazo vencido', icone: AlertTriangle, cor: 'text-red-700 bg-red-50 dark:bg-red-950 dark:text-red-200' },
    { n: atencao, rotulo: 'vencem em até 1 dia útil', icone: AlarmClock, cor: 'text-amber-800 bg-amber-50 dark:bg-amber-950 dark:text-amber-200' },
    { n: comSecretaria, rotulo: 'esperando secretarias', icone: MessageCircleQuestion, cor: 'text-slate-700 bg-slate-100 dark:bg-slate-800 dark:text-slate-200' },
    { n: novasHoje, rotulo: 'chegaram nas últimas 24 h', icone: Sparkles, cor: 'text-lagoa-800 bg-lagoa-50 dark:bg-lagoa-950 dark:text-lagoa-200' },
  ]
  return (
    <div className="grid grid-cols-2 gap-2 lg:grid-cols-4">
      {itens.map((i) => (
        <div key={i.rotulo} className={clsx('flex items-center gap-3 rounded-2xl px-4 py-3', i.cor)}>
          <i.icone className="h-5 w-5 shrink-0" />
          <p className="text-sm leading-tight">
            <span className="block text-2xl font-extrabold">{i.n}</span>
            {i.rotulo}
          </p>
        </div>
      ))}
    </div>
  )
}

function Tabela({ pautas }: { pautas: PautaResumo[] }) {
  const ordem = [...pautas].sort((a, b) => peso(a) - peso(b) || a.sla.restanteSeg - b.sla.restanteSeg)
  return (
    <div className="cartao overflow-x-auto">
      <table className="w-full min-w-[760px] text-left text-sm">
        <thead className="border-b border-areia-200 text-xs uppercase tracking-wide text-areia-500 dark:border-areia-800">
          <tr>
            <th className="px-4 py-3">Pauta</th>
            <th className="px-4 py-3">Secretaria</th>
            <th className="px-4 py-3">Status</th>
            <th className="px-4 py-3">Prazo da Secom</th>
            <th className="px-4 py-3">Data</th>
            <th className="px-4 py-3">Chegou</th>
          </tr>
        </thead>
        <tbody>
          {ordem.map((p) => (
            <tr key={p.id} className="border-b border-areia-100 last:border-0 hover:bg-areia-50 dark:border-areia-800 dark:hover:bg-areia-800/50">
              <td className="max-w-xs px-4 py-3">
                <Link to={`/pautas/${p.id}`} className="font-bold hover:underline">
                  {p.titulo}
                </Link>
                <span className="block text-xs text-areia-400">{p.protocolo}</span>
              </td>
              <td className="px-4 py-3">
                <SecretariaChip secretaria={p.secretaria} />
              </td>
              <td className="px-4 py-3">
                <StatusSelo status={p.status} />
              </td>
              <td className="px-4 py-3">
                <SlaSelo sla={p.sla} compacto />
              </td>
              <td className="px-4 py-3">{p.dataEvento ? dataCurta(p.dataEvento) : '—'}</td>
              <td className="px-4 py-3 text-areia-500">{relativo(p.criadaEm)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export default function Quadro() {
  const [busca, setBusca] = useState('')
  const [secretariaId, setSecretariaId] = useState<number | undefined>()
  const [soUrgentes, setSoUrgentes] = useState(false)
  const [visao, setVisao] = useState<'quadro' | 'lista'>('quadro')
  const [arrastando, setArrastando] = useState<PautaResumo | null>(null)
  const [dialogo, setDialogo] = useState<{ pauta: PautaResumo; tipo: TipoDialogo } | null>(null)
  const { data, isPending, error, refetch } = usePautas({ busca, secretariaId, recentesDias: 30 })
  const secretarias = useSecretarias()
  const toast = useToast()
  const qc = useQueryClient()

  const sensores = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 8 } }),
    useSensor(TouchSensor, { activationConstraint: { delay: 220, tolerance: 6 } }),
    useSensor(KeyboardSensor),
  )

  const pautas = useMemo(() => {
    const lista = (data?.itens ?? []).filter((p) => p.status !== 'ARQUIVADA')
    return soUrgentes ? lista.filter((p) => p.sla.estado === 'ATRASADA' || p.sla.estado === 'ATENCAO') : lista
  }, [data, soUrgentes])

  const porColuna = useMemo(() => {
    const m = new Map<StatusPauta, PautaResumo[]>()
    for (const c of COLUNAS) m.set(c.status, ordenar(c.status, pautas.filter((p) => p.status === c.status)))
    return m
  }, [pautas])

  const aoComecar = (e: DragStartEvent) => setArrastando((e.active.data.current as { pauta: PautaResumo }).pauta)

  const aoSoltar = async (e: DragEndEvent) => {
    setArrastando(null)
    const pauta = (e.active.data.current as { pauta: PautaResumo }).pauta
    const destino = e.over?.id as Destino | undefined
    if (!destino || destino === pauta.status) return
    const t = transicao(pauta.status, destino)
    if (!t) {
      toast.erro('Movimento não permitido', `De "${ROTULO_STATUS[pauta.status]}" a pauta não pode ir para "${destino === 'ARQUIVAR' ? 'Arquivadas' : ROTULO_STATUS[destino]}".`)
      return
    }
    if (t === 'analisar') {
      try {
        await enviar(`/pautas/${pauta.id}/analise`)
        qc.invalidateQueries({ queryKey: ['pautas'] })
        toast.sucesso('Você assumiu a análise', pauta.titulo)
      } catch (err) {
        toast.erro('Não foi possível mover', err instanceof ErroApi ? err.message : undefined)
      }
      return
    }
    setDialogo({ pauta, tipo: t })
  }

  return (
    <div className="animate-entrar">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="sobretitulo">Secom</p>
          <h1 className="titulo-pagina">Quadro de pautas</h1>
          <p className="mt-1 text-areia-600 dark:text-areia-400">Arraste os cartões para decidir. O mais urgente fica sempre no topo.</p>
        </div>
        <div className="inline-flex rounded-xl bg-areia-100 p-1 dark:bg-areia-800" role="group" aria-label="Visualização">
          {(['quadro', 'lista'] as const).map((v) => (
            <button
              key={v}
              type="button"
              aria-pressed={visao === v}
              onClick={() => setVisao(v)}
              className={clsx('inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-bold', visao === v ? 'bg-white shadow-sm dark:bg-areia-900' : 'text-areia-500')}
            >
              {v === 'quadro' ? <LayoutGrid className="h-4 w-4" /> : <List className="h-4 w-4" />}
              {v === 'quadro' ? 'Quadro' : 'Lista'}
            </button>
          ))}
        </div>
      </div>

      <div className="mt-4">
        <ConviteAvisos texto="Receba no celular cada nova sugestão e cada resposta das secretarias, para não deixar o prazo de 2 dias úteis estourar." />
      </div>

      <div className="mt-6">{data ? <Resumo pautas={pautas} /> : <Esqueleto className="h-20" />}</div>

      <div className="mt-4 flex flex-wrap items-center gap-2">
        <label className="relative min-w-56 flex-1 sm:max-w-xs">
          <span className="sr-only">Buscar</span>
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-areia-400" />
          <input className="campo pl-9" placeholder="Buscar pauta ou protocolo" value={busca} onChange={(e) => setBusca(e.target.value)} />
        </label>
        <label className="sr-only" htmlFor="filtro-secretaria">
          Secretaria
        </label>
        <select
          id="filtro-secretaria"
          className="campo w-auto"
          value={secretariaId ?? ''}
          onChange={(e) => setSecretariaId(e.target.value ? Number(e.target.value) : undefined)}
        >
          <option value="">Todas as secretarias</option>
          {secretarias.data?.map((s) => (
            <option key={s.id} value={s.id}>
              {s.nome}
            </option>
          ))}
        </select>
        <label className="inline-flex cursor-pointer items-center gap-2 rounded-xl px-3 py-2 text-sm font-semibold hover:bg-areia-100 dark:hover:bg-areia-800">
          <input type="checkbox" className="h-4 w-4 accent-lagoa-700" checked={soUrgentes} onChange={(e) => setSoUrgentes(e.target.checked)} />
          Só urgentes
        </label>
      </div>

      {error && (
        <div className="mt-5">
          <ErroCarga erro={error} tentar={refetch} />
        </div>
      )}

      {visao === 'lista' && data && (
        <div className="mt-5">
          <Tabela pautas={pautas} />
        </div>
      )}

      {visao === 'quadro' && (
        <DndContext sensors={sensores} onDragStart={aoComecar} onDragEnd={aoSoltar} onDragCancel={() => setArrastando(null)}>
          <div className="-mx-4 mt-5 flex snap-x gap-3 overflow-x-auto px-4 pb-4 sm:mx-0 sm:px-0">
            {COLUNAS.map((c) => {
              const lista = porColuna.get(c.status) ?? []
              return (
                <Coluna
                  key={c.status}
                  id={c.status}
                  titulo={c.titulo}
                  dica={c.dica}
                  total={lista.length}
                  ativa={Boolean(arrastando)}
                  valida={Boolean(arrastando && transicao(arrastando.status, c.status))}
                >
                  {isPending && <Esqueleto className="h-28" />}
                  {lista.map((p) => (
                    <Arrastavel key={p.id} pauta={p} />
                  ))}
                  {!isPending && lista.length === 0 && <p className="px-1 py-6 text-center text-xs text-areia-400">Nada aqui</p>}
                </Coluna>
              )
            })}
          </div>
          <ZonaArquivar ativa={Boolean(arrastando)} valida={Boolean(arrastando && transicao(arrastando.status, 'ARQUIVAR'))} />
          <DragOverlay>{arrastando && <div className="rotate-2 scale-105"><CartaoPauta pauta={arrastando} mostrarStatus={false} /></div>}</DragOverlay>
        </DndContext>
      )}

      {dialogo && <DialogosAcao pauta={dialogo.pauta} tipo={dialogo.tipo} aoFechar={() => setDialogo(null)} />}
    </div>
  )
}
