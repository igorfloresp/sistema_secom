import { supabase } from './supabase'

/** Erro da API no formato Problem Details (RFC 9457). */
export class ErroApi extends Error {
  constructor(
    readonly status: number,
    readonly titulo: string,
    mensagem: string,
    readonly campos?: Record<string, string>,
  ) {
    super(mensagem)
  }
}

async function token(): Promise<string | undefined> {
  const { data } = await supabase.auth.getSession()
  return data.session?.access_token
}

export async function api<T>(caminho: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  const t = await token()
  if (t) headers.set('Authorization', `Bearer ${t}`)
  if (init.body && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json')

  let resposta: Response
  try {
    resposta = await fetch(`/api${caminho}`, { ...init, headers })
  } catch {
    throw new ErroApi(0, 'Sem conexão', 'Não foi possível falar com o servidor. Verifique sua internet.')
  }

  if (resposta.status === 401 && t) {
    await supabase.auth.signOut()
  }
  if (!resposta.ok) {
    let corpo: { title?: string; detail?: string; campos?: Record<string, string> } = {}
    try {
      corpo = await resposta.json()
    } catch {
      /* corpo vazio */
    }
    const mensagem =
      corpo.detail ??
      (resposta.status === 403
        ? 'Seu perfil não pode fazer isso.'
        : resposta.status >= 500
          ? 'O servidor teve um problema. Tente de novo em instantes.'
          : 'Não foi possível concluir.')
    throw new ErroApi(resposta.status, corpo.title ?? 'Erro', mensagem, corpo.campos)
  }
  const texto = await resposta.text()
  return (texto ? JSON.parse(texto) : undefined) as T
}

export const enviar = <T>(caminho: string, corpo?: unknown, metodo = 'POST') =>
  api<T>(caminho, { method: metodo, body: corpo === undefined ? undefined : JSON.stringify(corpo) })
