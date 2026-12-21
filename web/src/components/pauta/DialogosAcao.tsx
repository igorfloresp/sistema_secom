import { useState, type FormEvent } from 'react'
import clsx from 'clsx'
import { useAcoesPauta, useJornalistas } from '@/hooks/consultas'
import { Dialogo } from '../Dialogo'
import { Girando } from '../Estados'
import { useToast } from '../Toast'
import { ErroApi } from '@/lib/api'
import { ROTULO_MOTIVO } from '@/lib/rotulos'
import type { MotivoArquivamento, PautaResumo } from '@/lib/tipos'

export type TipoDialogo = 'perguntar' | 'aprovar' | 'reatribuir' | 'publicar' | 'arquivar' | 'cancelar'

interface Props {
  pauta: PautaResumo
  tipo: TipoDialogo | null
  aoFechar: () => void
  aoConcluir?: () => void
}

const SUGESTOES_PERGUNTA = [
  'Quem vai falar pela secretaria? Precisamos do nome e do cargo.',
  'Vocês têm fotos ou números (investimento, atendimentos, vagas)?',
  'O horário é do início da cerimônia ou da abertura ao público?',
]

const MOTIVOS: MotivoArquivamento[] = ['FORA_DO_ESCOPO', 'DUPLICADA', 'INFORMACAO_INSUFICIENTE', 'SEM_RETORNO', 'OUTRO']

/** Todas as decisões sobre uma pauta, usadas tanto na página da pauta quanto no quadro. */
export function DialogosAcao({ pauta, tipo, aoFechar, aoConcluir }: Props) {
  const acoes = useAcoesPauta(pauta.id)
  const toast = useToast()
  const jornalistas = useJornalistas(tipo === 'aprovar' || tipo === 'reatribuir')
  const [texto, setTexto] = useState('')
  const [jornalistaId, setJornalistaId] = useState<string>('')
  const [motivo, setMotivo] = useState<MotivoArquivamento>('FORA_DO_ESCOPO')
  const [erro, setErro] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  const fechar = () => {
    setTexto('')
    setJornalistaId('')
    setErro(null)
    aoFechar()
  }

  const executar = async (fn: () => Promise<unknown>, sucesso: string) => {
    setErro(null)
    setEnviando(true)
    try {
      await fn()
      toast.sucesso(sucesso, pauta.titulo)
      fechar()
      aoConcluir?.()
    } catch (e) {
      setErro(e instanceof ErroApi ? e.message : 'Não foi possível concluir.')
    } finally {
      setEnviando(false)
    }
  }

  const enviarForm = (e: FormEvent) => {
    e.preventDefault()
    switch (tipo) {
      case 'perguntar':
        return executar(() => acoes.perguntar.mutateAsync(texto), 'Pergunta enviada à secretaria')
      case 'aprovar':
        return executar(() => acoes.aprovar.mutateAsync({ jornalistaId, orientacao: texto || undefined }), 'Pauta aprovada')
      case 'reatribuir':
        return executar(() => acoes.reatribuir.mutateAsync(jornalistaId), 'Pauta reatribuída')
      case 'publicar':
        return executar(() => acoes.publicar.mutateAsync(texto.trim()), 'Matéria publicada! A secretaria foi avisada.')
      case 'arquivar':
        return executar(() => acoes.arquivar.mutateAsync({ categoria: motivo, motivo: texto }), 'Pauta arquivada')
      case 'cancelar':
        return executar(() => acoes.cancelar.mutateAsync(texto || undefined), 'Pauta cancelada')
    }
  }

  const titulos: Record<TipoDialogo, [string, string]> = {
    perguntar: ['Pedir mais informações', 'O prazo da Secom fica pausado até a secretaria responder.'],
    aprovar: ['Aprovar e atribuir', 'Escolha quem vai produzir a matéria. A secretaria é avisada na hora.'],
    reatribuir: ['Trocar o jornalista', 'Os dois jornalistas são avisados.'],
    publicar: ['Marcar como publicada', 'Cole o link da matéria. A secretaria recebe o link para compartilhar.'],
    arquivar: ['Arquivar pauta', 'A secretaria vê o motivo. Seja claro e gentil.'],
    cancelar: ['Cancelar sugestão', 'A Secom é avisada de que a pauta não vale mais.'],
  }

  if (!tipo) return null
  const [titulo, descricao] = titulos[tipo]
  const precisaJornalista = tipo === 'aprovar' || tipo === 'reatribuir'
  const desabilitado =
    enviando ||
    (precisaJornalista && !jornalistaId) ||
    ((tipo === 'perguntar' || tipo === 'arquivar' || tipo === 'publicar') && !texto.trim())

  const maxCarga = Math.max(1, ...(jornalistas.data ?? []).map((j) => j.emProducao))

  return (
    <Dialogo aberto={Boolean(tipo)} aoFechar={fechar} titulo={titulo} descricao={descricao}>
      <form onSubmit={enviarForm} className="space-y-4">
        <p className="rounded-xl bg-areia-100 px-3 py-2 text-sm font-semibold dark:bg-areia-800">
          {pauta.protocolo} · {pauta.titulo}
        </p>

        {precisaJornalista && (
          <fieldset>
            <legend className="rotulo">Jornalista</legend>
            {jornalistas.isPending && <Girando />}
            <div className="grid gap-2 sm:grid-cols-2">
              {[...(jornalistas.data ?? [])]
                .sort((a, b) => a.emProducao - b.emProducao)
                .map((j, i) => (
                  <label
                    key={j.id}
                    className={clsx(
                      'flex cursor-pointer flex-col gap-1.5 rounded-xl border p-3 transition',
                      jornalistaId === j.id
                        ? 'border-lagoa-600 bg-lagoa-50 dark:border-lagoa-400 dark:bg-lagoa-950'
                        : 'border-areia-200 hover:bg-areia-50 dark:border-areia-700 dark:hover:bg-areia-800',
                      pauta.jornalista?.id === j.id && 'opacity-50',
                    )}
                  >
                    <input
                      type="radio"
                      name="jornalista"
                      className="sr-only"
                      value={j.id}
                      checked={jornalistaId === j.id}
                      disabled={pauta.jornalista?.id === j.id}
                      onChange={() => setJornalistaId(j.id)}
                    />
                    <span className="flex items-center justify-between text-sm font-bold">
                      {j.nome}
                      {i === 0 && <span className="rounded-full bg-emerald-100 px-2 text-[10px] font-extrabold text-emerald-800">mais livre</span>}
                    </span>
                    <span className="h-1.5 overflow-hidden rounded-full bg-areia-200 dark:bg-areia-700" aria-hidden>
                      <span
                        className={clsx('block h-full rounded-full', j.emProducao >= 5 ? 'bg-sol-500' : 'bg-lagoa-500')}
                        style={{ width: `${(j.emProducao / maxCarga) * 100}%` }}
                      />
                    </span>
                    <span className="text-xs text-areia-500">
                      {j.emProducao} em produção · {j.publicadasUltimos30Dias} publicadas em 30 dias
                    </span>
                  </label>
                ))}
            </div>
          </fieldset>
        )}

        {tipo === 'arquivar' && (
          <div>
            <label htmlFor="motivo" className="rotulo">
              Motivo
            </label>
            <select id="motivo" className="campo" value={motivo} onChange={(e) => setMotivo(e.target.value as MotivoArquivamento)}>
              {MOTIVOS.map((m) => (
                <option key={m} value={m}>
                  {ROTULO_MOTIVO[m]}
                </option>
              ))}
            </select>
          </div>
        )}

        {tipo !== 'reatribuir' && (
          <div>
            <label htmlFor="texto-acao" className="rotulo">
              {
                {
                  perguntar: 'Pergunta',
                  aprovar: 'Orientação para o jornalista (opcional)',
                  publicar: 'Link da matéria',
                  arquivar: 'Explicação para a secretaria',
                  cancelar: 'Motivo (opcional)',
                }[tipo]
              }
            </label>
            {tipo === 'publicar' ? (
              <input
                id="texto-acao"
                type="url"
                inputMode="url"
                className="campo"
                placeholder="https://"
                value={texto}
                onChange={(e) => setTexto(e.target.value)}
                autoFocus
              />
            ) : (
              <textarea id="texto-acao" rows={4} maxLength={3000} className="campo" value={texto} onChange={(e) => setTexto(e.target.value)} />
            )}
            {tipo === 'perguntar' && (
              <div className="mt-2 flex flex-wrap gap-1.5">
                {SUGESTOES_PERGUNTA.map((s) => (
                  <button key={s} type="button" onClick={() => setTexto(s)} className="rounded-full bg-areia-100 px-3 py-1 text-xs font-semibold hover:bg-areia-200 dark:bg-areia-800">
                    {s}
                  </button>
                ))}
              </div>
            )}
          </div>
        )}

        {erro && (
          <p role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-800 dark:bg-red-950 dark:text-red-200">
            {erro}
          </p>
        )}
        <div className="flex justify-end gap-2 pt-2">
          <button type="button" className="btn-secundario" onClick={fechar}>
            Voltar
          </button>
          <button type="submit" disabled={desabilitado} className={tipo === 'arquivar' || tipo === 'cancelar' ? 'btn-perigo' : 'btn-primario'}>
            {enviando && <Girando />} {titulo}
          </button>
        </div>
      </form>
    </Dialogo>
  )
}
