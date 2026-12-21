import { Archive, CheckCircle2, Eye, Lock, MessageCircleQuestion, MessageSquareReply, PencilLine, Send, Shuffle, StickyNote, XCircle } from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import { dataHora } from '@/lib/formato'
import type { EventoPauta } from '@/lib/tipos'

const ICONES: Record<string, LucideIcon> = {
  CRIADA: Send,
  ANALISE_INICIADA: Eye,
  PERGUNTA: MessageCircleQuestion,
  RESPOSTA: MessageSquareReply,
  EDITADA: PencilLine,
  APROVADA: CheckCircle2,
  REATRIBUIDA: Shuffle,
  PUBLICADA: CheckCircle2,
  ARQUIVADA: Archive,
  CANCELADA: XCircle,
  NOTA: StickyNote,
}

/** Trilha de auditoria: quem fez o quê e quando (somente inclusão no banco). */
export function LinhaDoTempo({ eventos }: { eventos: EventoPauta[] }) {
  return (
    <ol className="relative space-y-4 border-l-2 border-areia-200 pl-5 dark:border-areia-700">
      {[...eventos].reverse().map((e) => {
        const Icone = ICONES[e.tipo] ?? Send
        return (
          <li key={e.id} className="relative">
            <span className="absolute -left-[31px] flex h-6 w-6 items-center justify-center rounded-full bg-white ring-2 ring-areia-200 dark:bg-areia-900 dark:ring-areia-700">
              <Icone className="h-3.5 w-3.5 text-lagoa-600 dark:text-lagoa-300" aria-hidden />
            </span>
            <p className="text-sm font-semibold leading-snug">
              {e.descricao}
              {e.interno && <Lock className="ml-1 inline h-3 w-3 text-areia-400" aria-label="Visível só para a Secom" />}
            </p>
            <p className="text-xs text-areia-500">
              {dataHora(e.criadoEm)}
              {e.ator && ` · ${e.ator.nome}`}
            </p>
          </li>
        )
      })}
    </ol>
  )
}
