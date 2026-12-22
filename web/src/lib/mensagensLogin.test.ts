import { describe, expect, it } from 'vitest'
import { traduzirErroLogin } from './mensagensLogin'

describe('traduzirErroLogin', () => {
  it('traduz as respostas do Supabase Auth', () => {
    expect(traduzirErroLogin('Invalid login credentials')).toBe('E-mail ou senha incorretos.')
    expect(traduzirErroLogin('User is banned')).toMatch(/^Seu acesso foi desativado/)
    expect(traduzirErroLogin('Email not confirmed')).toMatch(/não foi confirmado/)
    expect(traduzirErroLogin('Request rate limit reached')).toMatch(/Muitas tentativas/)
    expect(traduzirErroLogin('Failed to fetch')).toMatch(/Sem conexão/)
  })

  it('nunca deixa passar inglês ou texto técnico', () => {
    expect(traduzirErroLogin('AuthApiError: unexpected_failure')).toBe('Não foi possível entrar agora. Tente de novo em instantes.')
    expect(traduzirErroLogin(undefined)).toBe('Não foi possível entrar agora. Tente de novo em instantes.')
  })
})
