import { createContext, useCallback, useContext, useMemo, useRef, useState, type ReactNode } from 'react'
import { useNavigate } from 'react-router-dom'
import { Bell, CheckCircle2, X, XCircle } from 'lucide-react'
import clsx from 'clsx'

type Tipo = 'sucesso' | 'erro' | 'info'
interface Item {
  id: number
  tipo: Tipo
  titulo: string
  texto?: string
  link?: string
}

interface ApiToast {
  sucesso: (titulo: string, texto?: string, link?: string) => void
  erro: (titulo: string, texto?: string) => void
  info: (titulo: string, texto?: string, link?: string) => void
}

const Contexto = createContext<ApiToast | null>(null)

export function ToastProvider({ children }: { children: ReactNode }) {
  const [itens, setItens] = useState<Item[]>([])
  const seq = useRef(0)
  const navigate = useNavigate()

  const fechar = useCallback((id: number) => setItens((l) => l.filter((i) => i.id !== id)), [])
  const mostrar = useCallback(
    (tipo: Tipo, titulo: string, texto?: string, link?: string) => {
      const id = ++seq.current
      setItens((l) => [...l.slice(-3), { id, tipo, titulo, texto, link }])
      setTimeout(() => fechar(id), tipo === 'erro' ? 8000 : 5500)
    },
    [fechar],
  )

  const api = useMemo<ApiToast>(
    () => ({
      sucesso: (t, x, l) => mostrar('sucesso', t, x, l),
      erro: (t, x) => mostrar('erro', t, x),
      info: (t, x, l) => mostrar('info', t, x, l),
    }),
    [mostrar],
  )

  return (
    <Contexto.Provider value={api}>
      {children}
      <div
        aria-live="polite"
        className="nao-imprimir pointer-events-none fixed inset-x-0 bottom-20 z-[60] flex flex-col items-center gap-2 px-4 sm:bottom-6 sm:right-6 sm:left-auto sm:items-end"
      >
        {itens.map((i) => {
          const Icone = i.tipo === 'sucesso' ? CheckCircle2 : i.tipo === 'erro' ? XCircle : Bell
          return (
            <div
              key={i.id}
              role={i.tipo === 'erro' ? 'alert' : 'status'}
              className="cartao pointer-events-auto flex w-full max-w-sm animate-entrar items-start gap-3 p-4"
            >
              <Icone
                aria-hidden
                className={clsx('mt-0.5 h-5 w-5 shrink-0', {
                  'text-emerald-600': i.tipo === 'sucesso',
                  'text-red-600': i.tipo === 'erro',
                  'text-lagoa-600': i.tipo === 'info',
                })}
              />
              <button
                type="button"
                className="min-w-0 flex-1 text-left"
                onClick={() => {
                  if (i.link) navigate(i.link)
                  fechar(i.id)
                }}
              >
                <p className="text-sm font-bold">{i.titulo}</p>
                {i.texto && <p className="mt-0.5 line-clamp-2 text-sm text-areia-600 dark:text-areia-300">{i.texto}</p>}
              </button>
              <button type="button" aria-label="Fechar aviso" onClick={() => fechar(i.id)} className="text-areia-400 hover:text-areia-700">
                <X className="h-4 w-4" />
              </button>
            </div>
          )
        })}
      </div>
    </Contexto.Provider>
  )
}

export function useToast(): ApiToast {
  const c = useContext(Contexto)
  if (!c) throw new Error('useToast fora do ToastProvider')
  return c
}
