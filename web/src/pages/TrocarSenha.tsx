import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Eye, EyeOff, KeyRound, LogOut } from 'lucide-react'
import clsx from 'clsx'
import { useQueryClient } from '@tanstack/react-query'
import { useAuth, useMe } from '@/auth/AuthProvider'
import { Marca } from '@/components/Logo'
import { Girando } from '@/components/Estados'
import { useToast } from '@/components/Toast'
import { ErroApi, enviar } from '@/lib/api'
import { avaliarSenha } from '@/lib/equipe'
import { inicioDo } from '@/lib/rotas'

const FORCA = ['', 'Fraca', 'Boa', 'Forte']
const COR_FORCA = ['bg-areia-200 dark:bg-areia-700', 'bg-amber-500', 'bg-lagoa-500', 'bg-emerald-600']

/** Criar a própria senha (obrigatório depois da senha provisória) ou trocar quando quiser. */
export default function TrocarSenha() {
  const me = useMe()
  const { sair } = useAuth()
  const qc = useQueryClient()
  const navigate = useNavigate()
  const toast = useToast()
  const [senha, setSenha] = useState('')
  const [confirmacao, setConfirmacao] = useState('')
  const [ver, setVer] = useState(false)
  const [tentou, setTentou] = useState(false)
  const [erro, setErro] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  const avaliacao = avaliarSenha(senha)
  const diferentes = confirmacao.length > 0 && confirmacao !== senha
  const obrigatoria = me.senhaProvisoria

  const salvar = async (e: FormEvent) => {
    e.preventDefault()
    setTentou(true)
    setErro(null)
    if (!avaliacao.valida || senha !== confirmacao) return
    setEnviando(true)
    try {
      await enviar('/me/senha', { senha })
      await qc.invalidateQueries({ queryKey: ['me'] })
      toast.sucesso('Senha criada', 'Use esta senha nos próximos acessos.')
      navigate(inicioDo(me.papel), { replace: true })
    } catch (ex) {
      setErro(ex instanceof ErroApi ? (Object.values(ex.campos ?? {})[0] ?? ex.message) : 'Não foi possível salvar.')
    } finally {
      setEnviando(false)
    }
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-gradient-to-b from-lagoa-50 to-areia-50 px-4 py-10 dark:from-lagoa-950 dark:to-areia-950">
      <main className="cartao w-full max-w-md p-6 sm:p-8">
        <Marca />
        <div className="mt-6 flex items-center gap-3">
          <span className="rounded-2xl bg-lagoa-100 p-2.5 text-lagoa-700 dark:bg-lagoa-900 dark:text-lagoa-200">
            <KeyRound className="h-5 w-5" />
          </span>
          <h1 className="text-xl font-extrabold">{obrigatoria ? `Boas-vindas, ${me.nome.split(' ')[0]}!` : 'Trocar senha'}</h1>
        </div>
        <p className="mt-2 text-sm text-areia-600 dark:text-areia-300">
          {obrigatoria
            ? 'Você entrou com uma senha provisória. Crie agora a sua, que só você vai saber.'
            : 'Escolha uma senha nova para entrar no sistema de pautas.'}
        </p>

        {me.demonstracao ? (
          <div className="mt-6 space-y-4">
            <p className="rounded-xl bg-sky-50 px-3 py-2 text-sm text-sky-900 dark:bg-sky-950 dark:text-sky-100">
              Na demonstração, a senha das personas é fixa. Para testar este fluxo, cadastre uma pessoa nova na tela Equipe.
            </p>
            <Link to={inicioDo(me.papel)} className="btn-secundario w-full">
              Voltar
            </Link>
          </div>
        ) : (
          <form onSubmit={salvar} noValidate className="mt-6 space-y-4">
            <input type="email" autoComplete="username" value={me.email} readOnly hidden />
            <div>
              <label htmlFor="nova-senha" className="rotulo">
                Nova senha
              </label>
              <div className="relative">
                <input
                  id="nova-senha"
                  type={ver ? 'text' : 'password'}
                  autoComplete="new-password"
                  className={clsx('campo pr-11', tentou && !avaliacao.valida && 'campo-invalido')}
                  value={senha}
                  onChange={(e) => setSenha(e.target.value)}
                  aria-describedby="nova-senha-ajuda"
                  aria-invalid={tentou && !avaliacao.valida}
                  autoFocus
                />
                <button
                  type="button"
                  className="absolute inset-y-0 right-0 flex w-11 items-center justify-center text-areia-500 hover:text-areia-800 dark:hover:text-areia-200"
                  onClick={() => setVer((v) => !v)}
                  aria-label={ver ? 'Esconder a senha' : 'Mostrar a senha'}
                  aria-pressed={ver}
                >
                  {ver ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                </button>
              </div>
              <div className="mt-2 flex gap-1" aria-hidden>
                {[1, 2, 3].map((n) => (
                  <span key={n} className={clsx('h-1.5 flex-1 rounded-full', avaliacao.forca >= n ? COR_FORCA[avaliacao.forca] : COR_FORCA[0])} />
                ))}
              </div>
              <p id="nova-senha-ajuda" className={clsx('ajuda', tentou && !avaliacao.valida && 'font-semibold text-red-700 dark:text-red-300')} aria-live="polite">
                {senha ? [FORCA[avaliacao.forca], avaliacao.aviso].filter(Boolean).join(' · ') : 'Pelo menos 8 caracteres.'}
              </p>
            </div>
            <div>
              <label htmlFor="confirmar-senha" className="rotulo">
                Repita a senha
              </label>
              <input
                id="confirmar-senha"
                type={ver ? 'text' : 'password'}
                autoComplete="new-password"
                className={clsx('campo', (diferentes || (tentou && confirmacao !== senha)) && 'campo-invalido')}
                value={confirmacao}
                onChange={(e) => setConfirmacao(e.target.value)}
                aria-describedby="confirmar-senha-ajuda"
              />
              {(diferentes || (tentou && confirmacao !== senha)) && (
                <p id="confirmar-senha-ajuda" className="mt-1.5 text-xs font-semibold text-red-700 dark:text-red-300">
                  As duas senhas não são iguais.
                </p>
              )}
            </div>

            {erro && (
              <p role="alert" className="rounded-xl bg-red-50 px-3 py-2 text-sm font-semibold text-red-800 dark:bg-red-950 dark:text-red-200">
                {erro}
              </p>
            )}

            <button type="submit" className="btn-primario w-full" disabled={enviando}>
              {enviando ? <Girando /> : <KeyRound className="h-4 w-4" />} {obrigatoria ? 'Criar minha senha' : 'Salvar nova senha'}
            </button>
            {obrigatoria ? (
              <button
                type="button"
                className="btn-fantasma w-full"
                onClick={async () => {
                  await sair()
                  navigate('/entrar')
                }}
              >
                <LogOut className="h-4 w-4" /> Sair
              </button>
            ) : (
              <Link to={inicioDo(me.papel)} className="btn-fantasma w-full">
                Cancelar
              </Link>
            )}
          </form>
        )}
      </main>
    </div>
  )
}
