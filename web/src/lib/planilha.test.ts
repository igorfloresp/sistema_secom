import { describe, expect, it } from 'vitest'
import { relatorioEmCsv } from './planilha'
import type { Indicadores, Relatorio } from './tipos'

const ind = (n: number): Indicadores => ({
  recebidas: n,
  publicadas: 2,
  arquivadas: 1,
  canceladas: 0,
  respondidas: 3,
  respondidasNoPrazo: 2,
  percentualSla: 66.7,
  horasUteisMediasResposta: 30.25,
  eventos: 2,
  eventosComAntecedencia: 1,
  percentualAntecedencia: 50,
})

const relatorio: Relatorio = {
  mes: '2026-03',
  indicadores: ind(4),
  mesAnterior: ind(3),
  secretarias: [
    {
      secretaria: { id: 1, nome: 'Saúde; Vigilância "Sanitária"', sigla: 'SMS', cor: '#0a0' },
      recebidas: 4,
      publicadas: 2,
      arquivadas: 1,
      eventos: 2,
      eventosComAntecedencia: 1,
      percentualAntecedencia: 50,
      perguntasRecebidas: 1,
      horasUteisMediasParaResponder: 5.5,
    },
  ],
  jornalistas: [{ jornalista: { id: 'j', nome: 'Paula' }, publicadas: 2 }],
  motivosArquivamento: [{ categoria: 'FORA_DO_ESCOPO', total: 1 }],
  dias: [],
  pendenciasAgora: { aguardandoSecom: 0, atrasadasAgora: 0, aguardandoSecretarias: 0 },
  destaques: [],
  geradoEm: '2026-04-01T10:00:00Z',
}

describe('planilha do relatório', () => {
  const csv = relatorioEmCsv(relatorio)

  it('abre no Excel em português: BOM, ";" e vírgula decimal', () => {
    expect(csv.startsWith('\uFEFF')).toBe(true)
    expect(csv).toContain('% no prazo;66,7;66,7')
    expect(csv).toContain('Horas úteis médias até a resposta;30,3;30,3')
  })

  it('protege textos com ponto e vírgula e aspas', () => {
    expect(csv).toContain('"Saúde; Vigilância ""Sanitária""";4;2;1;2;1;50;1;5,5')
  })

  it('traz jornalistas e motivos', () => {
    expect(csv).toContain('Paula;2')
    expect(csv).toContain('Fora do escopo')
  })
})
