import clsx from 'clsx'
import { Lock } from 'lucide-react'
import { relativo } from '@/lib/formato'
import type { Mensagem } from '@/lib/tipos'

/** Perguntas e respostas da pauta — no lugar do vai e volta pelo WhatsApp. */
export function Conversa({ mensagens, meuId }: { mensagens: Mensagem[]; meuId: string }) {
  if (mensagens.length === 0) return <p className="text-sm text-areia-500">Nenhuma mensagem ainda.</p>
  return (
    <ul className="space-y-3">
      {mensagens.map((m) => {
        const minha = m.autor.id === meuId
        const nota = m.tipo === 'NOTA_INTERNA'
        return (
          <li key={m.id} className={clsx('flex', minha ? 'justify-end' : 'justify-start')}>
            <div
              className={clsx(
                'max-w-[85%] rounded-2xl px-4 py-2.5 text-sm',
                nota && 'border border-dashed border-areia-300 bg-areia-100 text-areia-800 dark:border-areia-600 dark:bg-areia-800 dark:text-areia-100',
                !nota && minha && 'rounded-br-md bg-lagoa-700 text-white dark:bg-lagoa-600',
                !nota && !minha && 'rounded-bl-md bg-white ring-1 ring-areia-200 dark:bg-areia-800 dark:ring-areia-700',
              )}
            >
              <p className={clsx('mb-0.5 text-xs font-bold', !nota && minha ? 'text-lagoa-100' : 'text-areia-500')}>
                {nota && <Lock className="mr-1 inline h-3 w-3" />}
                {m.tipo === 'PERGUNTA' ? 'Pergunta da Secom' : m.tipo === 'RESPOSTA' ? 'Resposta da secretaria' : 'Nota interna'} · {m.autor.nome}
              </p>
              <p className="whitespace-pre-wrap">{m.texto}</p>
              <p className={clsx('mt-1 text-[11px]', !nota && minha ? 'text-lagoa-200' : 'text-areia-400')}>{relativo(m.criadaEm)}</p>
            </div>
          </li>
        )
      })}
    </ul>
  )
}
