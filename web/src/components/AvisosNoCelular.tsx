import { useState } from 'react'
import { BellRing, Smartphone, X } from 'lucide-react'
import { useAvisosNoCelular } from '@/hooks/useAvisosNoCelular'
import { useToast } from '@/components/Toast'

const CHAVE_DISPENSADO = 'pautas:convite-avisos-dispensado'

function useAcoes() {
  const avisos = useAvisosNoCelular()
  const toast = useToast()
  const ligar = async () => {
    try {
      const ok = await avisos.ligar()
      if (ok) toast.sucesso('Avisos ligados', 'Você vai receber um aviso de teste agora.')
      else toast.info('Avisos não ativados', 'O navegador não deu permissão.')
    } catch (e) {
      toast.erro('Não foi possível ativar os avisos', e instanceof Error ? e.message : undefined)
    }
  }
  return { ...avisos, ligar }
}

/** Linha compacta (menu do sino): liga e desliga os avisos deste aparelho. */
export function AlternarAvisos() {
  const { estado, ocupado, ligar, desligar } = useAcoes()
  if (estado === 'carregando' || estado === 'indisponivel') return null

  return (
    <div className="flex items-center justify-between gap-3 border-t border-areia-100 px-4 py-3 text-sm dark:border-areia-800">
      <span className="flex items-center gap-2 text-areia-600 dark:text-areia-300">
        <Smartphone className="h-4 w-4 shrink-0" aria-hidden />
        {estado === 'ligado' && 'Avisos neste aparelho: ligados'}
        {estado === 'desligado' && 'Receber avisos neste aparelho'}
        {estado === 'bloqueado' && 'Avisos bloqueados nas configurações do navegador'}
        {estado === 'iphone-instalar' && 'No iPhone: Compartilhar → Adicionar à Tela de Início'}
      </span>
      {estado === 'desligado' && (
        <button type="button" className="text-xs font-bold text-lagoa-700 dark:text-lagoa-300" onClick={ligar} disabled={ocupado}>
          Ativar
        </button>
      )}
      {estado === 'ligado' && (
        <button type="button" className="text-xs font-bold text-areia-500" onClick={desligar} disabled={ocupado}>
          Desligar
        </button>
      )}
    </div>
  )
}

/** Convite na tela inicial, até a pessoa ativar ou dispensar. */
export function ConviteAvisos({ texto }: { texto: string }) {
  const { estado, ocupado, ligar } = useAcoes()
  const [dispensado, setDispensado] = useState(() => localStorage.getItem(CHAVE_DISPENSADO) === '1')
  if (dispensado || (estado !== 'desligado' && estado !== 'iphone-instalar')) return null

  const dispensar = () => {
    localStorage.setItem(CHAVE_DISPENSADO, '1')
    setDispensado(true)
  }

  return (
    <div className="nao-imprimir relative flex items-start gap-3 rounded-2xl border border-lagoa-200 bg-lagoa-50 p-4 pr-10 text-lagoa-900 dark:border-lagoa-800 dark:bg-lagoa-950 dark:text-lagoa-100">
      <BellRing className="mt-0.5 h-5 w-5 shrink-0" aria-hidden />
      <div className="text-sm">
        <p className="font-bold">Saiba na hora, sem precisar abrir o sistema</p>
        <p className="mt-0.5">{texto}</p>
        {estado === 'iphone-instalar' ? (
          <p className="mt-2 text-xs">
            No iPhone, os avisos funcionam com o app instalado: toque em <strong>Compartilhar</strong> e depois em <strong>Adicionar à Tela de Início</strong>.
          </p>
        ) : (
          <button type="button" className="btn-primario mt-3 py-1.5 text-xs" onClick={ligar} disabled={ocupado}>
            <BellRing className="h-4 w-4" /> Ativar avisos neste aparelho
          </button>
        )}
      </div>
      <button type="button" className="absolute right-2 top-2 rounded-lg p-1.5 hover:bg-lagoa-100 dark:hover:bg-lagoa-900" onClick={dispensar} aria-label="Dispensar">
        <X className="h-4 w-4" />
      </button>
    </div>
  )
}

