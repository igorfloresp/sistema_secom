import { useEffect, useRef, type ReactNode } from 'react'
import { X } from 'lucide-react'

interface Props {
  aberto: boolean
  aoFechar: () => void
  titulo: string
  descricao?: string
  children: ReactNode
  largura?: 'md' | 'lg'
}

/** Modal acessível sobre o <dialog> nativo: foco preso, Esc fecha, fundo inerte. */
export function Dialogo({ aberto, aoFechar, titulo, descricao, children, largura = 'md' }: Props) {
  const ref = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const d = ref.current
    if (!d) return
    if (aberto && !d.open) d.showModal()
    if (!aberto && d.open) d.close()
  }, [aberto])

  return (
    <dialog
      ref={ref}
      onClose={aoFechar}
      onClick={(e) => e.target === ref.current && aoFechar()}
      aria-labelledby="dialogo-titulo"
      className={`m-0 mt-auto w-full max-w-none rounded-t-3xl bg-white p-0 text-areia-900 shadow-flutuante backdrop:bg-areia-950/50 backdrop:backdrop-blur-sm sm:m-auto sm:rounded-3xl dark:bg-areia-900 dark:text-areia-100 ${
        largura === 'lg' ? 'sm:max-w-2xl' : 'sm:max-w-lg'
      }`}
    >
      {aberto && (
        <div className="max-h-[85vh] overflow-y-auto p-6 pb-seguro">
          <div className="mb-4 flex items-start justify-between gap-4">
            <div>
              <h2 id="dialogo-titulo" className="text-lg font-extrabold">
                {titulo}
              </h2>
              {descricao && <p className="mt-1 text-sm text-areia-600 dark:text-areia-300">{descricao}</p>}
            </div>
            <button type="button" onClick={aoFechar} aria-label="Fechar" className="btn-fantasma -mr-2 -mt-1 px-2">
              <X className="h-5 w-5" />
            </button>
          </div>
          {children}
        </div>
      )}
    </dialog>
  )
}
