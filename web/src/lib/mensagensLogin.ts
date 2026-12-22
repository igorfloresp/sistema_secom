/** Mesma resposta para senha errada e para conta desativada. */
export const CREDENCIAIS_RECUSADAS = 'E-mail ou senha incorretos. Se o problema continuar, fale com a Secom.'

/**
 * O Supabase Auth responde em inglês e com termos técnicos ("User is banned").
 * Aqui cada caso vira uma frase que a pessoa entende e sabe o que fazer.
 *
 * Conta desativada recebe a mesma mensagem de senha errada: o Supabase avisa o bloqueio
 * antes de conferir a senha, e uma mensagem própria deixaria qualquer um descobrir,
 * só com o e-mail, que a conta existe e foi desativada.
 */
export function traduzirErroLogin(mensagem: string | undefined): string {
  const m = (mensagem ?? '').toLowerCase()
  if (m.includes('invalid login credentials') || m.includes('banned')) return CREDENCIAIS_RECUSADAS
  if (m.includes('email not confirmed')) return 'Seu cadastro ainda não foi confirmado. Fale com a Secom.'
  if (m.includes('rate limit') || m.includes('too many')) return 'Muitas tentativas seguidas. Espere um minuto e tente de novo.'
  if (m.includes('fetch') || m.includes('network')) return 'Sem conexão com o servidor de login. Verifique sua internet.'
  return 'Não foi possível entrar agora. Tente de novo em instantes.'
}
