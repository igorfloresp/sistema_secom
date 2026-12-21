export type Tema = 'claro' | 'escuro'

const CHAVE = 'pautas:tema'

export function temaAtual(): Tema {
  return document.documentElement.classList.contains('dark') ? 'escuro' : 'claro'
}

export function aplicarTema(t: Tema) {
  document.documentElement.classList.toggle('dark', t === 'escuro')
  localStorage.setItem(CHAVE, t)
}

export function aplicarTemaSalvo() {
  const salvo = localStorage.getItem(CHAVE) as Tema | null
  const prefereEscuro = window.matchMedia('(prefers-color-scheme: dark)').matches
  document.documentElement.classList.toggle('dark', salvo ? salvo === 'escuro' : prefereEscuro)
}
