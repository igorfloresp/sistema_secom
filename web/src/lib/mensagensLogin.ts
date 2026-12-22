/**
 * O Supabase Auth responde em inglês e com termos técnicos ("User is banned").
 * Aqui cada caso vira uma frase que a pessoa entende e sabe o que fazer.
 */
export function traduzirErroLogin(mensagem: string | undefined): string {
  const m = (mensagem ?? '').toLowerCase()
  if (m.includes('invalid login credentials')) return 'E-mail ou senha incorretos.'
  if (m.includes('banned')) return 'Seu acesso foi desativado. Fale com a Secom se precisar dele de volta.'
  if (m.includes('email not confirmed')) return 'Seu cadastro ainda não foi confirmado. Fale com a Secom.'
  if (m.includes('rate limit') || m.includes('too many')) return 'Muitas tentativas seguidas. Espere um minuto e tente de novo.'
  if (m.includes('fetch') || m.includes('network')) return 'Sem conexão com o servidor de login. Verifique sua internet.'
  return 'Não foi possível entrar agora. Tente de novo em instantes.'
}
