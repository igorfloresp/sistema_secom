import { useState, type FormEvent, type ReactNode } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import {
  Archive, ArrowLeft, CalendarDays, CheckCircle2, ClipboardCopy, Clock3, Eye, Link2, MapPin, MessageCircle, MessageCircleQuestion, Pencil, Phone,
  Send, Shuffle, Swords, UserRound, Users, XCircle,
} from 'lucide-react'
import { useMe } from '@/auth/AuthProvider'
import { useAcoesPauta, usePauta } from '@/hooks/consultas'
import { ErroCarga, Girando, ListaCarregando } from '@/components/Estados'
import { useToast } from '@/components/Toast'
import { Compartilhar } from '@/components/pauta/Compartilhar'
import { Conversa } from '@/components/pauta/Conversa'
import { DialogosAcao, type TipoDialogo } from '@/components/pauta/DialogosAcao'
import { LinhaDoTempo } from '@/components/pauta/LinhaDoTempo'
import { Progresso } from '@/components/pauta/Progresso'
import { ForaDoPrazoSelo, SecretariaChip, SigilosaSelo, SlaSelo, StatusSelo, TipoIcone } from '@/components/Selos'
import { ErroApi } from '@/lib/api'
import { dataCompleta, dataLonga, duracao, hora, prazo, telefoneDigitos } from '@/lib/formato'
import { ROTULO_MOTIVO, ROTULO_TIPO, STATUS_PARA_SECRETARIA } from '@/lib/rotulos'
import type { PautaDetalhe } from '@/lib/tipos'

function Info({ icone, rotulo, children }: { icone: ReactNode; rotulo: string; children: ReactNode }) {
  return (
    <div className="flex gap-3">
      <span className="mt-0.5 text-areia-400">{icone}</span>
      <div className="min-w-0">
        <p className="text-xs font-bold uppercase tracking-wide text-areia-500">{rotulo}</p>
        <div className="mt-0.5 text-[15px]">{children}</div>
      </div>
    </div>
  )
}

/** Transforma URLs em links clicáveis (sem HTML injetado: só texto e <a>). */
function ComLinks({ texto }: { texto: string }) {
  const partes = texto.split(/(https?:\/\/[^\s]+)/g)
  return (
    <>
      {partes.map((p, i) =>
        /^https?:\/\//.test(p) ? (
          <a key={i} href={p} target="_blank" rel="noopener noreferrer" className="break-all font-semibold text-lagoa-700 underline underline-offset-2 dark:text-lagoa-300">
            {p}
          </a>
        ) : (
          <span key={i}>{p}</span>
        ),
      )}
    </>
  )
}

function fichaEmTexto(d: PautaDetalhe): string {
  const r = d.resumo
  return [
    `${r.protocolo} — ${r.titulo}`,
    `Secretaria: ${r.secretaria.nome}`,
    r.dataEvento ? `Quando: ${dataCompleta(r.dataEvento)}${r.horaEvento ? ` às ${hora(r.horaEvento)}` : ''}` : null,
    r.local ? `Onde: ${r.local}` : null,
    `Porta-voz: ${d.portaVozNome} (${d.portaVozCargo})`,
    `Contato: ${d.contatoNome} — ${d.contatoTelefone}`,
    d.publicoAlvo ? `Público: ${d.publicoAlvo}` : null,
    '',
    d.descricao,
    d.materiais ? `\nMateriais: ${d.materiais}` : null,
    d.orientacaoEditorial ? `\nOrientação do editor: ${d.orientacaoEditorial}` : null,
  ]
    .filter((l) => l !== null)
    .join('\n')
}

function CaixaTexto({ rotulo, placeholder, botao, aoEnviar, carregando }: { rotulo: string; placeholder: string; botao: string; aoEnviar: (t: string) => Promise<unknown>; carregando: boolean }) {
  const [texto, setTexto] = useState('')
  const [erro, setErro] = useState<string | null>(null)
  const enviar = async (e: FormEvent) => {
    e.preventDefault()
    setErro(null)
    try {
      await aoEnviar(texto)
      setTexto('')
    } catch (err) {
      setErro(err instanceof ErroApi ? err.message : 'Não foi possível enviar.')
    }
  }
  return (
    <form onSubmit={enviar} className="mt-4">
      <label className="sr-only" htmlFor={`caixa-${botao}`}>
        {rotulo}
      </label>
      <textarea id={`caixa-${botao}`} rows={3} className="campo" placeholder={placeholder} value={texto} maxLength={3000} onChange={(e) => setTexto(e.target.value)} />
      {erro && <p className="mt-1 text-sm text-red-600">{erro}</p>}
      <div className="mt-2 flex justify-end">
        <button type="submit" className="btn-primario" disabled={!texto.trim() || carregando}>
          {carregando ? <Girando /> : <Send className="h-4 w-4" />} {botao}
        </button>
      </div>
    </form>
  )
}

export default function DetalhePauta() {
  const { id = '' } = useParams()
  const me = useMe()
  const navigate = useNavigate()
  const toast = useToast()
  const { data: d, error, refetch } = usePauta(id)
  const acoes = useAcoesPauta(id)
  const [dialogo, setDialogo] = useState<TipoDialogo | null>(null)

  if (error && !d) {
    if (error instanceof ErroApi && error.status === 404) {
      return (
        <div className="py-16 text-center">
          <p className="text-lg font-bold">Pauta não encontrada</p>
          <p className="mt-1 text-sm text-areia-500">Ela não existe ou não está visível para o seu perfil.</p>
          <Link to="/" className="btn-secundario mt-6">
            Voltar ao início
          </Link>
        </div>
      )
    }
    return <ErroCarga erro={error} tentar={refetch} />
  }
  if (!d) return <ListaCarregando linhas={3} />

  const r = d.resumo
  const pode = (a: string) => d.acoes.includes(a as never)
  const ehSecretaria = me.papel === 'SECRETARIA'
  const ehSecom = !ehSecretaria
  const perguntaAberta = [...d.mensagens].reverse().find((m) => m.tipo === 'PERGUNTA')
  const wa = `https://wa.me/${telefoneDigitos(d.contatoTelefone)}`

  const copiarFicha = async () => {
    await navigator.clipboard.writeText(fichaEmTexto(d))
    toast.sucesso('Ficha copiada', 'Cole no seu editor de texto.')
  }

  return (
    <div className="animate-entrar">
      <button type="button" onClick={() => navigate(-1)} className="inline-flex items-center gap-1 text-sm font-semibold text-areia-500 hover:text-areia-800">
        <ArrowLeft className="h-4 w-4" /> Voltar
      </button>

      {/* Cabeçalho */}
      <header className="mt-3">
        <div className="flex flex-wrap items-center gap-2">
          <SecretariaChip secretaria={r.secretaria} nome />
          <span className="text-xs font-semibold text-areia-400">· {r.protocolo}</span>
          <span className="inline-flex items-center gap-1 text-xs font-semibold text-areia-500">
            · <TipoIcone tipo={r.tipo} className="h-3.5 w-3.5" /> {ROTULO_TIPO[r.tipo]}
          </span>
        </div>
        <h1 className="titulo-pagina mt-2 max-w-4xl">{r.titulo}</h1>
        <div className="mt-3 flex flex-wrap items-center gap-2">
          <StatusSelo status={r.status} />
          <SlaSelo sla={r.sla} />
          {r.foraDoPrazo && <ForaDoPrazoSelo dias={r.antecedenciaDiasUteis} />}
          {r.sigilosa && <SigilosaSelo ate={r.embargoAte} />}
        </div>
      </header>

      <div className="mt-6 grid gap-6 lg:grid-cols-[1fr_340px]">
        <div className="grid content-start gap-5">
          <div className="cartao p-5">
            <Progresso status={r.status} />
            {ehSecretaria && <p className="mt-4 text-center text-sm font-semibold text-areia-600 dark:text-areia-300">{STATUS_PARA_SECRETARIA[r.status]}</p>}
          </div>

          {/* A secretaria precisa responder */}
          {ehSecretaria && r.status === 'AGUARDANDO_SECRETARIA' && (
            <section className="rounded-2xl bg-amber-50 p-5 ring-1 ring-amber-200 dark:bg-amber-950 dark:ring-amber-800">
              <p className="flex items-center gap-2 font-extrabold text-amber-950 dark:text-amber-100">
                <MessageCircleQuestion className="h-5 w-5" /> A Secom precisa de uma resposta sua
              </p>
              {perguntaAberta && <p className="mt-2 rounded-xl bg-white p-3 text-[15px] dark:bg-areia-900">“{perguntaAberta.texto}”</p>}
              <CaixaTexto
                rotulo="Sua resposta"
                placeholder="Escreva a resposta. Se precisar corrigir data, local ou contato, use “Atualizar dados”."
                botao="Responder"
                carregando={acoes.responder.isPending}
                aoEnviar={async (t) => {
                  await acoes.responder.mutateAsync(t)
                  toast.sucesso('Resposta enviada', 'A pauta voltou para a análise da Secom.')
                }}
              />
            </section>
          )}

          {r.status === 'PUBLICADA' && r.linkPublicacao && <Compartilhar link={r.linkPublicacao} titulo={r.titulo} />}

          {r.status === 'ARQUIVADA' && (
            <section className="rounded-2xl bg-areia-100 p-5 dark:bg-areia-800">
              <p className="flex items-center gap-2 font-extrabold">
                <Archive className="h-5 w-5" /> {d.motivoCategoria ? ROTULO_MOTIVO[d.motivoCategoria] : 'Arquivada'}
              </p>
              {d.motivoArquivamento && <p className="mt-2 text-[15px]">{d.motivoArquivamento}</p>}
            </section>
          )}

          {/* Ficha da pauta */}
          <section className="cartao p-5 sm:p-6">
            <div className="flex items-center justify-between gap-2">
              <h2 className="text-base font-extrabold">Ficha da pauta</h2>
              {ehSecom && (
                <button type="button" onClick={copiarFicha} className="btn-fantasma text-xs">
                  <ClipboardCopy className="h-4 w-4" /> Copiar ficha
                </button>
              )}
            </div>
            <div className="mt-4 grid gap-4 sm:grid-cols-2">
              {r.dataEvento && (
                <Info icone={<CalendarDays className="h-5 w-5" />} rotulo="Quando">
                  <span className="font-bold">{dataLonga(r.dataEvento)}</span>
                  {r.horaEvento && <span> às {hora(r.horaEvento)}</span>}
                </Info>
              )}
              {r.local && (
                <Info icone={<MapPin className="h-5 w-5" />} rotulo="Onde">
                  {r.local}
                </Info>
              )}
              <Info icone={<UserRound className="h-5 w-5" />} rotulo="Quem fala">
                <span className="font-bold">{d.portaVozNome}</span>
                <span className="block text-sm text-areia-600 dark:text-areia-400">{d.portaVozCargo}</span>
              </Info>
              <Info icone={<Phone className="h-5 w-5" />} rotulo="Contato">
                <span className="font-bold">{d.contatoNome}</span>
                <span className="mt-1 flex flex-wrap gap-2">
                  <a href={`tel:+${telefoneDigitos(d.contatoTelefone)}`} className="inline-flex items-center gap-1 rounded-lg bg-areia-100 px-2 py-1 text-sm font-semibold dark:bg-areia-800">
                    <Phone className="h-3.5 w-3.5" /> {d.contatoTelefone}
                  </a>
                  <a href={wa} target="_blank" rel="noopener noreferrer" className="inline-flex items-center gap-1 rounded-lg bg-emerald-50 px-2 py-1 text-sm font-semibold text-emerald-800 dark:bg-emerald-950 dark:text-emerald-200">
                    <MessageCircle className="h-3.5 w-3.5" /> WhatsApp
                  </a>
                </span>
              </Info>
              {d.publicoAlvo && (
                <Info icone={<Users className="h-5 w-5" />} rotulo="Público">
                  {d.publicoAlvo}
                </Info>
              )}
              {d.materiais && (
                <Info icone={<Link2 className="h-5 w-5" />} rotulo="Materiais">
                  <ComLinks texto={d.materiais} />
                </Info>
              )}
            </div>
            <div className="mt-5 border-t border-areia-100 pt-5 dark:border-areia-800">
              <p className="text-xs font-bold uppercase tracking-wide text-areia-500">Descrição</p>
              <p className="mt-1 whitespace-pre-wrap text-[15px] leading-relaxed">
                <ComLinks texto={d.descricao} />
              </p>
            </div>
            {d.orientacaoEditorial && (
              <div className="mt-5 rounded-xl bg-lagoa-50 p-4 dark:bg-lagoa-950">
                <p className="text-xs font-bold uppercase tracking-wide text-lagoa-700 dark:text-lagoa-300">Orientação do editor</p>
                <p className="mt-1 text-[15px]">{d.orientacaoEditorial}</p>
              </div>
            )}
          </section>

          {/* Conversa */}
          <section className="cartao p-5 sm:p-6">
            <h2 className="mb-4 text-base font-extrabold">{ehSecom ? 'Conversa e notas internas' : 'Conversa com a Secom'}</h2>
            <Conversa mensagens={d.mensagens} meuId={me.id} />
            {pode('ANOTAR') && (
              <CaixaTexto
                rotulo="Nota interna"
                placeholder="Nota interna (a secretaria não vê)"
                botao="Anotar"
                carregando={acoes.anotar.isPending}
                aoEnviar={(t) => acoes.anotar.mutateAsync(t)}
              />
            )}
          </section>
        </div>

        {/* Lateral */}
        <aside className="grid content-start gap-5">
          {d.acoes.some((a) => a !== 'ANOTAR' && a !== 'RESPONDER') && (
            <section className="cartao p-5">
              <h2 className="text-base font-extrabold">O que fazer agora</h2>
              <div className="mt-4 grid gap-2">
                {pode('APROVAR') && (
                  <button type="button" className="btn-primario" onClick={() => setDialogo('aprovar')}>
                    <CheckCircle2 className="h-4 w-4" /> Aprovar e atribuir
                  </button>
                )}
                {pode('PUBLICAR') && (
                  <button type="button" className="btn-primario" onClick={() => setDialogo('publicar')}>
                    <Send className="h-4 w-4" /> Marcar como publicada
                  </button>
                )}
                {pode('INICIAR_ANALISE') && (
                  <button
                    type="button"
                    className="btn-secundario"
                    disabled={acoes.analisar.isPending}
                    onClick={() => acoes.analisar.mutate(undefined, { onSuccess: () => toast.sucesso('Você assumiu a análise') })}
                  >
                    <Eye className="h-4 w-4" /> Assumir análise
                  </button>
                )}
                {pode('PERGUNTAR') && (
                  <button type="button" className="btn-secundario" onClick={() => setDialogo('perguntar')}>
                    <MessageCircleQuestion className="h-4 w-4" /> Pedir informação
                  </button>
                )}
                {pode('REATRIBUIR') && (
                  <button type="button" className="btn-secundario" onClick={() => setDialogo('reatribuir')}>
                    <Shuffle className="h-4 w-4" /> Trocar jornalista
                  </button>
                )}
                {pode('EDITAR') && (
                  <Link to={`/pautas/${r.id}/editar`} className="btn-secundario">
                    <Pencil className="h-4 w-4" /> Atualizar dados
                  </Link>
                )}
                {pode('ARQUIVAR') && (
                  <button type="button" className="btn-fantasma text-red-700 dark:text-red-300" onClick={() => setDialogo('arquivar')}>
                    <Archive className="h-4 w-4" /> Arquivar
                  </button>
                )}
                {pode('CANCELAR') && (
                  <button type="button" className="btn-fantasma text-red-700 dark:text-red-300" onClick={() => setDialogo('cancelar')}>
                    <XCircle className="h-4 w-4" /> Cancelar sugestão
                  </button>
                )}
              </div>
            </section>
          )}

          {d.conflitos.length > 0 && (
            <section className="rounded-2xl bg-fuchsia-50 p-5 ring-1 ring-fuchsia-200 dark:bg-fuchsia-950 dark:ring-fuchsia-900">
              <h2 className="flex items-center gap-2 font-extrabold text-fuchsia-900 dark:text-fuchsia-100">
                <Swords className="h-5 w-5" /> Outros eventos no mesmo dia
              </h2>
              <ul className="mt-3 space-y-2">
                {d.conflitos.map((c) => (
                  <li key={c.id}>
                    <Link to={`/pautas/${c.id}`} className="block rounded-xl bg-white p-3 text-sm hover:ring-2 hover:ring-fuchsia-300 dark:bg-areia-900">
                      <span className="font-bold">{c.horaEvento ? hora(c.horaEvento) : '—'}</span> · {c.titulo}
                      <span className="mt-1 block">
                        <SecretariaChip secretaria={c.secretaria} />
                      </span>
                    </Link>
                  </li>
                ))}
              </ul>
            </section>
          )}

          <section className="cartao p-5">
            <h2 className="flex items-center gap-2 text-base font-extrabold">
              <Clock3 className="h-5 w-5 text-areia-400" /> Prazos
            </h2>
            <dl className="mt-3 space-y-2 text-sm">
              <div className="flex justify-between gap-3">
                <dt className="text-areia-500">Resposta da Secom</dt>
                <dd className="text-right font-semibold">
                  {r.sla.prazo ? `até ${prazo(r.sla.prazo)}` : d.respondidaEm ? `respondida em ${duracao(r.sla.consumidoSeg)}` : '—'}
                </dd>
              </div>
              <div className="flex justify-between gap-3">
                <dt className="text-areia-500">Tempo útil da Secom</dt>
                <dd className="font-semibold">{duracao(r.sla.consumidoSeg)}</dd>
              </div>
              <div className="flex justify-between gap-3">
                <dt className="text-areia-500">Parada com a secretaria</dt>
                <dd className="font-semibold">{d.tempoAguardandoSecretariaSeg > 0 ? duracao(d.tempoAguardandoSecretariaSeg) : '—'}</dd>
              </div>
              {r.antecedenciaDiasUteis != null && (
                <div className="flex justify-between gap-3">
                  <dt className="text-areia-500">Antecedência do evento</dt>
                  <dd className={r.foraDoPrazo ? 'font-bold text-sol-600' : 'font-semibold'}>
                    {r.antecedenciaDiasUteis} {r.antecedenciaDiasUteis === 1 ? 'dia útil' : 'dias úteis'}
                  </dd>
                </div>
              )}
              {r.jornalista && (
                <div className="flex justify-between gap-3">
                  <dt className="text-areia-500">Jornalista</dt>
                  <dd className="font-semibold">{r.jornalista.nome}</dd>
                </div>
              )}
            </dl>
            <p className="mt-3 text-xs text-areia-400">Prazos contados em dias úteis. O tempo com a secretaria não conta contra a Secom.</p>
          </section>

          <section className="cartao p-5">
            <h2 className="mb-4 text-base font-extrabold">Histórico</h2>
            <LinhaDoTempo eventos={d.eventos} />
          </section>
        </aside>
      </div>

      <DialogosAcao pauta={r} tipo={dialogo} aoFechar={() => setDialogo(null)} />
    </div>
  )
}
