import { describe, expect, it } from 'vitest'
import { checklist, podeEnviar } from './checklistPauta'
import type { PautaForm } from './tipos'

const completo: PautaForm = {
  tipo: 'CAMPANHA',
  titulo: 'Vacinação contra a gripe',
  descricao: 'Idosos e gestantes podem se vacinar nas 18 UBSs da cidade.',
  dataEvento: '2026-03-20',
  horaEvento: '',
  local: 'Nas 18 UBSs da cidade',
  portaVozNome: 'Ana Souza',
  portaVozCargo: 'Secretária de Saúde',
  contatoNome: 'Marina',
  contatoTelefone: '(15) 99876-5432',
  publicoAlvo: '',
  materiais: '',
  sigilosa: false,
  embargoAte: '',
}

const pendentes = (f: PautaForm, hoje?: string) => checklist(f, hoje).filter((i) => i.obrigatorio && !i.ok).map((i) => i.id)

describe('o básico de toda pauta: data, local, porta-voz e telefone', () => {
  it('libera a pauta completa, mesmo sem horário quando não é evento', () => {
    expect(podeEnviar(completo, '2026-03-02')).toBe(true)
  })

  it('barra campanha sem data ou sem local', () => {
    expect(pendentes({ ...completo, dataEvento: '' })).toEqual(['dataEvento'])
    expect(pendentes({ ...completo, local: '   ' })).toEqual(['local'])
  })

  it('evento exige também o horário', () => {
    expect(pendentes({ ...completo, tipo: 'EVENTO' })).toEqual(['horaEvento'])
    expect(podeEnviar({ ...completo, tipo: 'EVENTO', horaEvento: '09:00' })).toBe(true)
  })

  it('barra sem porta-voz ou com telefone inválido', () => {
    expect(pendentes({ ...completo, portaVozCargo: '' })).toEqual(['portaVozNome'])
    expect(pendentes({ ...completo, contatoTelefone: '1234' })).toEqual(['contatoTelefone'])
  })

  it('barra textos deixados do modelo, como [telefone]', () => {
    expect(pendentes({ ...completo, contatoTelefone: '[telefone]' })).toEqual(['contatoTelefone', 'marcadores'])
    expect(pendentes({ ...completo, local: 'Escola [nome da escola]' })).toEqual(['marcadores'])
  })

  it('na criação, a data não pode ter passado; na edição, pode', () => {
    expect(pendentes(completo, '2026-03-21')).toEqual(['dataEvento'])
    expect(pendentes(completo)).toEqual([])
  })

  it('pauta sigilosa precisa da data de fim do sigilo', () => {
    expect(pendentes({ ...completo, sigilosa: true })).toEqual(['embargoAte'])
  })
})
