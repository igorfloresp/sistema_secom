import { useEffect, useMemo, useRef, useState, type FormEvent, type InputHTMLAttributes, type ReactNode } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { AlertTriangle, ArrowLeft, CheckCircle2, ClipboardPaste, Circle, Lock, Sparkles, Trash2, Wand2 } from 'lucide-react'
import clsx from 'clsx'
import { useMe } from '@/auth/AuthProvider'
import { useDiasUteis, usePauta } from '@/hooks/consultas'
import { useToast } from '@/components/Toast'
import { ErroCarga, Girando, ListaCarregando } from '@/components/Estados'
import { TipoIcone } from '@/components/Selos'
import { ErroApi, enviar } from '@/lib/api'
import { extrair, type CampoExtraido } from '@/lib/extrator'
import { dataLonga, hojeIso, prazo } from '@/lib/formato'
import { ANTECEDENCIA_MINIMA, ROTULO_TIPO } from '@/lib/rotulos'
import { formatarTelefone, marcadoresPendentes, telefoneValido } from '@/lib/validacao'
import { checklist, ROTULO_DATA, ROTULO_LOCAL } from '@/lib/checklistPauta'
import type { PautaDetalhe, PautaForm, TipoPauta } from '@/lib/tipos'

const VAZIO: PautaForm = {
  tipo: 'EVENTO',
  titulo: '',
  descricao: '',
  dataEvento: '',
  horaEvento: '',
  local: '',
  portaVozNome: '',
  portaVozCargo: '',
  contatoNome: '',
  contatoTelefone: '',
  publicoAlvo: '',
  materiais: '',
  sigilosa: false,
  embargoAte: '',
}

const TIPOS: TipoPauta[] = ['EVENTO', 'CAMPANHA', 'SERVICO', 'COMUNICADO', 'OUTRO']

function doDetalhe(d: PautaDetalhe): PautaForm {
  const r = d.resumo
  return {
    tipo: r.tipo,
    titulo: r.titulo,
    descricao: d.descricao,
    dataEvento: r.dataEvento ?? '',
    horaEvento: r.horaEvento?.slice(0, 5) ?? '',
    local: r.local ?? '',
    portaVozNome: d.portaVozNome,
    portaVozCargo: d.portaVozCargo,
    contatoNome: d.contatoNome,
    contatoTelefone: d.contatoTelefone,
    publicoAlvo: d.publicoAlvo ?? '',
    materiais: d.materiais ?? '',
    sigilosa: r.sigilosa,
    embargoAte: r.embargoAte ?? '',
  }
}

function Campo({ id, rotulo, ajuda, erro, children, destaque }: { id: string; rotulo: string; ajuda?: ReactNode; erro?: string; children: ReactNode; destaque?: boolean }) {
  return (
    <div className={clsx('rounded-xl transition', destaque && 'animate-brilho')}>
      <label htmlFor={id} className="rotulo">
        {rotulo}
      </label>
      {children}
      {erro ? (
        <p id={`${id}-erro`} className="mt-1.5 flex items-center gap-1 text-xs font-semibold text-red-600 dark:text-red-400">
          <AlertTriangle className="h-3.5 w-3.5" /> {erro}
        </p>
      ) : (
        ajuda && <p className="ajuda">{ajuda}</p>
      )}
    </div>
  )
}

function Secao({ numero, titulo, children }: { numero: number; titulo: string; children: ReactNode }) {
  return (
    <section className="cartao p-5 sm:p-6">
      <h2 className="mb-4 flex items-center gap-3 text-base font-extrabold">
        <span className="flex h-7 w-7 items-center justify-center rounded-full bg-lagoa-100 text-sm text-lagoa-800 dark:bg-lagoa-900 dark:text-lagoa-200">{numero}</span>
        {titulo}
      </h2>
      <div className="grid gap-4">{children}</div>
    </section>
  )
}

export default function FormularioPauta() {
  const { id } = useParams()
  const edicao = Boolean(id)
  const me = useMe()
  const navigate = useNavigate()
  const toast = useToast()
  const qc = useQueryClient()
  const existente = usePauta(id)
  const { data: dias } = useDiasUteis()
  const chaveRascunho = `pautas:rascunho:${me.id}`

  const [form, setForm] = useState<PautaForm>(() => {
    if (edicao) return VAZIO
    try {
      const salvo = localStorage.getItem(chaveRascunho)
      return salvo ? { ...VAZIO, ...JSON.parse(salvo) } : VAZIO
    } catch {
      return VAZIO
    }
  })
  const [carregadoDaEdicao, setCarregadoDaEdicao] = useState(false)
  const [colagem, setColagem] = useState('')
  const [mostrarColagem, setMostrarColagem] = useState(!edicao)
  const [destacados, setDestacados] = useState<Set<string>>(new Set())
  const [resumoExtracao, setResumoExtracao] = useState<string | null>(null)
  const [tocados, setTocados] = useState<Set<string>>(new Set())
  const [enviando, setEnviando] = useState(false)
  const [erroServidor, setErroServidor] = useState<string | null>(null)
  const [camposServidor, setCamposServidor] = useState<Record<string, string>>({})
  const [rascunhoSalvo, setRascunhoSalvo] = useState(false)
  const timer = useRef<number>()

  useEffect(() => {
    if (edicao && existente.data && !carregadoDaEdicao) {
      setForm(doDetalhe(existente.data))
      setCarregadoDaEdicao(true)
    }
  }, [edicao, existente.data, carregadoDaEdicao])

  // Rascunho automático: a assessora pode fechar o app no meio e voltar depois.
  useEffect(() => {
    if (edicao) return
    window.clearTimeout(timer.current)
    timer.current = window.setTimeout(() => {
      const temAlgo = Object.entries(form).some(([k, v]) => k !== 'tipo' && v !== '' && v !== false)
      if (temAlgo) {
        localStorage.setItem(chaveRascunho, JSON.stringify(form))
        setRascunhoSalvo(true)
      }
    }, 600)
    return () => window.clearTimeout(timer.current)
  }, [form, edicao, chaveRascunho])

  const set = <K extends keyof PautaForm>(campo: K, valor: PautaForm[K]) => {
    setForm((f) => ({ ...f, [campo]: valor }))
    setCamposServidor((c) => ({ ...c, [campo]: '' }))
  }
  const tocar = (campo: string) => setTocados((t) => new Set(t).add(campo))

  const itens = useMemo(() => checklist(form, edicao ? undefined : hojeIso()), [form, edicao])
  const obrigatorios = itens.filter((i) => i.obrigatorio)
  const prontos = obrigatorios.filter((i) => i.ok).length
  const podeEnviar = prontos === obrigatorios.length

  const erroDe = (campo: keyof PautaForm): string | undefined => {
    if (camposServidor[campo]) return camposServidor[campo]
    const valor = String(form[campo] ?? '')
    const marcadores = marcadoresPendentes(valor)
    if (marcadores.length) return `Parece um campo do modelo sem preencher: ${marcadores.join(', ')}`
    if (!tocados.has(campo)) return undefined
    if (campo === 'contatoTelefone' && valor && !telefoneValido(valor)) return 'Use DDD + número, ex.: (15) 99876-5432'
    if (campo === 'titulo' && valor.trim().length < 5) return 'Escreva um título de pelo menos 5 letras'
    if (campo === 'descricao' && valor.trim().length < 20) return 'Conte um pouco mais (mínimo de 20 caracteres)'
    if (campo === 'dataEvento' && !valor) return 'Informe a data'
    if (campo === 'dataEvento' && !edicao && valor < hojeIso()) return 'Essa data já passou'
    if (campo === 'horaEvento' && form.tipo === 'EVENTO' && !valor) return 'Informe o horário do evento'
    if (campo === 'local' && valor.trim().length <= 2) return 'Informe o local ou a abrangência'
    if ((campo === 'portaVozNome' || campo === 'portaVozCargo' || campo === 'contatoNome') && !valor.trim()) return 'Campo obrigatório'
    if (campo === 'contatoTelefone' && !valor.trim()) return 'Informe um telefone com DDD'
    return undefined
  }

  const dataEnvio = edicao && existente.data ? existente.data.resumo.criadaEm.slice(0, 10) : hojeIso()
  const antecedencia = useMemo(() => {
    if (!dias || !form.dataEvento || form.tipo !== 'EVENTO') return null
    const n = dias.entre(dataEnvio, form.dataEvento)
    return {
      n,
      minimo: dias.somar(dataEnvio, ANTECEDENCIA_MINIMA),
      feriados: dias.feriadosNoCaminho(dataEnvio, form.dataEvento),
      feriadoNoDia: dias.feriado(form.dataEvento),
    }
  }, [dias, form.dataEvento, form.tipo, dataEnvio])

  const preencherDaMensagem = () => {
    const r = extrair(colagem)
    const preenchidos = Object.entries(r).filter(([k, v]) => v && (k === 'tipo' || !form[k as CampoExtraido]))
    if (preenchidos.length === 0) {
      setResumoExtracao('Não encontramos dados na mensagem. Confira se colou o texto completo.')
      return
    }
    setForm((f) => {
      const novo = { ...f }
      for (const [k, v] of preenchidos) (novo as Record<string, unknown>)[k] = v
      return novo
    })
    const nomes = preenchidos.map(([k]) => k).filter((k) => k !== 'tipo' && k !== 'descricao')
    setDestacados(new Set(preenchidos.map(([k]) => k)))
    setTimeout(() => setDestacados(new Set()), 2600)
    const rotulos: Record<string, string> = {
      titulo: 'título', dataEvento: 'data', horaEvento: 'horário', local: 'local', portaVozNome: 'porta-voz',
      portaVozCargo: 'cargo', contatoNome: 'contato', contatoTelefone: 'telefone',
    }
    setResumoExtracao(nomes.length ? `Preenchemos: ${nomes.map((n) => rotulos[n] ?? n).join(', ')}. Confira os campos destacados.` : 'Usamos o texto como descrição.')
    setMostrarColagem(false)
  }

  const descartar = () => {
    localStorage.removeItem(chaveRascunho)
    setForm(VAZIO)
    setTocados(new Set())
    setRascunhoSalvo(false)
  }

  const enviarForm = async (e: FormEvent) => {
    e.preventDefault()
    setTocados(new Set(Object.keys(form)))
    if (!podeEnviar) {
      setErroServidor('Complete os itens da lista antes de enviar.')
      return
    }
    setEnviando(true)
    setErroServidor(null)
    const corpo = {
      ...form,
      contatoTelefone: formatarTelefone(form.contatoTelefone),
      dataEvento: form.dataEvento || null,
      horaEvento: form.horaEvento || null,
      embargoAte: form.sigilosa ? form.embargoAte || null : null,
      versao: existente.data?.versao,
    }
    try {
      const salvo = edicao
        ? await enviar<PautaDetalhe>(`/pautas/${id}`, corpo, 'PUT')
        : await enviar<PautaDetalhe>('/pautas', corpo)
      qc.setQueryData(['pauta', salvo.resumo.id], salvo)
      qc.invalidateQueries({ queryKey: ['pautas'] })
      if (!edicao) localStorage.removeItem(chaveRascunho)
      toast.sucesso(
        edicao ? 'Pauta atualizada' : `Pauta enviada · ${salvo.resumo.protocolo}`,
        !edicao && salvo.resumo.sla.prazo ? `A Secom responde até ${prazo(salvo.resumo.sla.prazo)}.` : undefined,
      )
      navigate(`/pautas/${salvo.resumo.id}`, { replace: true })
    } catch (err) {
      if (err instanceof ErroApi) {
        setErroServidor(err.message)
        if (err.campos) setCamposServidor(err.campos)
      } else {
        setErroServidor('Não foi possível enviar agora. Seu rascunho está salvo.')
      }
    } finally {
      setEnviando(false)
    }
  }

  if (edicao && existente.isPending) return <ListaCarregando />
  if (edicao && existente.error) return <ErroCarga erro={existente.error} />

  const input = (campo: keyof PautaForm, props: InputHTMLAttributes<HTMLInputElement> = {}) => (
    <input
      id={campo}
      className={clsx('campo', erroDe(campo) && 'campo-invalido')}
      value={String(form[campo] ?? '')}
      onChange={(e) => set(campo, e.target.value as never)}
      onBlur={() => tocar(campo)}
      aria-invalid={Boolean(erroDe(campo))}
      aria-describedby={erroDe(campo) ? `${campo}-erro` : undefined}
      {...props}
    />
  )

  return (
    <form onSubmit={enviarForm} noValidate className="animate-entrar pb-16 lg:pb-0">
      <Link to={edicao ? `/pautas/${id}` : '/minhas'} className="inline-flex items-center gap-1 text-sm font-semibold text-areia-500 hover:text-areia-800">
        <ArrowLeft className="h-4 w-4" /> Voltar
      </Link>
      <div className="mt-2 flex flex-wrap items-end justify-between gap-2">
        <div>
          <p className="sobretitulo">{edicao ? existente.data?.resumo.protocolo : me.secretaria?.nome}</p>
          <h1 className="titulo-pagina">{edicao ? 'Atualizar pauta' : 'Sugerir pauta'}</h1>
        </div>
        {!edicao && rascunhoSalvo && (
          <button type="button" onClick={descartar} className="btn-fantasma text-xs">
            <Trash2 className="h-3.5 w-3.5" /> Descartar rascunho
          </button>
        )}
      </div>

      <div className="mt-6 grid gap-6 lg:grid-cols-[1fr_300px]">
        <div className="grid gap-5">
          {/* Colar do WhatsApp */}
          <section className="overflow-hidden rounded-2xl bg-gradient-to-br from-lagoa-800 to-lagoa-950 text-white shadow-flutuante">
            <button
              type="button"
              className="flex w-full items-center gap-3 p-5 text-left"
              aria-expanded={mostrarColagem}
              onClick={() => setMostrarColagem((v) => !v)}
            >
              <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-white/15">
                <ClipboardPaste className="h-5 w-5" />
              </span>
              <span>
                <span className="block font-extrabold">Recebeu a pauta por mensagem?</span>
                <span className="block text-sm text-lagoa-100">Cole o texto do WhatsApp ou e-mail que a gente preenche os campos.</span>
              </span>
            </button>
            {mostrarColagem && (
              <div className="px-5 pb-5">
                <label htmlFor="colagem" className="sr-only">
                  Texto da mensagem
                </label>
                <textarea
                  id="colagem"
                  rows={5}
                  value={colagem}
                  onChange={(e) => setColagem(e.target.value)}
                  placeholder={'Ex.: Inauguração da UBS Vila Esperança dia 15/01 às 9h30, na UBS Vila Esperança, Rua das Flores, 120.\nPorta-voz: Dra. Lúcia Ferraz, secretária de Saúde\nContato: Marina (15) 99876-5432'}
                  className="w-full rounded-xl border-0 bg-white/95 p-3 text-[15px] text-areia-900 placeholder:text-areia-400 focus:ring-2 focus:ring-sol-400"
                />
                <div className="mt-3 flex items-center justify-between gap-3">
                  <p className="text-xs text-lagoa-200">O texto é lido aqui no seu aparelho e não é enviado a ninguém.</p>
                  <button type="button" onClick={preencherDaMensagem} disabled={!colagem.trim()} className="btn shrink-0 bg-sol-500 text-white hover:bg-sol-600">
                    <Wand2 className="h-4 w-4" /> Preencher
                  </button>
                </div>
              </div>
            )}
          </section>
          {resumoExtracao && (
            <p role="status" className="-mt-2 flex items-center gap-2 rounded-xl bg-lagoa-50 px-4 py-3 text-sm font-semibold text-lagoa-900 dark:bg-lagoa-950 dark:text-lagoa-100">
              <Sparkles className="h-4 w-4 shrink-0" /> {resumoExtracao}
            </p>
          )}

          <Secao numero={1} titulo="O que vamos divulgar">
            <fieldset>
              <legend className="rotulo">Tipo</legend>
              <div className={clsx('grid grid-cols-3 gap-2 sm:grid-cols-5', destacados.has('tipo') && 'animate-brilho rounded-xl')}>
                {TIPOS.map((t) => (
                  <label
                    key={t}
                    className={clsx(
                      'flex cursor-pointer flex-col items-center gap-1 rounded-xl border px-2 py-2.5 text-xs font-bold transition',
                      form.tipo === t
                        ? 'border-lagoa-600 bg-lagoa-50 text-lagoa-800 dark:border-lagoa-400 dark:bg-lagoa-950 dark:text-lagoa-200'
                        : 'border-areia-200 hover:bg-areia-100 dark:border-areia-700 dark:hover:bg-areia-800',
                    )}
                  >
                    <input type="radio" name="tipo" value={t} checked={form.tipo === t} onChange={() => set('tipo', t)} className="sr-only" />
                    <TipoIcone tipo={t} className="h-5 w-5" />
                    {ROTULO_TIPO[t]}
                  </label>
                ))}
              </div>
            </fieldset>
            <Campo id="titulo" rotulo="Título" erro={erroDe('titulo')} destaque={destacados.has('titulo')}>
              {input('titulo', { maxLength: 140, placeholder: 'Ex.: Inauguração da UBS Vila Esperança' })}
            </Campo>
            <Campo
              id="descricao"
              rotulo="Descrição"
              erro={erroDe('descricao')}
              destaque={destacados.has('descricao')}
              ajuda="O que é, para quem, números importantes (investimento, vagas, atendimentos)."
            >
              <textarea
                id="descricao"
                rows={5}
                maxLength={5000}
                className={clsx('campo', erroDe('descricao') && 'campo-invalido')}
                value={form.descricao}
                onChange={(e) => set('descricao', e.target.value)}
                onBlur={() => tocar('descricao')}
                aria-invalid={Boolean(erroDe('descricao'))}
              />
            </Campo>
          </Secao>

          <Secao numero={2} titulo="Quando e onde">
            <div className="grid gap-4 sm:grid-cols-2">
              <Campo id="dataEvento" rotulo={ROTULO_DATA[form.tipo]} erro={erroDe('dataEvento')} destaque={destacados.has('dataEvento')}>
                {input('dataEvento', { type: 'date', min: edicao ? undefined : hojeIso() })}
              </Campo>
              <Campo id="horaEvento" rotulo={form.tipo === 'EVENTO' ? 'Horário' : 'Horário (opcional)'} erro={erroDe('horaEvento')} destaque={destacados.has('horaEvento')}>
                {input('horaEvento', { type: 'time' })}
              </Campo>
            </div>
            {antecedencia && (
              <div
                role="status"
                className={clsx(
                  'flex items-start gap-3 rounded-xl p-3.5 text-sm',
                  antecedencia.n >= ANTECEDENCIA_MINIMA
                    ? 'bg-emerald-50 text-emerald-900 dark:bg-emerald-950 dark:text-emerald-100'
                    : 'bg-sol-50 text-sol-600 dark:bg-amber-950 dark:text-amber-100',
                )}
              >
                {antecedencia.n >= ANTECEDENCIA_MINIMA ? <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0" /> : <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0" />}
                <div>
                  <p className="font-bold">
                    {antecedencia.n} {antecedencia.n === 1 ? 'dia útil' : 'dias úteis'} de antecedência
                    {antecedencia.n >= ANTECEDENCIA_MINIMA ? ' — dentro do combinado' : ` — o combinado são ${ANTECEDENCIA_MINIMA}`}
                  </p>
                  {antecedencia.n < ANTECEDENCIA_MINIMA && (
                    <p className="mt-0.5">
                      Com o prazo cheio, o evento seria a partir de <strong>{dataLonga(antecedencia.minimo)}</strong>. Você pode enviar mesmo assim: a Secom avalia e o
                      atraso fica registrado.
                    </p>
                  )}
                  {antecedencia.feriados.length > 0 && (
                    <p className="mt-0.5 text-xs opacity-80">
                      Feriado no caminho: {antecedencia.feriados.map((f) => `${dataLonga(f.data)} (${f.nome})`).join(', ')}
                    </p>
                  )}
                  {antecedencia.feriadoNoDia && <p className="mt-0.5 text-xs font-bold">Atenção: o evento cai em feriado ({antecedencia.feriadoNoDia}).</p>}
                </div>
              </div>
            )}
            <Campo id="local" rotulo={ROTULO_LOCAL[form.tipo].rotulo} erro={erroDe('local')} destaque={destacados.has('local')} ajuda={ROTULO_LOCAL[form.tipo].ajuda}>
              {input('local', { maxLength: 200, placeholder: ROTULO_LOCAL[form.tipo].exemplo })}
            </Campo>
          </Secao>

          <Secao numero={3} titulo="Quem fala e com quem falar">
            <div className="grid gap-4 sm:grid-cols-2">
              <Campo id="portaVozNome" rotulo="Porta-voz" erro={erroDe('portaVozNome')} destaque={destacados.has('portaVozNome')}>
                {input('portaVozNome', { maxLength: 120, placeholder: 'Nome de quem dá entrevista' })}
              </Campo>
              <Campo id="portaVozCargo" rotulo="Cargo do porta-voz" erro={erroDe('portaVozCargo')} destaque={destacados.has('portaVozCargo')}>
                {input('portaVozCargo', { maxLength: 120, placeholder: 'Ex.: Secretária de Saúde' })}
              </Campo>
              <Campo id="contatoNome" rotulo="Contato na secretaria" erro={erroDe('contatoNome')} destaque={destacados.has('contatoNome')}>
                {input('contatoNome', { maxLength: 120, placeholder: me.nome })}
              </Campo>
              <Campo id="contatoTelefone" rotulo="Telefone do contato" erro={erroDe('contatoTelefone')} destaque={destacados.has('contatoTelefone')}>
                {input('contatoTelefone', { type: 'tel', inputMode: 'tel', autoComplete: 'tel', maxLength: 30, placeholder: '(15) 99876-5432' })}
              </Campo>
            </div>
            {!form.contatoNome && (
              <button type="button" className="justify-self-start text-xs font-bold text-lagoa-700 dark:text-lagoa-300" onClick={() => set('contatoNome', me.nome)}>
                Usar meu nome como contato
              </button>
            )}
          </Secao>

          <Secao numero={4} titulo="Extras">
            <Campo id="publicoAlvo" rotulo="Público (opcional)" erro={erroDe('publicoAlvo')}>
              {input('publicoAlvo', { maxLength: 300, placeholder: 'Ex.: moradores do bairro, idosos, empreendedores' })}
            </Campo>
            <Campo id="materiais" rotulo="Materiais de apoio (opcional)" erro={erroDe('materiais')} ajuda="Links de fotos, vídeos ou documentos.">
              {input('materiais', { maxLength: 1000, placeholder: 'https://…' })}
            </Campo>
            <div className="rounded-xl border border-areia-200 p-4 dark:border-areia-700">
              <label className="flex cursor-pointer items-start gap-3">
                <input
                  type="checkbox"
                  className="mt-1 h-4 w-4 rounded accent-lagoa-700"
                  checked={form.sigilosa}
                  onChange={(e) => set('sigilosa', e.target.checked)}
                />
                <span>
                  <span className="flex items-center gap-1.5 font-bold">
                    <Lock className="h-4 w-4" /> Pauta sigilosa até o anúncio
                  </span>
                  <span className="block text-sm text-areia-600 dark:text-areia-400">
                    A matéria não pode ser publicada antes da data abaixo. Só a sua secretaria e a Secom veem a pauta.
                  </span>
                </span>
              </label>
              {form.sigilosa && (
                <div className="mt-3 sm:w-1/2">
                  <Campo id="embargoAte" rotulo="Sigilosa até">
                    {input('embargoAte', { type: 'date', min: hojeIso() })}
                  </Campo>
                </div>
              )}
            </div>
          </Secao>
        </div>

        {/* Checklist (desktop) */}
        <aside className="hidden lg:block">
          <div className="cartao sticky top-24 p-5">
            <p className="sobretitulo">Antes de enviar</p>
            <div className="mt-3 flex items-center gap-3">
              <div className="relative h-12 w-12">
                <svg viewBox="0 0 36 36" className="h-12 w-12 -rotate-90">
                  <circle cx="18" cy="18" r="15.5" fill="none" strokeWidth="4" className="stroke-areia-200 dark:stroke-areia-700" />
                  <circle
                    cx="18"
                    cy="18"
                    r="15.5"
                    fill="none"
                    strokeWidth="4"
                    strokeLinecap="round"
                    className={clsx('transition-all duration-500', podeEnviar ? 'stroke-emerald-500' : 'stroke-lagoa-500')}
                    strokeDasharray={`${(prontos / obrigatorios.length) * 97.4} 97.4`}
                  />
                </svg>
                <span className="absolute inset-0 flex items-center justify-center text-xs font-extrabold">
                  {prontos}/{obrigatorios.length}
                </span>
              </div>
              <p className="text-sm font-semibold">{podeEnviar ? 'Tudo certo para enviar!' : 'Faltam alguns itens'}</p>
            </div>
            <ul className="mt-4 space-y-2">
              {itens.map((i) => (
                <li key={i.id} className={clsx('flex items-center gap-2 text-sm', i.ok ? 'text-areia-800 dark:text-areia-200' : 'text-areia-500')}>
                  {i.ok ? <CheckCircle2 className="h-4 w-4 text-emerald-600" /> : <Circle className={clsx('h-4 w-4', i.obrigatorio ? 'text-areia-300' : 'text-areia-200')} />}
                  {i.rotulo}
                  {!i.obrigatorio && <span className="text-xs text-areia-400">(opcional)</span>}
                </li>
              ))}
            </ul>
            {erroServidor && (
              <p role="alert" className="mt-4 rounded-xl bg-red-50 p-3 text-sm text-red-800 dark:bg-red-950 dark:text-red-200">
                {erroServidor}
              </p>
            )}
            <button type="submit" disabled={enviando} className="btn-primario mt-5 w-full">
              {enviando && <Girando />} {edicao ? 'Salvar alterações' : 'Enviar para a Secom'}
            </button>
            {!edicao && rascunhoSalvo && <p className="mt-2 text-center text-xs text-areia-400">Rascunho salvo neste aparelho</p>}
          </div>
        </aside>
      </div>

      {/* Barra de envio (celular) */}
      <div className="fixed inset-x-0 bottom-[60px] z-20 border-t border-areia-200 bg-white/95 px-4 py-3 backdrop-blur lg:hidden dark:border-areia-800 dark:bg-areia-900/95">
        {erroServidor && (
          <p role="alert" className="mb-2 text-xs font-semibold text-red-700 dark:text-red-300">
            {erroServidor}
          </p>
        )}
        <div className="flex items-center gap-3">
          <p className="text-sm font-bold">
            {prontos}/{obrigatorios.length}
            <span className="block text-xs font-medium text-areia-500">itens prontos</span>
          </p>
          <button type="submit" disabled={enviando} className="btn-primario flex-1">
            {enviando && <Girando />} {edicao ? 'Salvar' : 'Enviar para a Secom'}
          </button>
        </div>
      </div>
    </form>
  )
}
