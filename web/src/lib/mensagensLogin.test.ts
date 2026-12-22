import { describe, expect, it } from 'vitest'
import { CREDENCIAIS_RECUSADAS, traduzirErroLogin } from './mensagensLogin'

describe('traduzirErroLogin', () => {
  it('traduz as respostas do Supabase Auth', () => {
    expect(traduzirErroLogin('Invalid login credentials')).toBe(CREDENCIAIS_RECUSADAS)
    expect(traduzirErroLogin('Email not confirmed')).toMatch(/não foi confirmado/)
    expect(traduzirErroLogin('Request rate limit reached')).toMatch(/Muitas tentativas/)
    expect(traduzirErroLogin('Failed to fetch')).toMatch(/Sem conexão/)
  })

  it('conta desativada responde igual a senha errada (não revela que a conta existe)', () => {
    expect(traduzirErroLogin('User is banned')).toBe(traduzirErroLogin('Invalid login credentials'))
  })

  it('nunca deixa passar inglês ou texto técnico', () => {
    expect(traduzirErroLogin('AuthApiError: unexpected_failure')).toBe('Não foi possível entrar agora. Tente de novo em instantes.')
    expect(traduzirErroLogin(undefined)).toBe('Não foi possível entrar agora. Tente de novo em instantes.')
  })
})
