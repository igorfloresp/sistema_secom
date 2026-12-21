import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import type { Session } from '@supabase/supabase-js'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { api, enviar } from '@/lib/api'
import { supabase } from '@/lib/supabase'
import type { Me } from '@/lib/tipos'

interface Auth {
  carregando: boolean
  sessao: Session | null
  me: Me | undefined
  erroPerfil: Error | null
  entrar: (email: string, senha: string) => Promise<void>
  entrarComoPersona: (persona: string) => Promise<void>
  sair: () => Promise<void>
}

const Contexto = createContext<Auth | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [sessao, setSessao] = useState<Session | null>(null)
  const [iniciando, setIniciando] = useState(true)
  const queryClient = useQueryClient()

  useEffect(() => {
    supabase.auth.getSession().then(({ data }) => {
      setSessao(data.session)
      setIniciando(false)
    })
    const { data } = supabase.auth.onAuthStateChange((_evento, nova) => {
      setSessao((atual) => {
        if (atual?.user.id !== nova?.user.id) queryClient.clear()
        return nova
      })
    })
    return () => data.subscription.unsubscribe()
  }, [queryClient])

  const usuarioId = sessao?.user.id
  const meQuery = useQuery({
    queryKey: ['me', usuarioId],
    queryFn: () => api<Me>('/me'),
    enabled: Boolean(usuarioId),
    staleTime: 5 * 60_000,
  })

  const entrar = useCallback(async (email: string, senha: string) => {
    const { error } = await supabase.auth.signInWithPassword({ email, password: senha })
    if (error) throw new Error(error.message === 'Invalid login credentials' ? 'E-mail ou senha incorretos.' : error.message)
  }, [])

  const entrarComoPersona = useCallback(async (persona: string) => {
    const s = await enviar<{ access_token: string; refresh_token: string }>('/demo/sessao', { persona })
    const { error } = await supabase.auth.setSession({ access_token: s.access_token, refresh_token: s.refresh_token })
    if (error) throw new Error(error.message)
  }, [])

  const sair = useCallback(async () => {
    await supabase.auth.signOut()
    queryClient.clear()
  }, [queryClient])

  const valor = useMemo<Auth>(
    () => ({
      carregando: iniciando || (Boolean(usuarioId) && meQuery.isPending),
      sessao,
      me: meQuery.data,
      erroPerfil: meQuery.error,
      entrar,
      entrarComoPersona,
      sair,
    }),
    [iniciando, usuarioId, meQuery.isPending, meQuery.data, meQuery.error, sessao, entrar, entrarComoPersona, sair],
  )

  return <Contexto.Provider value={valor}>{children}</Contexto.Provider>
}

export function useAuth(): Auth {
  const c = useContext(Contexto)
  if (!c) throw new Error('useAuth fora do AuthProvider')
  return c
}

/** Versão para telas que só existem com usuário logado. */
export function useMe(): Me {
  const { me } = useAuth()
  if (!me) throw new Error('Usuário não carregado')
  return me
}
