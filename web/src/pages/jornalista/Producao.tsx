import { useState } from 'react'
import { Link } from 'react-router-dom'
import { CalendarDays, CheckCircle2, ChevronRight, MapPin, Newspaper, Send } from 'lucide-react'
import { useMe } from '@/auth/AuthProvider'
import { usePautas } from '@/hooks/consultas'
import { ConviteAvisos } from '@/components/AvisosNoCelular'
import { ErroCarga, ListaCarregando, Vazio } from '@/components/Estados'
import { DialogosAcao } from '@/components/pauta/DialogosAcao'
import { SecretariaChip, SigilosaSelo } from '@/components/Selos'
import { dataLonga, hojeIso, hora, relativo } from '@/lib/formato'
import type { PautaResumo } from '@/lib/tipos'

function quandoTexto(p: PautaResumo): string {
  if (!p.dataEvento) return 'Sem data marcada'
  const hoje = hojeIso()
  if (p.dataEvento === hoje) return `Hoje${p.horaEvento ? `, ${hora(p.horaEvento)}` : ''}`
  return `${dataLonga(p.dataEvento)}${p.horaEvento ? `, ${hora(p.horaEvento)}` : ''}`
}

export default function Producao() {
  const me = useMe()
  const emProducao = usePautas({ status: ['EM_PRODUCAO'] })
  const publicadas = usePautas({ status: ['PUBLICADA'], recentesDias: 30 })
  const [publicando, setPublicando] = useState<PautaResumo | null>(null)

  const fila = [...(emProducao.data?.itens ?? [])].sort((a, b) => (a.dataEvento ?? '9999').localeCompare(b.dataEvento ?? '9999'))

  return (
    <div className="animate-entrar">
      <p className="sobretitulo">Jornalista</p>
      <h1 className="titulo-pagina">Olá, {me.nome.split(' ')[0]}</h1>
      <p className="mt-1 text-areia-600 dark:text-areia-400">
        {fila.length > 0
          ? `Você tem ${fila.length} pauta${fila.length > 1 ? 's' : ''} em produção. Tudo o que precisa para escrever está na ficha.`
          : 'Quando um editor atribuir uma pauta a você, ela aparece aqui na hora.'}
      </p>

      <div className="mt-4">
        <ConviteAvisos texto="Receba no celular quando um editor passar uma pauta para você, mesmo com o sistema fechado." />
      </div>

      <div className="mt-6 grid gap-4 md:grid-cols-2">
        {emProducao.isPending && <ListaCarregando linhas={2} />}
        {emProducao.error && <ErroCarga erro={emProducao.error} tentar={emProducao.refetch} />}
        {emProducao.data && fila.length === 0 && (
          <div className="md:col-span-2">
            <Vazio titulo="Nenhuma pauta em produção" texto="Respire. Quando chegar algo novo você recebe uma notificação." icone={<Newspaper className="h-6 w-6" />} />
          </div>
        )}
        {fila.map((p) => (
          <article key={p.id} className="cartao flex flex-col p-5">
            <div className="flex items-center justify-between gap-2">
              <SecretariaChip secretaria={p.secretaria} nome />
              {p.sigilosa && <SigilosaSelo ate={p.embargoAte} />}
            </div>
            <h2 className="mt-2 text-lg font-extrabold leading-snug">{p.titulo}</h2>
            <div className="mt-3 grid gap-1.5 text-sm text-areia-700 dark:text-areia-300">
              <p className="flex items-center gap-2">
                <CalendarDays className="h-4 w-4 text-areia-400" /> <strong>{quandoTexto(p)}</strong>
              </p>
              {p.local && (
                <p className="flex items-center gap-2">
                  <MapPin className="h-4 w-4 shrink-0 text-areia-400" /> {p.local}
                </p>
              )}
            </div>
            <div className="mt-auto flex gap-2 pt-5">
              <Link to={`/pautas/${p.id}`} className="btn-secundario flex-1">
                Abrir ficha <ChevronRight className="h-4 w-4" />
              </Link>
              <button type="button" className="btn-primario flex-1" onClick={() => setPublicando(p)}>
                <Send className="h-4 w-4" /> Publicada
              </button>
            </div>
          </article>
        ))}
      </div>

      {(publicadas.data?.itens.length ?? 0) > 0 && (
        <section className="mt-10">
          <h2 className="text-lg font-extrabold">Publicadas nos últimos 30 dias</h2>
          <ul className="mt-3 divide-y divide-areia-200 overflow-hidden rounded-2xl border border-areia-200 bg-white dark:divide-areia-800 dark:border-areia-800 dark:bg-areia-900">
            {publicadas.data!.itens.map((p) => (
              <li key={p.id}>
                <Link to={`/pautas/${p.id}`} className="flex items-center gap-3 px-4 py-3 hover:bg-areia-50 dark:hover:bg-areia-800">
                  <CheckCircle2 className="h-5 w-5 shrink-0 text-emerald-600" />
                  <span className="min-w-0 flex-1">
                    <span className="block truncate font-semibold">{p.titulo}</span>
                    <span className="text-xs text-areia-500">
                      {p.secretaria.sigla} · {p.publicadaEm && relativo(p.publicadaEm)}
                    </span>
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}

      {publicando && <DialogosAcao pauta={publicando} tipo="publicar" aoFechar={() => setPublicando(null)} />}
    </div>
  )
}
