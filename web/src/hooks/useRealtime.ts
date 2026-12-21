import { useEffect } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { supabase } from '@/lib/supabase'
import { useToast } from '@/components/Toast'

/**
 * Notificações ao vivo pelo Supabase Realtime. O RLS da tabela garante que cada
 * pessoa só recebe as próprias. Ao chegar uma, as telas afetadas se atualizam sozinhas.
 */
export function useNotificacoesAoVivo(usuarioId: string | undefined) {
  const qc = useQueryClient()
  const toast = useToast()

  useEffect(() => {
    if (!usuarioId) return
    const canal = supabase
      .channel(`notificacoes:${usuarioId}`)
      .on(
        'postgres_changes',
        { event: 'INSERT', schema: 'public', table: 'notificacoes', filter: `usuario_id=eq.${usuarioId}` },
        (payload) => {
          const n = payload.new as { titulo: string; mensagem: string; pauta_id?: string }
          qc.invalidateQueries({ queryKey: ['notificacoes'] })
          qc.invalidateQueries({ queryKey: ['pautas'] })
          if (n.pauta_id) qc.invalidateQueries({ queryKey: ['pauta', n.pauta_id] })
          toast.info(n.titulo, n.mensagem, n.pauta_id ? `/pautas/${n.pauta_id}` : undefined)
        },
      )
      .subscribe()
    return () => {
      supabase.removeChannel(canal)
    }
  }, [usuarioId, qc, toast])
}
