import { useState } from 'react'
import { RefreshCw, X } from 'lucide-react'
import { useRegisterSW } from 'virtual:pwa-register/react'
import { Girando } from './Estados'

const MEIA_HORA = 30 * 60_000

/**
 * Avisa quando há uma versão nova publicada. Sem isso, quem já tinha o sistema aberto
 * (ou instalado no celular) continuava vendo a versão antiga até fechar todas as abas.
 */
export function AvisoNovaVersao() {
  const [atualizando, setAtualizando] = useState(false)
  const {
    needRefresh: [temVersaoNova, setTemVersaoNova],
    updateServiceWorker,
  } = useRegisterSW({
    onRegisteredSW(_url, registro) {
      if (!registro) return
      const verificar = () => {
        if (navigator.onLine) registro.update().catch(() => undefined)
      }
      // Confere de tempos em tempos e sempre que a pessoa volta para a aba ou para o app.
      setInterval(verificar, MEIA_HORA)
      document.addEventListener('visibilitychange', () => {
        if (document.visibilityState === 'visible') verificar()
      })
    },
  })

  if (!temVersaoNova) return null

  return (
    <div
      role="status"
      className="nao-imprimir fixed inset-x-3 bottom-24 z-50 mx-auto flex max-w-md items-center gap-3 rounded-2xl bg-areia-900 p-3 pl-4 text-sm text-white shadow-flutuante lg:bottom-6 dark:bg-white dark:text-areia-900"
    >
      <RefreshCw aria-hidden className="h-4 w-4 shrink-0 text-sol-400 dark:text-lagoa-600" />
      <p className="flex-1 font-semibold">Há uma versão nova do sistema.</p>
      <button
        type="button"
        className="btn min-h-9 bg-white px-3 text-areia-900 hover:bg-areia-100 dark:bg-lagoa-700 dark:text-white dark:hover:bg-lagoa-800"
        disabled={atualizando}
        onClick={() => {
          setAtualizando(true)
          // A biblioteca só recarrega sozinha quando a versão nova foi achada no carregamento da
          // página; achada pela verificação periódica, ela ativa mas não recarrega. Recarregamos aqui
          // quando a versão nova assume e, se o aviso não vier, depois de 4 s de qualquer jeito.
          let recarregou = false
          const recarregar = () => {
            if (recarregou) return
            recarregou = true
            window.location.reload()
          }
          navigator.serviceWorker?.addEventListener('controllerchange', recarregar, { once: true })
          setTimeout(recarregar, 4000)
          void updateServiceWorker(true)
        }}
      >
        {atualizando && <Girando />} Atualizar
      </button>
      <button type="button" className="rounded-lg p-1.5 opacity-70 hover:opacity-100" aria-label="Depois" onClick={() => setTemVersaoNova(false)}>
        <X className="h-4 w-4" />
      </button>
    </div>
  )
}
