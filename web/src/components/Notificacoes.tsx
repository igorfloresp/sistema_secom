import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { Bell, CheckCheck } from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import clsx from 'clsx'
import { useNotificacoes } from '@/hooks/consultas'
import { AlternarAvisos } from '@/components/AvisosNoCelular'
import { enviar } from '@/lib/api'
import { relativo } from '@/lib/formato'

export function SinoNotificacoes() {
  const [aberto, setAberto] = useState(false)
  const { data = [] } = useNotificacoes(true)
  const qc = useQueryClient()
  const ref = useRef<HTMLDivElement>(null)
  const naoLidas = data.filter((n) => !n.lida).length

  useEffect(() => {
    if (!aberto) return
    const fora = (e: MouseEvent) => ref.current && !ref.current.contains(e.target as Node) && setAberto(false)
    const esc = (e: KeyboardEvent) => e.key === 'Escape' && setAberto(false)
    document.addEventListener('mousedown', fora)
    document.addEventListener('keydown', esc)
    return () => {
      document.removeEventListener('mousedown', fora)
      document.removeEventListener('keydown', esc)
    }
  }, [aberto])

  const marcarLidas = async () => {
    await enviar('/notificacoes/lidas')
    qc.invalidateQueries({ queryKey: ['notificacoes'] })
  }

  return (
    <div className="relative" ref={ref}>
      <button
        type="button"
        className="btn-fantasma relative px-2.5"
        aria-label={`Notificações${naoLidas ? `: ${naoLidas} não lidas` : ''}`}
        aria-expanded={aberto}
        onClick={() => setAberto((a) => !a)}
      >
        <Bell className="h-5 w-5" />
        {naoLidas > 0 && (
          <span className="absolute right-1 top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-sol-500 px-1 text-[10px] font-extrabold text-white">
            {naoLidas > 9 ? '9+' : naoLidas}
          </span>
        )}
      </button>
      {aberto && (
        <div className="cartao absolute right-0 z-50 mt-2 w-[min(92vw,380px)] animate-entrar overflow-hidden">
          <div className="flex items-center justify-between border-b border-areia-100 px-4 py-3 dark:border-areia-800">
            <p className="font-extrabold">Notificações</p>
            {naoLidas > 0 && (
              <button type="button" onClick={marcarLidas} className="inline-flex items-center gap-1 text-xs font-bold text-lagoa-700 dark:text-lagoa-300">
                <CheckCheck className="h-4 w-4" /> Marcar como lidas
              </button>
            )}
          </div>
          <ul className="max-h-[60vh] overflow-y-auto">
            {data.length === 0 && <li className="px-4 py-8 text-center text-sm text-areia-500">Nada por aqui ainda.</li>}
            {data.map((n) => (
              <li key={n.id}>
                <Link
                  to={n.pautaId ? `/pautas/${n.pautaId}` : '#'}
                  onClick={() => setAberto(false)}
                  className={clsx(
                    'flex gap-3 border-b border-areia-100 px-4 py-3 hover:bg-areia-50 dark:border-areia-800 dark:hover:bg-areia-800/60',
                    !n.lida && 'bg-lagoa-50/60 dark:bg-lagoa-950/40',
                  )}
                >
                  <span className={clsx('mt-1.5 h-2 w-2 shrink-0 rounded-full', n.lida ? 'bg-transparent' : 'bg-sol-500')} aria-hidden />
                  <span className="min-w-0">
                    <span className="block text-sm font-bold">{n.titulo}</span>
                    <span className="block truncate text-sm text-areia-600 dark:text-areia-300">{n.mensagem}</span>
                    <span className="text-xs text-areia-400">{relativo(n.criadaEm)}</span>
                  </span>
                </Link>
              </li>
            ))}
          </ul>
          <AlternarAvisos />
        </div>
      )}
    </div>
  )
}
