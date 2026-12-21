// Mesmas regras do ValidadorConteudo.java: aqui para retorno imediato, lá como palavra final.

const MARCADORES: RegExp[] = [
  /\[[^\]\n]{1,40}\]/g,
  /\{\{?[^}\n]{1,40}\}\}?/g,
  /<\s*(?:inserir|preencher|nome|telefone|data|local)[^>\n]{0,30}>/gi,
  /(?<![A-Za-z])[Xx]{2,}(?:[/:.,)\-\s]+[Xx0-9]{2,})+/g,
  /(?<![A-Za-z])x{3,}(?![A-Za-z])/g,
  /_{3,}/g,
  /\b(?:inserir aqui|preencher aqui|a preencher|lorem ipsum)\b/gi,
]

export function marcadoresPendentes(texto?: string): string[] {
  if (!texto) return []
  const achados = new Set<string>()
  for (const re of MARCADORES) {
    for (const m of texto.matchAll(re)) achados.add(m[0])
  }
  return [...achados]
}

export function digitos(t: string): string {
  let d = t.replace(/\D/g, '')
  if (d.startsWith('55') && (d.length === 12 || d.length === 13)) d = d.slice(2)
  return d
}

export function telefoneValido(t?: string): boolean {
  if (!t) return false
  const d = digitos(t)
  if (d.length !== 10 && d.length !== 11) return false
  if (new Set(d).size === 1) return false
  const ddd = Number(d.slice(0, 2))
  return ddd >= 11 && ddd <= 99
}

export function formatarTelefone(t: string): string {
  const d = digitos(t)
  if (d.length === 11) return `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}`
  if (d.length === 10) return `(${d.slice(0, 2)}) ${d.slice(2, 6)}-${d.slice(6)}`
  return t
}
