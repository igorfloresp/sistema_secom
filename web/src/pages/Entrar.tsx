import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { ArrowRight, BarChart3, Building2, ChevronDown, Clock3, HardHat, KanbanSquare, Newspaper, Smartphone } from 'lucide-react'
import clsx from 'clsx'
import { useAuth } from '@/auth/AuthProvider'
import { usePersonas } from '@/hooks/consultas'
import { Girando } from '@/components/Estados'
import { Marca } from '@/components/Logo'
import { inicioDo } from '@/lib/rotas'
import type { Persona } from '@/lib/tipos'

const ICONE_PERSONA: Record<string, typeof Smartphone> = {
  'marina.saude': Smartphone,
  'carlos.obras': HardHat,
  'ricardo.secom': KanbanSquare,
  'paula.secom': Newspaper,
  'fernando.secom': BarChart3,
}

function Ondas() {
  return (
    <svg aria-hidden className="absolute inset-x-0 bottom-0 h-40 w-[200%] animate-onda text-lagoa-400/25" viewBox="0 0 1200 160" preserveAspectRatio="none">
      <path fill="currentColor" d="M0 80c100-40 200-40 300 0s200 40 300 0 200-40 300 0 200 40 300 0v80H0z" />
      <path fill="currentColor" opacity=".6" d="M0 110c100-30 200-30 300 0s200 30 300 0 200-30 300 0 200 30 300 0v50H0z" />
    </svg>
  )
}

export default function Entrar() {
  const { sessao, me, entrar, entrarComoPersona } = useAuth()
  const navigate = useNavigate()
  const destino = (useLocation().state as { de?: string } | null)?.de
  const personas = usePersonas()
  const [entrando, setEntrando] = useState<string | null>(null)
  const [erro, setErro] = useState<{ texto: string; origem: 'persona' | 'email' } | null>(null)
  const formEmail = useRef<HTMLFormElement>(null)
  const [mostrarEmail, setMostrarEmail] = useState(false)
  const [email, setEmail] = useState('')
  const [senha, setSenha] = useState('')
  const [acordando, setAcordando] = useState(false)

  // O plano grátis do Render "dorme": se a API demorar, explicamos em vez de travar.
  useEffect(() => {
    if (!personas.isPending) return
    const t = setTimeout(() => setAcordando(true), 2500)
    return () => clearTimeout(t)
  }, [personas.isPending])

  // O formulário abre no fim da página: traz para a vista e já põe o cursor no e-mail.
  useEffect(() => {
    if (!mostrarEmail) return
    const form = formEmail.current
    form?.scrollIntoView({ behavior: 'smooth', block: 'end' })
    form?.querySelector<HTMLInputElement>('#email')?.focus({ preventScroll: true })
  }, [mostrarEmail])

  if (sessao && me) return <Navigate to={destino ?? inicioDo(me.papel)} replace />

  const comoPersona = async (p: Persona) => {
    setErro(null)
    setEntrando(p.chave)
    try {
      await entrarComoPersona(p.chave)
      navigate(destino ?? '/', { replace: true })
    } catch (e) {
      setErro({ texto: (e as Error).message, origem: 'persona' })
      setEntrando(null)
    }
  }

  const comEmail = async (e: FormEvent) => {
    e.preventDefault()
    setErro(null)
    setEntrando('email')
    try {
      await entrar(email, senha)
      navigate(destino ?? '/', { replace: true })
    } catch (err) {
      setErro({ texto: (err as Error).message, origem: 'email' })
      setEntrando(null)
    }
  }

  const listaPersonas = personas.data?.personas ?? []

  return (
    <div className="grid min-h-screen lg:grid-cols-[1.05fr_1fr]">
      {/* Painel da marca */}
      <section className="relative hidden overflow-hidden bg-gradient-to-br from-lagoa-900 via-lagoa-800 to-lagoa-950 p-12 text-white lg:flex lg:flex-col">
        <div aria-hidden className="absolute right-16 top-20 h-28 w-28 rounded-full bg-sol-400 opacity-90 blur-[1px]" />
        <div className="relative">
          <div className="inline-flex rounded-2xl bg-white/95 px-3 py-2 text-areia-900">
            <Marca />
          </div>
        </div>
        <div className="relative mt-auto max-w-lg pb-24">
          <p className="sobretitulo !text-lagoa-200">Prefeitura de Lagoa Serena</p>
          <h1 className="mt-3 text-5xl font-extrabold leading-[1.05] tracking-tight">
            Da sugestão da secretaria
            <br />à matéria publicada.
          </h1>
          <p className="mt-5 text-lg text-lagoa-100">
            Um só canal para as 12 secretarias, prazos que se contam sozinhos e o relatório do prefeito pronto no fim do mês.
          </p>
          <ul className="mt-8 grid gap-3 text-sm text-lagoa-50">
            <li className="flex items-center gap-3">
              <Building2 className="h-5 w-5 text-sol-400" /> Cada secretaria vê só as próprias pautas
            </li>
            <li className="flex items-center gap-3">
              <Clock3 className="h-5 w-5 text-sol-400" /> 5 dias úteis de antecedência e resposta em 2, contados automaticamente
            </li>
            <li className="flex items-center gap-3">
              <Newspaper className="h-5 w-5 text-sol-400" /> Link da matéria publicado direto para quem sugeriu
            </li>
          </ul>
        </div>
        <Ondas />
      </section>

      {/* Acesso */}
      <section className="flex items-center justify-center px-5 py-10 sm:px-10">
        <div className="w-full max-w-md animate-entrar">
          <div className="mb-8 lg:hidden">
            <Marca />
            <h1 className="mt-6 text-3xl font-extrabold tracking-tight">Da sugestão à matéria publicada.</h1>
          </div>

          <p className="sobretitulo">Demonstração</p>
          <h2 className="mt-1 text-2xl font-extrabold tracking-tight">Entre como uma das pessoas do case</h2>
          <p className="mt-2 text-sm text-areia-600 dark:text-areia-400">
            Cada perfil enxerga o sistema de um jeito. Experimente o fluxo completo trocando de pessoa.
          </p>

          {acordando && personas.isPending && (
            <div role="status" className="mt-5 flex items-start gap-3 rounded-2xl bg-lagoa-50 p-4 text-sm text-lagoa-900 dark:bg-lagoa-950 dark:text-lagoa-100">
              <Girando className="mt-0.5 h-4 w-4 shrink-0" />
              <p>
                <strong>Ligando o servidor…</strong> A API está no plano gratuito e "dorme" quando ninguém usa. A primeira visita pode levar até um minuto.
              </p>
            </div>
          )}

          <div className="mt-6 grid gap-3">
            {personas.isPending &&
              Array.from({ length: 5 }, (_, i) => <div key={i} className="h-[76px] animate-pulse rounded-2xl bg-areia-200/70 dark:bg-areia-800" />)}
            {listaPersonas.map((p, i) => {
              const Icone = ICONE_PERSONA[p.chave] ?? Smartphone
              return (
                <button
                  key={p.chave}
                  type="button"
                  disabled={entrando !== null}
                  onClick={() => comoPersona(p)}
                  style={{ animationDelay: `${i * 60}ms` }}
                  className="cartao group flex animate-entrar items-center gap-4 p-4 text-left transition hover:-translate-y-0.5 hover:border-lagoa-300 hover:shadow-flutuante disabled:opacity-60 dark:hover:border-lagoa-700"
                >
                  <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-lagoa-50 text-lagoa-700 transition group-hover:bg-lagoa-700 group-hover:text-white dark:bg-lagoa-950 dark:text-lagoa-300">
                    {entrando === p.chave ? <Girando className="h-5 w-5" /> : <Icone className="h-5 w-5" />}
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="block font-bold">
                      {p.titulo} <span className="font-medium text-areia-500">· {p.nome}</span>
                    </span>
                    <span className="block text-sm text-areia-600 dark:text-areia-400">{p.descricao}</span>
                  </span>
                  <ArrowRight className="h-4 w-4 shrink-0 text-areia-400 transition group-hover:translate-x-0.5 group-hover:text-lagoa-600" />
                </button>
              )
            })}
            {personas.data && !personas.data.habilitado && (
              <p className="rounded-2xl bg-areia-100 p-4 text-sm dark:bg-areia-800">O modo demonstração está desligado neste ambiente.</p>
            )}
            {personas.isError && (
              <p className="rounded-2xl bg-red-50 p-4 text-sm text-red-800">Não conseguimos falar com o servidor agora. Atualize a página em instantes.</p>
            )}
          </div>

          {erro?.origem === 'persona' && (
            <p role="alert" className="mt-4 rounded-xl bg-red-50 p-3 text-sm font-medium text-red-800 dark:bg-red-950 dark:text-red-200">
              {erro.texto}
            </p>
          )}

          <div className="mt-8 border-t border-areia-200 pt-6 dark:border-areia-800">
            <button
              type="button"
              className="flex w-full items-center justify-between text-sm font-bold text-areia-700 dark:text-areia-300"
              aria-expanded={mostrarEmail}
              onClick={() => setMostrarEmail((v) => !v)}
            >
              Entrar com e-mail e senha
              <ChevronDown className={clsx('h-4 w-4 transition', mostrarEmail && 'rotate-180')} />
            </button>
            {mostrarEmail && (
              <form ref={formEmail} onSubmit={comEmail} className="mt-4 scroll-mb-6 space-y-4">
                <div>
                  <label htmlFor="email" className="rotulo">
                    E-mail
                  </label>
                  <input id="email" type="email" autoComplete="email" required className="campo" value={email} onChange={(e) => setEmail(e.target.value)} />
                </div>
                <div>
                  <label htmlFor="senha" className="rotulo">
                    Senha
                  </label>
                  <input
                    id="senha"
                    type="password"
                    autoComplete="current-password"
                    required
                    className="campo"
                    value={senha}
                    onChange={(e) => setSenha(e.target.value)}
                  />
                </div>
                {erro?.origem === 'email' && (
                  <p role="alert" className="rounded-xl bg-red-50 p-3 text-sm font-medium text-red-800 dark:bg-red-950 dark:text-red-200">
                    {erro.texto}
                  </p>
                )}
                <button type="submit" className="btn-primario w-full" disabled={entrando !== null}>
                  {entrando === 'email' && <Girando />} Entrar
                </button>
              </form>
            )}
          </div>
        </div>
      </section>
    </div>
  )
}
