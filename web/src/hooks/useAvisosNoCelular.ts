import { useCallback, useEffect, useState } from 'react'
import { api, enviar } from '@/lib/api'

/**
 * Avisos no celular (Web Push).
 * - indisponivel: navegador sem suporte (no iPhone, só com o app instalado na tela de início);
 * - bloqueado: a pessoa negou a permissão; só dá para liberar nas configurações do navegador;
 * - desligado / ligado: estado da inscrição deste aparelho.
 */
export type EstadoAvisos = 'carregando' | 'indisponivel' | 'iphone-instalar' | 'bloqueado' | 'desligado' | 'ligado'

interface ConfiguracaoPush {
  habilitado: boolean
  chavePublica: string | null
  aparelhos: number
}

const suportado = () => typeof window !== 'undefined' && 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window

const ehIphoneSemInstalar = () =>
  /iphone|ipad|ipod/i.test(navigator.userAgent) && !window.matchMedia('(display-mode: standalone)').matches

function chaveEmBytes(base64Url: string): Uint8Array {
  const base64 = (base64Url + '='.repeat((4 - (base64Url.length % 4)) % 4)).replace(/-/g, '+').replace(/_/g, '/')
  return Uint8Array.from(atob(base64), (c) => c.charCodeAt(0))
}

function descreverAparelho(): string {
  const ua = navigator.userAgent
  const sistema = /android/i.test(ua) ? 'Android' : /iphone|ipad/i.test(ua) ? 'iPhone' : /windows/i.test(ua) ? 'Windows' : /mac/i.test(ua) ? 'Mac' : 'Outro'
  const navegador = /edg\//i.test(ua) ? 'Edge' : /firefox/i.test(ua) ? 'Firefox' : /chrome/i.test(ua) ? 'Chrome' : /safari/i.test(ua) ? 'Safari' : 'Navegador'
  return `${sistema} · ${navegador}`
}

export function useAvisosNoCelular() {
  const [estado, setEstado] = useState<EstadoAvisos>('carregando')
  const [ocupado, setOcupado] = useState(false)

  const atualizar = useCallback(async () => {
    if (!suportado()) {
      setEstado(ehIphoneSemInstalar() ? 'iphone-instalar' : 'indisponivel')
      return
    }
    if (Notification.permission === 'denied') {
      setEstado('bloqueado')
      return
    }
    try {
      const registro = await navigator.serviceWorker.getRegistration()
      const inscricao = await registro?.pushManager.getSubscription()
      setEstado(inscricao ? 'ligado' : 'desligado')
    } catch {
      setEstado('desligado')
    }
  }, [])

  useEffect(() => {
    void atualizar()
  }, [atualizar])

  const ligar = useCallback(async () => {
    setOcupado(true)
    try {
      const config = await api<ConfiguracaoPush>('/push')
      if (!config.habilitado || !config.chavePublica) throw new Error('Os avisos no celular estão desligados neste servidor.')
      const permissao = await Notification.requestPermission()
      if (permissao !== 'granted') {
        setEstado(permissao === 'denied' ? 'bloqueado' : 'desligado')
        return false
      }
      const registro = await navigator.serviceWorker.ready
      let inscricao = await registro.pushManager.getSubscription()
      if (!inscricao) {
        inscricao = await registro.pushManager.subscribe({
          userVisibleOnly: true,
          applicationServerKey: chaveEmBytes(config.chavePublica),
        })
      }
      const json = inscricao.toJSON()
      await enviar('/push/inscricoes', { endpoint: json.endpoint, keys: json.keys, dispositivo: descreverAparelho() })
      await enviar('/push/teste')
      setEstado('ligado')
      return true
    } finally {
      setOcupado(false)
    }
  }, [])

  const desligar = useCallback(async () => {
    setOcupado(true)
    try {
      const registro = await navigator.serviceWorker.getRegistration()
      const inscricao = await registro?.pushManager.getSubscription()
      if (inscricao) {
        await enviar('/push/cancelamento', { endpoint: inscricao.endpoint }).catch(() => undefined)
        await inscricao.unsubscribe()
      }
      setEstado('desligado')
    } finally {
      setOcupado(false)
    }
  }, [])

  return { estado, ocupado, ligar, desligar }
}
