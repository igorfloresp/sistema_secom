import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { MessageCircleQuestion, Plus, Search } from 'lucide-react'
import clsx from 'clsx'
import { useMe } from '@/auth/AuthProvider'
import { usePautas } from '@/hooks/consultas'
import { ConviteAvisos } from '@/components/AvisosNoCelular'
import { ErroCarga, ListaCarregando, Vazio } from '@/components/Estados'
import { Progresso } from '@/components/pauta/Progresso'
import { SecretariaChip } from '@/components/Selos'
import { STATUS_PARA_SECRETARIA } from '@/lib/rotulos'
import { dataLonga, prazo, relativo } from '@/lib/formato'
import type { PautaResumo, StatusPauta } from '@/lib/tipos'

type Aba = 'andamento' | 'publicadas' | 'arquivadas'

const ABAS: { id: Aba; rotulo: string; status: StatusPauta[] }[] = [
  { id: 'andamento', rotulo: 'Em andamento', status: ['NOVA', 'EM_ANALISE', 'AGUARDANDO_SECRETARIA', 'EM_PRODUCAO'] },
  { id: 'publicadas', rotulo: 'Publicadas', status: ['PUBLICADA'] },
  { id: 'arquivadas', rotulo: 'Arquivadas', status: ['ARQUIVADA'] },
]

function saudacao() {
  const h = new Date().getHours()
  return h < 12 ? 'Bom dia' : h < 18 ? 'Boa tarde' : 'Boa noite'
}

function Linha({ p }: { p: PautaResumo }) {
  const explicacao =
    p.status === 'NOVA' || p.status === 'EM_ANALISE'
      ? p.sla.prazo
        ? `Resposta da Secom até ${prazo(p.sla.prazo)}`
        : STATUS_PARA_SECRETARIA[p.status]
      : p.status === 'EM_PRODUCAO' && p.jornalista
        ? `Em produção com ${p.jornalista.nome}`
        : p.status === 'PUBLICADA' && p.publicadaEm
          ? `Publicada ${relativo(p.publicadaEm)} · toque para compartilhar`
          : STATUS_PARA_SECRETARIA[p.status]

  return (
    <Link
      to={`/pautas/${p.id}`}
      className={clsx(
        'cartao block p-4 transition hover:border-lagoa-300 hover:shadow-flutuante sm:p-5',
        p.status === 'AGUARDANDO_SECRETARIA' && 'border-amber-300 ring-2 ring-amber-100 dark:border-amber-700 dark:ring-amber-950',
      )}
    >
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-[11px] font-semibold text-areia-400">
            {p.protocolo} · enviada {relativo(p.criadaEm)}
          </p>
          <p className="mt-0.5 font-bold leading-snug">{p.titulo}</p>
          <p className="mt-1 text-sm text-areia-600 dark:text-areia-400">{explicacao}</p>
        </div>
        {p.dataEvento && (
          <div className="shrink-0 rounded-xl bg-areia-100 px-2.5 py-1.5 text-center dark:bg-areia-800">
            <p className="text-[10px] font-bold uppercase text-areia-500">Data</p>
            <p className="text-sm font-extrabold">{dataLonga(p.dataEvento)}</p>
          </div>
        )}
      </div>
      <div className="mt-4">
        <Progresso status={p.status} />
      </div>
    </Link>
  )
}

export default function MinhasPautas() {
  const me = useMe()
  const [aba, setAba] = useState<Aba>('andamento')
  const [busca, setBusca] = useState('')
  const status = ABAS.find((a) => a.id === aba)!.status
  const { data, isPending, error, refetch } = usePautas({ status, busca, recentesDias: 3650 })
  const pendentes = usePautas({ status: ['AGUARDANDO_SECRETARIA'] })

  const ordenadas = useMemo(() => {
    const lista = data?.itens ?? []
    // Quem espera resposta da assessora vem primeiro.
    return [...lista].sort((a, b) => Number(b.status === 'AGUARDANDO_SECRETARIA') - Number(a.status === 'AGUARDANDO_SECRETARIA'))
  }, [data])

  const nPendentes = pendentes.data?.total ?? 0

  return (
    <div className="animate-entrar">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          {me.secretaria && <SecretariaChip secretaria={me.secretaria} nome />}
          <h1 className="titulo-pagina mt-1">
            {saudacao()}, {me.nome.split(' ')[0]}
          </h1>
          <p className="mt-1 text-areia-600 dark:text-areia-400">Acompanhe as pautas da sua secretaria, da sugestão ao link publicado.</p>
        </div>
        <Link to="/nova" className="btn-primario hidden sm:inline-flex">
          <Plus className="h-4 w-4" /> Sugerir pauta
        </Link>
      </div>

      <div className="mt-4">
        <ConviteAvisos texto="Receba no celular quando a Secom fizer uma pergunta, aprovar ou publicar a matéria, com o link para compartilhar." />
      </div>

      {nPendentes > 0 && (
        <div className="mt-6 flex items-center gap-3 rounded-2xl bg-amber-50 p-4 text-amber-950 ring-1 ring-amber-200 dark:bg-amber-950 dark:text-amber-100 dark:ring-amber-800">
          <MessageCircleQuestion className="h-6 w-6 shrink-0" />
          <p className="text-sm">
            <strong>
              {nPendentes} pauta{nPendentes > 1 ? 's precisam' : ' precisa'} da sua resposta.
            </strong>{' '}
            Enquanto você não responde, o prazo da Secom fica pausado.
          </p>
        </div>
      )}

      <div className="mt-6 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div role="tablist" aria-label="Filtrar pautas" className="inline-flex rounded-xl bg-areia-100 p-1 dark:bg-areia-800">
          {ABAS.map((a) => (
            <button
              key={a.id}
              role="tab"
              type="button"
              aria-selected={aba === a.id}
              onClick={() => setAba(a.id)}
              className={clsx(
                'rounded-lg px-3 py-1.5 text-sm font-bold transition',
                aba === a.id ? 'bg-white text-areia-900 shadow-sm dark:bg-areia-900 dark:text-white' : 'text-areia-600 dark:text-areia-300',
              )}
            >
              {a.rotulo}
            </button>
          ))}
        </div>
        <label className="relative sm:w-72">
          <span className="sr-only">Buscar</span>
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-areia-400" />
          <input className="campo pl-9" placeholder="Buscar por título ou protocolo" value={busca} onChange={(e) => setBusca(e.target.value)} />
        </label>
      </div>

      <div className="mt-5 grid gap-3">
        {isPending && <ListaCarregando />}
        {error && <ErroCarga erro={error} tentar={refetch} />}
        {data && ordenadas.length === 0 && (
          <Vazio
            titulo={busca ? 'Nada encontrado' : aba === 'andamento' ? 'Nenhuma pauta em andamento' : 'Nada por aqui ainda'}
            texto={aba === 'andamento' ? 'Tem uma ação, evento ou serviço para divulgar? Sugira para a Secom em menos de 2 minutos.' : undefined}
            acao={
              aba === 'andamento' && (
                <Link to="/nova" className="btn-primario">
                  <Plus className="h-4 w-4" /> Sugerir pauta
                </Link>
              )
            }
          />
        )}
        {ordenadas.map((p) => (
          <div key={p.id} className="animate-entrar">
            <Linha p={p} />
          </div>
        ))}
      </div>

      {/* Botão flutuante no celular: a assessora manda pauta "entre uma reunião e outra". */}
      <Link
        to="/nova"
        className="fixed bottom-24 right-5 z-20 flex h-14 w-14 items-center justify-center rounded-full bg-sol-500 text-white shadow-flutuante transition active:scale-95 sm:hidden"
        aria-label="Sugerir nova pauta"
      >
        <Plus className="h-7 w-7" />
      </Link>
    </div>
  )
}
