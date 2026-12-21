import { useEffect, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { ArrowLeft, Printer } from 'lucide-react'
import { useRelatorio } from '@/hooks/consultas'
import { AtividadeDiaria, RankingSecretarias } from '@/components/Graficos'
import { ErroCarga, Girando } from '@/components/Estados'
import { Logo } from '@/components/Logo'
import { ROTULO_MOTIVO } from '@/lib/rotulos'
import { dataHora, nomeMes, pct } from '@/lib/formato'
import type { Indicadores } from '@/lib/tipos'

/** O relatório é um documento: sempre claro, na tela e no papel. */
function useTemaClaroEnquantoAberto() {
  useEffect(() => {
    const html = document.documentElement
    const estavaEscuro = html.classList.contains('dark')
    html.classList.remove('dark')
    return () => {
      if (estavaEscuro) html.classList.add('dark')
    }
  }, [])
}

function mesValido(m: string | null): string {
  if (m && /^\d{4}-(0[1-9]|1[0-2])$/.test(m)) return m
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

function variacao(atual?: number, anterior?: number, sufixo = ''): string {
  if (atual == null || anterior == null) return ''
  const d = Math.round(atual - anterior)
  if (d === 0) return 'igual ao mês anterior'
  const unidade = sufixo === '%' ? ' p.p.' : sufixo
  return `${d > 0 ? '+' : '−'}${Math.abs(d)}${unidade} vs. mês anterior`
}

export default function RelatorioPrefeito() {
  useTemaClaroEnquantoAberto()
  const [params] = useSearchParams()
  const mes = mesValido(params.get('mes'))
  const { data: r, error, refetch } = useRelatorio(mes)

  useEffect(() => {
    document.title = `Relatório Secom · ${nomeMes(mes)}`
    return () => {
      document.title = 'Pautas · Secom Lagoa Serena'
    }
  }, [mes])

  return (
    <div className="min-h-screen bg-areia-100 py-6 print:bg-white print:py-0">
      <div className="nao-imprimir mx-auto mb-4 flex max-w-[210mm] items-center justify-between px-4">
        <Link to="/painel" className="btn-fantasma">
          <ArrowLeft className="h-4 w-4" /> Voltar ao painel
        </Link>
        <button type="button" className="btn-primario" onClick={() => window.print()} disabled={!r}>
          <Printer className="h-4 w-4" /> Imprimir ou salvar PDF
        </button>
      </div>

      <article className="mx-auto max-w-[210mm] bg-white px-[14mm] py-[12mm] text-areia-900 shadow-cartao print:max-w-none print:p-0 print:shadow-none">
        <header className="flex items-start justify-between gap-6 border-b-2 border-lagoa-700 pb-4">
          <div className="flex items-center gap-3">
            <Logo className="h-12 w-12" />
            <div>
              <p className="text-xs font-bold uppercase tracking-widest text-lagoa-700">Prefeitura de Lagoa Serena · Secom</p>
              <h1 className="text-2xl font-extrabold leading-tight">Relatório mensal de pautas</h1>
            </div>
          </div>
          <div className="text-right">
            <p className="text-lg font-extrabold">{nomeMes(mes)}</p>
            {r && <p className="text-xs text-areia-500">Gerado em {dataHora(r.geradoEm)}</p>}
          </div>
        </header>

        {error && !r ? (
          <div className="py-10">
            <ErroCarga erro={error} tentar={() => refetch()} />
          </div>
        ) : !r ? (
          <div className="grid place-items-center py-24">
            <Girando className="h-8 w-8" />
          </div>
        ) : (
          <>
            <Secao titulo="Resumo">
              <ul className="space-y-1.5 text-[13px] leading-relaxed">
                {r.destaques.map((d) => (
                  <li key={d} className="flex gap-2">
                    <span className="mt-[7px] h-1.5 w-1.5 shrink-0 rounded-full bg-lagoa-600" aria-hidden />
                    {d}
                  </li>
                ))}
              </ul>
            </Secao>

            <Secao titulo="Números do mês">
              <div className="grid grid-cols-4 gap-3">
                <Numero rotulo="Sugestões recebidas" valor={String(r.indicadores.recebidas)} nota={variacao(r.indicadores.recebidas, r.mesAnterior.recebidas)} />
                <Numero rotulo="Matérias publicadas" valor={String(r.indicadores.publicadas)} nota={variacao(r.indicadores.publicadas, r.mesAnterior.publicadas)} />
                <Numero rotulo="Respostas no prazo" valor={pct(r.indicadores.percentualSla)} nota={variacao(r.indicadores.percentualSla, r.mesAnterior.percentualSla, '%')} />
                <Numero rotulo="Eventos com antecedência" valor={pct(r.indicadores.percentualAntecedencia)} nota={variacao(r.indicadores.percentualAntecedencia, r.mesAnterior.percentualAntecedencia, '%')} />
              </div>
              <TabelaComparativa atual={r.indicadores} anterior={r.mesAnterior} mes={mes} />
            </Secao>

            <Secao titulo="Atividade dia a dia">
              <AtividadeDiaria dias={r.dias} estatico />
            </Secao>

            <Secao titulo="Secretarias" quebra>
              <RankingSecretarias linhas={r.secretarias} />
              <p className="mt-2 text-[11px] text-areia-500">
                “Eventos no prazo”: sugestões de evento enviadas com pelo menos 5 dias úteis de antecedência. Em vermelho, abaixo de 60%.
              </p>
            </Secao>

            <div className="grid grid-cols-2 gap-8">
              <Secao titulo="Matérias por jornalista">
                <ListaSimples itens={r.jornalistas.map((j) => [j.jornalista.nome, j.publicadas])} vazio="Nenhuma matéria publicada." />
              </Secao>
              <Secao titulo="Motivos de arquivamento">
                <ListaSimples itens={r.motivosArquivamento.map((m) => [ROTULO_MOTIVO[m.categoria], m.total])} vazio="Nenhuma sugestão arquivada." />
              </Secao>
            </div>

            <footer className="mt-8 border-t border-areia-200 pt-3 text-[10px] leading-relaxed text-areia-500">
              Prazo de resposta da Secom: 2 dias úteis a partir do envio; o tempo em que a pauta aguarda informações da secretaria não é contado. Dias úteis: segunda a sexta,
              exceto feriados nacionais e o aniversário da cidade (14/09).
            </footer>
          </>
        )}
      </article>
    </div>
  )
}

function Secao({ titulo, children, quebra = false }: { titulo: string; children: ReactNode; quebra?: boolean }) {
  return (
    <section className={`mt-6 break-inside-avoid ${quebra ? 'print:break-before-auto' : ''}`}>
      <h2 className="mb-3 text-xs font-extrabold uppercase tracking-widest text-lagoa-800">{titulo}</h2>
      {children}
    </section>
  )
}

function Numero({ rotulo, valor, nota }: { rotulo: string; valor: string; nota: string }) {
  return (
    <div className="rounded-xl border border-areia-200 p-3">
      <p className="text-[11px] font-semibold text-areia-600">{rotulo}</p>
      <p className="text-2xl font-extrabold tabular-nums">{valor}</p>
      <p className="text-[10px] text-areia-500">{nota || ' '}</p>
    </div>
  )
}

function TabelaComparativa({ atual, anterior, mes }: { atual: Indicadores; anterior: Indicadores; mes: string }) {
  const [a, m] = mes.split('-').map(Number)
  const d = new Date(a, m - 2, 1)
  const mesAnt = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
  const horas = (h?: number) => (h == null ? '—' : `${Math.round(h)}h úteis`)
  const dias = (x?: number) => (x == null ? '—' : `${x.toLocaleString('pt-BR', { maximumFractionDigits: 1 })} dias úteis`)
  const linhas: [string, string, string][] = [
    ['Sugestões recebidas', String(atual.recebidas), String(anterior.recebidas)],
    ['Matérias publicadas', String(atual.publicadas), String(anterior.publicadas)],
    ['Arquivadas pela Secom', String(atual.arquivadas), String(anterior.arquivadas)],
    ['Canceladas pela secretaria', String(atual.canceladas), String(anterior.canceladas)],
    ['Respondidas em até 2 dias úteis', `${atual.respondidasNoPrazo} de ${atual.respondidas}`, `${anterior.respondidasNoPrazo} de ${anterior.respondidas}`],
    ['Tempo médio até a resposta', horas(atual.horasUteisMediasResposta), horas(anterior.horasUteisMediasResposta)],
    ['Tempo médio até a publicação', dias(atual.diasUteisMediosAtePublicacao), dias(anterior.diasUteisMediosAtePublicacao)],
  ]
  return (
    <table className="mt-4 w-full text-[12px]">
      <thead>
        <tr className="border-b border-areia-300 text-left text-[10px] uppercase tracking-wide text-areia-500">
          <th className="py-1 font-bold">Indicador</th>
          <th className="py-1 text-right font-bold">{nomeMes(mes)}</th>
          <th className="py-1 text-right font-bold">{nomeMes(mesAnt)}</th>
        </tr>
      </thead>
      <tbody>
        {linhas.map(([rotulo, x, y]) => (
          <tr key={rotulo} className="border-b border-areia-100">
            <td className="py-1">{rotulo}</td>
            <td className="py-1 text-right font-semibold tabular-nums">{x}</td>
            <td className="py-1 text-right tabular-nums text-areia-500">{y}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}

function ListaSimples({ itens, vazio }: { itens: [string, number][]; vazio: string }) {
  if (itens.length === 0) return <p className="text-[12px] text-areia-500">{vazio}</p>
  return (
    <ul className="text-[12px]">
      {itens.map(([nome, n]) => (
        <li key={nome} className="flex justify-between border-b border-areia-100 py-1">
          <span>{nome}</span>
          <span className="font-semibold tabular-nums">{n}</span>
        </li>
      ))}
    </ul>
  )
}
