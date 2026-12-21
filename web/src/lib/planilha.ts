import { nomeMes } from './formato'
import { ROTULO_MOTIVO } from './rotulos'
import type { Relatorio } from './tipos'

type Celula = string | number | null | undefined

/** Formato que o Excel em português abre direto: ";" entre colunas e vírgula decimal. */
function linha(celulas: Celula[]): string {
  return celulas
    .map((c) => {
      if (c == null) return ''
      const texto = typeof c === 'number' ? c.toLocaleString('pt-BR', { maximumFractionDigits: 1, useGrouping: false }) : c
      return /[";\n]/.test(texto) ? `"${texto.replace(/"/g, '""')}"` : texto
    })
    .join(';')
}

export function relatorioEmCsv(r: Relatorio): string {
  const i = r.indicadores
  const a = r.mesAnterior
  const linhas: Celula[][] = [
    [`Relatório da Secom · ${nomeMes(r.mes)}`],
    [],
    ['Indicador', nomeMes(r.mes), 'Mês anterior'],
    ['Sugestões recebidas', i.recebidas, a.recebidas],
    ['Matérias publicadas', i.publicadas, a.publicadas],
    ['Arquivadas pela Secom', i.arquivadas, a.arquivadas],
    ['Canceladas pela secretaria', i.canceladas, a.canceladas],
    ['Respondidas pela Secom', i.respondidas, a.respondidas],
    ['Respondidas em até 2 dias úteis', i.respondidasNoPrazo, a.respondidasNoPrazo],
    ['% no prazo', i.percentualSla, a.percentualSla],
    ['Horas úteis médias até a resposta', i.horasUteisMediasResposta, a.horasUteisMediasResposta],
    ['Eventos sugeridos', i.eventos, a.eventos],
    ['Eventos com 5+ dias úteis de antecedência', i.eventosComAntecedencia, a.eventosComAntecedencia],
    ['% de eventos com antecedência', i.percentualAntecedencia, a.percentualAntecedencia],
    [],
    ['Secretaria', 'Sugeridas', 'Publicadas', 'Arquivadas', 'Eventos', 'Eventos com antecedência', '% antecedência', 'Perguntas recebidas', 'Horas úteis para responder'],
    ...r.secretarias.map((s) => [
      s.secretaria.nome,
      s.recebidas,
      s.publicadas,
      s.arquivadas,
      s.eventos,
      s.eventosComAntecedencia,
      s.percentualAntecedencia,
      s.perguntasRecebidas,
      s.horasUteisMediasParaResponder,
    ]),
    [],
    ['Jornalista', 'Matérias publicadas'],
    ...r.jornalistas.map((j) => [j.jornalista.nome, j.publicadas]),
    [],
    ['Motivo de arquivamento', 'Total'],
    ...r.motivosArquivamento.map((m) => [ROTULO_MOTIVO[m.categoria], m.total]),
  ]
  return '\uFEFF' + linhas.map(linha).join('\r\n')
}

export function baixarCsv(nome: string, conteudo: string) {
  const url = URL.createObjectURL(new Blob([conteudo], { type: 'text/csv;charset=utf-8' }))
  const a = document.createElement('a')
  a.href = url
  a.download = nome
  a.click()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
