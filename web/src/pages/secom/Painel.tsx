import { useState, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { AlertOctagon, ChevronLeft, ChevronRight, Download, FileText, Hourglass, Inbox, RotateCcw, Sparkles } from 'lucide-react'
import { useMe } from '@/auth/AuthProvider'
import { useRelatorio } from '@/hooks/consultas'
import { AtividadeDiaria, Cartao, Kpi, Meta, RankingSecretarias } from '@/components/Graficos'
import { ErroCarga, Esqueleto } from '@/components/Estados'
import { Dialogo } from '@/components/Dialogo'
import { useToast } from '@/components/Toast'
import { enviar } from '@/lib/api'
import { ROTULO_MOTIVO } from '@/lib/rotulos'
import { nomeMes } from '@/lib/formato'
import { baixarCsv, relatorioEmCsv } from '@/lib/planilha'

function mesAtual(): string {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

function deslocar(mes: string, delta: number): string {
  const [a, m] = mes.split('-').map(Number)
  const d = new Date(a, m - 1 + delta, 1)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

export default function Painel() {
  const me = useMe()
  const [mes, setMes] = useState(mesAtual)
  const { data: r, error, refetch, isFetching } = useRelatorio(mes)
  const ehMesAtual = mes === mesAtual()

  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="sobretitulo">Painel da Secom</p>
          <h1 className="titulo-pagina">Como estamos indo</h1>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <div className="flex items-center rounded-xl border border-areia-200 bg-white dark:border-areia-700 dark:bg-areia-900" aria-busy={isFetching}>
            <button type="button" className="btn-fantasma" onClick={() => setMes((m) => deslocar(m, -1))} aria-label="Mês anterior">
              <ChevronLeft className="h-4 w-4" />
            </button>
            <span className="min-w-[9.5rem] text-center text-sm font-bold" aria-live="polite">
              {nomeMes(mes)}
            </span>
            <button type="button" className="btn-fantasma" onClick={() => setMes((m) => deslocar(m, 1))} disabled={ehMesAtual} aria-label="Próximo mês">
              <ChevronRight className="h-4 w-4" />
            </button>
          </div>
          <button
            type="button"
            className="btn-secundario"
            disabled={!r}
            onClick={() => r && baixarCsv(`relatorio-secom-${mes}.csv`, relatorioEmCsv(r))}
          >
            <Download className="h-4 w-4" /> Planilha
          </button>
          <Link to={`/painel/relatorio?mes=${mes}`} className="btn-primario">
            <FileText className="h-4 w-4" /> Relatório para o prefeito
          </Link>
        </div>
      </header>

      {error && !r ? (
        <ErroCarga erro={error} tentar={() => refetch()} />
      ) : !r ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {Array.from({ length: 4 }, (_, i) => (
            <Esqueleto key={i} className="h-32" />
          ))}
          <Esqueleto className="h-72 sm:col-span-2 lg:col-span-4" />
        </div>
      ) : (
        <>
          {ehMesAtual && (
            <section aria-label="Situação agora" className="grid gap-3 sm:grid-cols-3">
              <Agora icone={<Inbox className="h-5 w-5" />} valor={r.pendenciasAgora.aguardandoSecom} rotulo="esperando resposta da Secom" link="/quadro" />
              <Agora
                icone={<AlertOctagon className="h-5 w-5" />}
                valor={r.pendenciasAgora.atrasadasAgora}
                rotulo="com prazo de 2 dias úteis estourado"
                link="/quadro"
                alerta={r.pendenciasAgora.atrasadasAgora > 0}
              />
              <Agora icone={<Hourglass className="h-5 w-5" />} valor={r.pendenciasAgora.aguardandoSecretarias} rotulo="esperando resposta das secretarias" link="/quadro" />
            </section>
          )}

          <section aria-label="Indicadores do mês" className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Kpi rotulo="Sugestões recebidas" valor={r.indicadores.recebidas} anterior={r.mesAnterior.recebidas} />
            <Kpi rotulo="Matérias publicadas" valor={r.indicadores.publicadas} anterior={r.mesAnterior.publicadas} />
            <Kpi rotulo="Respondidas em até 2 dias úteis" valor={r.indicadores.percentualSla} anterior={r.mesAnterior.percentualSla} sufixo="%" />
            <Kpi
              rotulo="Tempo médio de resposta"
              valor={r.indicadores.horasUteisMediasResposta}
              anterior={r.mesAnterior.horasUteisMediasResposta}
              sufixo="h"
              melhorQuandoSobe={false}
              ajuda="úteis · vs. mês anterior"
            />
          </section>

          <div className="grid gap-6 lg:grid-cols-3">
            <Cartao titulo="Destaques do mês" className="lg:col-span-1">
              <ul className="space-y-3">
                {r.destaques.map((d) => (
                  <li key={d} className="flex gap-2 text-sm leading-relaxed">
                    <Sparkles className="mt-0.5 h-4 w-4 shrink-0 text-sol-500" aria-hidden />
                    <span>{d}</span>
                  </li>
                ))}
              </ul>
            </Cartao>
            <Cartao titulo="Metas" subtitulo="Referência: 80%" className="lg:col-span-2">
              <div className="grid gap-6 sm:grid-cols-2">
                <Meta
                  rotulo="Secom respondeu no prazo"
                  valor={r.indicadores.percentualSla}
                  detalhe={`${r.indicadores.respondidasNoPrazo} de ${r.indicadores.respondidas} respondidas em até 2 dias úteis (o tempo esperando a secretaria não conta).`}
                />
                <Meta
                  rotulo="Eventos enviados com antecedência"
                  valor={r.indicadores.percentualAntecedencia}
                  detalhe={`${r.indicadores.eventosComAntecedencia} de ${r.indicadores.eventos} eventos sugeridos com 5 dias úteis ou mais.`}
                />
              </div>
            </Cartao>
          </div>

          <Cartao titulo="Atividade dia a dia" subtitulo={nomeMes(mes)}>
            <AtividadeDiaria dias={r.dias} />
          </Cartao>

          <Cartao titulo="Secretarias" subtitulo="Ordenadas por matérias publicadas">
            <div className="overflow-x-auto">
              <RankingSecretarias linhas={r.secretarias} />
            </div>
          </Cartao>

          <div className="grid gap-6 md:grid-cols-2">
            <Cartao titulo="Matérias por jornalista">
              {r.jornalistas.length === 0 ? (
                <p className="text-sm text-areia-500">Nenhuma matéria publicada no mês.</p>
              ) : (
                <ul className="space-y-2">
                  {r.jornalistas.map((j) => (
                    <li key={j.jornalista.id} className="flex items-center justify-between gap-3 text-sm">
                      <span className="font-semibold">{j.jornalista.nome}</span>
                      <span className="tabular-nums text-areia-600 dark:text-areia-300">{j.publicadas}</span>
                    </li>
                  ))}
                </ul>
              )}
            </Cartao>
            <Cartao titulo="Por que não viraram matéria" subtitulo={`${r.indicadores.arquivadas} arquivadas · ${r.indicadores.canceladas} canceladas pela secretaria`}>
              {r.motivosArquivamento.length === 0 ? (
                <p className="text-sm text-areia-500">Nenhuma sugestão arquivada no mês.</p>
              ) : (
                <ul className="space-y-2">
                  {r.motivosArquivamento.map((m) => (
                    <li key={m.categoria} className="flex items-center justify-between gap-3 text-sm">
                      <span>{ROTULO_MOTIVO[m.categoria]}</span>
                      <span className="tabular-nums font-semibold">{m.total}</span>
                    </li>
                  ))}
                </ul>
              )}
            </Cartao>
          </div>

          {me.papel === 'GESTOR' && <RestaurarDemo />}
        </>
      )}
    </div>
  )
}

function Agora({ icone, valor, rotulo, link, alerta = false }: { icone: ReactNode; valor: number; rotulo: string; link: string; alerta?: boolean }) {
  return (
    <Link
      to={link}
      className={
        alerta
          ? 'flex items-center gap-3 rounded-2xl border border-red-200 bg-red-50 p-4 text-red-900 transition hover:brightness-95 dark:border-red-900 dark:bg-red-950 dark:text-red-100'
          : 'flex items-center gap-3 rounded-2xl border border-areia-200 bg-white p-4 transition hover:border-lagoa-300 dark:border-areia-700 dark:bg-areia-900'
      }
    >
      <span className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-black/5 dark:bg-white/10">{icone}</span>
      <span>
        <span className="block text-2xl font-extrabold leading-none tabular-nums">{valor}</span>
        <span className="text-sm">{rotulo}</span>
      </span>
    </Link>
  )
}

function RestaurarDemo() {
  const [aberto, setAberto] = useState(false)
  const [enviando, setEnviando] = useState(false)
  const toast = useToast()
  const qc = useQueryClient()

  async function restaurar() {
    setEnviando(true)
    try {
      await enviar('/demo/restauracao')
      toast.sucesso('Restaurando a demonstração', 'Os dados voltam ao estado inicial em alguns segundos.')
      setAberto(false)
      setTimeout(() => qc.invalidateQueries(), 8000)
    } catch (e) {
      toast.erro('Não foi possível restaurar', e instanceof Error ? e.message : undefined)
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="nao-imprimir flex justify-end">
      <button type="button" className="btn-fantasma text-xs text-areia-500" onClick={() => setAberto(true)}>
        <RotateCcw className="h-3.5 w-3.5" /> Restaurar dados de demonstração
      </button>
      <Dialogo aberto={aberto} aoFechar={() => setAberto(false)} titulo="Restaurar a demonstração?">
        <p className="text-sm text-areia-600 dark:text-areia-300">Todas as pautas, conversas e notificações voltam ao estado inicial. Use antes de uma apresentação.</p>
        <div className="mt-6 flex justify-end gap-2">
          <button type="button" className="btn-secundario" onClick={() => setAberto(false)}>
            Cancelar
          </button>
          <button type="button" className="btn-perigo" onClick={restaurar} disabled={enviando}>
            Restaurar agora
          </button>
        </div>
      </Dialogo>
    </div>
  )
}
