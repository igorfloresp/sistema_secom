import { describe, expect, it } from 'vitest'
import { avaliarSenha, contarPorPapel, filtrarEquipe, linkWhatsApp, mensagemDeAcesso } from './equipe'
import type { Membro } from './tipos'

const base: Omit<Membro, 'id' | 'nome' | 'email' | 'papel'> = {
  ativo: true,
  senhaProvisoria: false,
  pautasEmProducao: 0,
  eu: false,
  protegido: false,
  gerenciavel: true,
}

const equipe: Membro[] = [
  { ...base, id: '1', nome: 'João Araújo', email: 'joao@x.gov.br', papel: 'SECRETARIA', secretaria: { id: 1, nome: 'Saúde', sigla: 'SMS', cor: '#000' } },
  { ...base, id: '2', nome: 'Paula Ribeiro', email: 'paula@x.gov.br', papel: 'JORNALISTA', cargo: 'Repórter' },
  { ...base, id: '3', nome: 'Bruno Lima', email: 'bruno@x.gov.br', papel: 'JORNALISTA', ativo: false },
  { ...base, id: '4', nome: 'Fernando Castro', email: 'fernando@x.gov.br', papel: 'GESTOR' },
]

describe('filtrarEquipe', () => {
  it('esconde desativadas, a menos que pedidas', () => {
    expect(filtrarEquipe(equipe, '', 'TODOS', false).map((m) => m.id)).toEqual(['1', '2', '4'])
    expect(filtrarEquipe(equipe, '', 'TODOS', true)).toHaveLength(4)
  })

  it('busca sem acento por nome, cargo e secretaria', () => {
    expect(filtrarEquipe(equipe, 'joao araujo', 'TODOS', false).map((m) => m.id)).toEqual(['1'])
    expect(filtrarEquipe(equipe, 'saude', 'TODOS', false).map((m) => m.id)).toEqual(['1'])
    expect(filtrarEquipe(equipe, 'repórter', 'TODOS', false).map((m) => m.id)).toEqual(['2'])
  })

  it('filtra por papel e conta só as ativas', () => {
    expect(filtrarEquipe(equipe, '', 'JORNALISTA', true).map((m) => m.id)).toEqual(['2', '3'])
    expect(contarPorPapel(equipe)).toEqual({ TODOS: 3, SECRETARIA: 1, EDITOR: 0, JORNALISTA: 1, GESTOR: 1 })
  })
})

describe('mensagem de acesso', () => {
  it('traz endereço, e-mail, senha e o aviso do primeiro acesso', () => {
    const m = mensagemDeAcesso('  Joana Prado ', 'joana@x.gov.br', 'Ab3d-Ef4h-Jk5m', 'https://pautas.exemplo')
    expect(m).toContain('Olá, Joana!')
    expect(m).toContain('Endereço: https://pautas.exemplo')
    expect(m).toContain('E-mail: joana@x.gov.br')
    expect(m).toContain('Senha provisória: Ab3d-Ef4h-Jk5m')
    expect(m).toContain('criar a sua própria senha')
  })

  it('monta o link do WhatsApp só com telefone válido', () => {
    expect(linkWhatsApp('(11) 98765-4321', 'Oi & tchau')).toBe('https://wa.me/5511987654321?text=Oi%20%26%20tchau')
    expect(linkWhatsApp('+55 11 98765-4321', 'x')).toBe('https://wa.me/5511987654321?text=x')
    expect(linkWhatsApp('123', 'x')).toBeUndefined()
    expect(linkWhatsApp(undefined, 'x')).toBeUndefined()
  })
})

describe('avaliarSenha', () => {
  it('segue as regras da API', () => {
    expect(avaliarSenha('1234567')).toMatchObject({ valida: false, aviso: 'Falta 1 caractere' })
    expect(avaliarSenha('abc')).toMatchObject({ aviso: 'Faltam 5 caracteres' })
    expect(avaliarSenha('aaaaaaaaaa')).toMatchObject({ valida: false })
    expect(avaliarSenha('x'.repeat(73))).toMatchObject({ valida: false })
  })

  it('dá uma nota de força', () => {
    expect(avaliarSenha('abcdefgh')).toMatchObject({ valida: true, forca: 1 })
    expect(avaliarSenha('abcd1234')).toMatchObject({ valida: true, forca: 2 })
    expect(avaliarSenha('Lagoa-Serena-2026')).toMatchObject({ valida: true, forca: 3 })
  })
})
