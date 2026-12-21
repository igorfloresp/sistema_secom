import { useState } from 'react'
import { Check, Copy, ExternalLink, Share2 } from 'lucide-react'

/** O que a assessora pediu: o link da matéria, pronto para compartilhar. */
export function Compartilhar({ link, titulo }: { link: string; titulo: string }) {
  const [copiado, setCopiado] = useState(false)
  const podeCompartilhar = typeof navigator !== 'undefined' && 'share' in navigator

  const copiar = async () => {
    await navigator.clipboard.writeText(link)
    setCopiado(true)
    setTimeout(() => setCopiado(false), 2000)
  }

  const whatsapp = `https://wa.me/?text=${encodeURIComponent(`${titulo}\n${link}`)}`

  return (
    <div className="rounded-2xl bg-gradient-to-br from-emerald-50 to-lagoa-50 p-5 ring-1 ring-emerald-200 dark:from-emerald-950 dark:to-lagoa-950 dark:ring-emerald-900">
      <p className="text-sm font-extrabold text-emerald-900 dark:text-emerald-100">🎉 Matéria publicada</p>
      <a href={link} target="_blank" rel="noopener noreferrer" className="mt-1 flex items-center gap-1 break-all text-sm font-semibold text-lagoa-800 underline-offset-2 hover:underline dark:text-lagoa-200">
        {link} <ExternalLink className="h-3.5 w-3.5 shrink-0" />
      </a>
      <div className="mt-4 flex flex-wrap gap-2">
        <button type="button" onClick={copiar} className="btn-secundario">
          {copiado ? <Check className="h-4 w-4 text-emerald-600" /> : <Copy className="h-4 w-4" />}
          {copiado ? 'Copiado!' : 'Copiar link'}
        </button>
        <a href={whatsapp} target="_blank" rel="noopener noreferrer" className="btn bg-[#1b7f45] text-white hover:bg-[#166b3a]">
          Enviar no WhatsApp
        </a>
        {podeCompartilhar && (
          <button type="button" className="btn-secundario" onClick={() => navigator.share({ title: titulo, url: link }).catch(() => undefined)}>
            <Share2 className="h-4 w-4" /> Compartilhar
          </button>
        )}
      </div>
    </div>
  )
}
