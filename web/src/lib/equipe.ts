import { digitos, telefoneValido } from './validacao'
import type { Membro, Papel } from './tipos'

export type FiltroPapel = Papel | 'TODOS'

/** Sem acento e em minúsculas, para a busca achar "Joao" em "João". */
function normalizar(t: string): string {
  return t
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
}

export function filtrarEquipe(membros: Membro[], busca: string, papel: FiltroPapel, mostrarDesativadas: boolean): Membro[] {
  const termo = normalizar(busca.trim())
  return membros.filter(
    (m) =>
      (mostrarDesativadas || m.ativo) &&
      (papel === 'TODOS' || m.papel === papel) &&
      (!termo ||
        [m.nome, m.email, m.cargo ?? '', m.secretaria?.nome ?? '', m.secretaria?.sigla ?? ''].some((c) => normalizar(c).includes(termo))),
  )
}

/** Quantas pessoas ativas há em cada papel (para os filtros). */
export function contarPorPapel(membros: Membro[]): Record<FiltroPapel, number> {
  const contagem: Record<FiltroPapel, number> = { TODOS: 0, SECRETARIA: 0, EDITOR: 0, JORNALISTA: 0, GESTOR: 0 }
  for (const m of membros) {
    if (!m.ativo) continue
    contagem.TODOS++
    contagem[m.papel]++
  }
  return contagem
}

/** O texto que quem cadastrou repassa à pessoa (WhatsApp, e-mail, Teams...). */
export function mensagemDeAcesso(nome: string, email: string, senha: string, endereco: string): string {
  const primeiro = nome.trim().split(/\s+/)[0]
  return [
    `Olá, ${primeiro}! Seu acesso ao sistema de pautas da Secom está pronto.`,
    '',
    `Endereço: ${endereco}`,
    `E-mail: ${email}`,
    `Senha provisória: ${senha}`,
    '',
    'No primeiro acesso, o sistema vai pedir para você criar a sua própria senha.',
  ].join('\n')
}

/** Link do WhatsApp com a mensagem pronta, se o telefone for válido. */
export function linkWhatsApp(telefone: string | undefined, texto: string): string | undefined {
  if (!telefone || !telefoneValido(telefone)) return undefined
  return `https://wa.me/55${digitos(telefone)}?text=${encodeURIComponent(texto)}`
}

export interface AvaliacaoSenha {
  valida: boolean
  /** 0 a 3, para a barrinha de força. */
  forca: number
  aviso?: string
}

/** Mesmas regras da API (8 a 72 caracteres, sem repetição óbvia) e uma dica de força. */
export function avaliarSenha(senha: string): AvaliacaoSenha {
  if (senha.length < 8) {
    const n = 8 - senha.length
    return { valida: false, forca: 0, aviso: n === 1 ? 'Falta 1 caractere' : `Faltam ${n} caracteres` }
  }
  if (senha.length > 72) return { valida: false, forca: 0, aviso: 'Use no máximo 72 caracteres' }
  if (new Set(senha).size < 4) return { valida: false, forca: 0, aviso: 'Fácil demais de adivinhar' }
  const tipos = [/[a-z]/, /[A-Z]/, /\d/, /[^A-Za-z0-9]/].filter((r) => r.test(senha)).length
  const forca = senha.length >= 14 || (senha.length >= 10 && tipos >= 3) ? 3 : tipos >= 2 ? 2 : 1
  return { valida: true, forca, aviso: forca === 1 ? 'Dica: misture letras com números ou símbolos' : undefined }
}
