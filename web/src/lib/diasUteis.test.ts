import { describe, expect, it } from 'vitest'
import { DiasUteis } from './diasUteis'

const cal = new DiasUteis([
  { data: '2026-09-07', nome: 'Independência do Brasil' },
  { data: '2026-09-14', nome: 'Aniversário de Lagoa Serena' },
])

describe('dias úteis no navegador (mesma regra do backend)', () => {
  it('segunda para a segunda seguinte = 5', () => {
    expect(cal.entre('2026-03-02', '2026-03-09')).toBe(5)
  })

  it('desconta 7 e 14 de setembro', () => {
    expect(cal.entre('2026-09-04', '2026-09-14')).toBe(4)
    expect(cal.somar('2026-09-04', 5)).toBe('2026-09-15')
    expect(cal.feriadosNoCaminho('2026-09-04', '2026-09-15').map((f) => f.nome)).toEqual([
      'Independência do Brasil',
      'Aniversário de Lagoa Serena',
    ])
  })
})

// A mesma lista que o backend devolve em /api/calendario/feriados para 2026–2027.
const completo = new DiasUteis([
  { data: '2026-01-01', nome: 'Confraternização Universal' },
  { data: '2026-04-03', nome: 'Paixão de Cristo' },
  { data: '2026-04-21', nome: 'Tiradentes' },
  { data: '2026-05-01', nome: 'Dia do Trabalho' },
  { data: '2026-09-07', nome: 'Independência do Brasil' },
  { data: '2026-09-14', nome: 'Aniversário de Lagoa Serena' },
  { data: '2026-10-12', nome: 'Nossa Senhora Aparecida' },
  { data: '2026-11-02', nome: 'Finados' },
  { data: '2026-11-15', nome: 'Proclamação da República' },
  { data: '2026-11-20', nome: 'Dia Nacional de Zumbi e da Consciência Negra' },
  { data: '2026-12-25', nome: 'Natal' },
  { data: '2027-01-01', nome: 'Confraternização Universal' },
])

describe('antecedência no formulário, com o calendário completo', () => {
  it('evento no dia 15/09 enviado em 08/09 tem 4 dias úteis; no dia 16/09, 5', () => {
    expect(completo.entre('2026-09-08', '2026-09-15')).toBe(4)
    expect(completo.entre('2026-09-08', '2026-09-16')).toBe(5)
  })

  it('a Sexta-feira da Paixão não conta', () => {
    expect(completo.entre('2026-03-30', '2026-04-06')).toBe(4)
  })

  it('Carnaval e Corpus Christi contam (são pontos facultativos)', () => {
    expect(completo.entre('2026-02-13', '2026-02-20')).toBe(5)
    expect(completo.entre('2026-06-01', '2026-06-08')).toBe(5)
  })

  it('virada de ano: Natal e 1º de janeiro saem da conta', () => {
    expect(completo.somar('2026-12-23', 6)).toBe('2027-01-04')
    expect(completo.entre('2025-12-31', '2026-12-31')).toBe(251)
  })

  it('evento no mesmo dia ou no passado tem antecedência zero', () => {
    expect(completo.entre('2026-03-09', '2026-03-09')).toBe(0)
    expect(completo.entre('2026-03-09', '2026-03-02')).toBe(0)
  })
})
