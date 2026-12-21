import { describe, expect, it } from 'vitest'
import { formatarTelefone, marcadoresPendentes, telefoneValido } from './validacao'

describe('detector de modelo pela metade', () => {
  it.each(['Contato: [telefone]', 'Data: XX/XX', '(XX) XXXX-XXXX', 'Local: _____', '{{nome}}'])('acusa "%s"', (t) => {
    expect(marcadoresPendentes(t)).not.toHaveLength(0)
  })

  it.each(['XX Festival de Inverno', 'Rua XV de Novembro', 'Investimento de R$ 3,2 milhões'])('aceita "%s"', (t) => {
    expect(marcadoresPendentes(t)).toHaveLength(0)
  })
})

describe('telefone', () => {
  it('valida e formata', () => {
    expect(telefoneValido('15998765432')).toBe(true)
    expect(telefoneValido('(00) 0000-0000')).toBe(false)
    expect(telefoneValido('[telefone]')).toBe(false)
    expect(formatarTelefone('+55 15 3232-1010')).toBe('(15) 3232-1010')
  })
})
