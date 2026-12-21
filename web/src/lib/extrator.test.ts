import { describe, expect, it } from 'vitest'
import { extrair, extrairData, extrairHora, extrairPortaVoz, extrairTelefone, limparMensagem } from './extrator'

// Segunda-feira, 21/12/2026
const hoje = new Date(2026, 11, 21)

describe('extrator de mensagens do WhatsApp', () => {
  it('lê uma mensagem típica de assessoria', () => {
    const msg = `*Inauguração da UBS Jardim das Garças* 🎉
Bom dia! Dia 15/01 às 9h30 vamos inaugurar a unidade na UBS Jardim das Garças, Rua das Acácias, 410.
Porta-voz: Dra. Lúcia Ferraz, secretária de Saúde
Contato: Marina (15) 99876-5432`
    const r = extrair(msg, hoje)
    expect(r.titulo).toBe('Inauguração da UBS Jardim das Garças')
    expect(r.dataEvento).toBe('2027-01-15')
    expect(r.horaEvento).toBe('09:30')
    expect(r.local).toMatch(/^UBS Jardim das Garças/)
    expect(r.portaVozNome).toBe('Dra. Lúcia Ferraz')
    expect(r.portaVozCargo).toBe('secretária de Saúde')
    expect(r.contatoNome).toBe('Marina')
    expect(r.contatoTelefone).toBe('(15) 99876-5432')
    expect(r.tipo).toBe('EVENTO')
  })

  it('remove cabeçalho de exportação e negrito', () => {
    expect(limparMensagem('[21/12/2026 14:03] Marina Lopes: *Festival* no parque')).toBe('Festival no parque')
  })

  it('entende datas por extenso e relativas', () => {
    expect(extrairData('no dia 3 de fevereiro', hoje)).toBe('2027-02-03')
    expect(extrairData('será amanhã cedo', hoje)).toBe('2026-12-22')
    expect(extrairData('na próxima sexta', hoje)).toBe('2026-12-25')
    expect(extrairData('quinta-feira à tarde', hoje)).toBe('2026-12-24')
  })

  it('não confunde "segunda via" com data', () => {
    expect(extrairData('emissão de segunda via do carnê', hoje)).toBeUndefined()
  })

  it('não lê telefone como data', () => {
    expect(extrairData('ligue (15) 99876-5432', hoje)).toBeUndefined()
  })

  it('lê horários em vários formatos', () => {
    expect(extrairHora('começa às 14h')).toBe('14:00')
    expect(extrairHora('a partir das 8:15')).toBe('08:15')
    expect(extrairHora('9h30 na praça')).toBe('09:30')
  })

  it('ignora telefone de modelo não preenchido', () => {
    expect(extrairTelefone('Contato: [telefone]')).toBeUndefined()
    expect(extrairTelefone('fone 15 3232-1010')).toBe('(15) 3232-1010')
  })

  it('acha o porta-voz pelo cargo no meio do texto', () => {
    expect(extrairPortaVoz('quem vai falar é a secretária de Meio Ambiente, Clara Mendonça, no local')).toEqual({
      nome: 'Clara Mendonça',
      cargo: 'Secretária de Meio Ambiente',
    })
  })
})
