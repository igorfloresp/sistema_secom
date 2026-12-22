import { useMemo, useState, type FormEvent } from 'react'
import { Check, Copy, KeyRound, Newspaper, Pencil, Search, ShieldCheck, Sparkles, UserCheck, UserPlus, Users, UserX } from 'lucide-react'
import clsx from 'clsx'
import { useMe } from '@/auth/AuthProvider'
import { useAcoesEquipe, useEquipe, useSecretarias } from '@/hooks/consultas'
import { Dialogo, RodapeDialogo } from '@/components/Dialogo'
import { ErroCarga, Girando, ListaCarregando, Vazio } from '@/components/Estados'
import { SecretariaChip } from '@/components/Selos'
import { useToast } from '@/components/Toast'
import { ErroApi } from '@/lib/api'
import { contarPorPapel, filtrarEquipe, linkWhatsApp, mensagemDeAcesso, type FiltroPapel } from '@/lib/equipe'
import { dataCurta } from '@/lib/formato'
import { formatarTelefone, telefoneValido } from '@/lib/validacao'
import type { Credenciais, DadosMembro, Membro, Papel } from '@/lib/tipos'

const FILTROS: { valor: FiltroPapel; rotulo: string }[] = [
  { valor: 'TODOS', rotulo: 'Todos' },
  { valor: 'SECRETARIA', rotulo: 'Assessorias' },
  { valor: 'JORNALISTA', rotulo: 'Jornalistas' },
  { valor: 'EDITOR', rotulo: 'Editores' },
  { valor: 'GESTOR', rotulo: 'Gestores' },
]

const PAPEIS: { valor: Papel; rotulo: string; descricao: string; cargo: string }[] = [
  { valor: 'SECRETARIA', rotulo: 'Assessoria de secretaria', descricao: 'Sugere pautas e acompanha as da própria secretaria.', cargo: 'Assessora de comunicação' },
  { valor: 'JORNALISTA', rotulo: 'Jornalista da Secom', descricao: 'Produz as matérias que receber.', cargo: 'Repórter' },
  { valor: 'EDITOR', rotulo: 'Editor(a) da Secom', descricao: 'Analisa, aprova e distribui as pautas.', cargo: 'Editora' },
  { valor: 'GESTOR', rotulo: 'Gestor(a)', descricao: 'Vê tudo, o painel e o relatório. Cadastra qualquer pessoa.', cargo: 'Secretário de Comunicação' },
]

const ROTULO_CURTO: Record<Papel, string> = {
  SECRETARIA: 'Assessoria',
  JORNALISTA: 'Jornalista',
  EDITOR: 'Editor(a)',
  GESTOR: 'Gestor(a)',
}

const iniciais = (nome: string) =>
  nome
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0])
    .join('')
    .toUpperCase()

const primeiroNome = (nome: string) => nome.trim().split(/\s+/)[0]

type Confirmacao = { tipo: 'desativar' | 'senha'; membro: Membro }

export default function Equipe() {
  const me = useMe()
  const equipe = useEquipe()
  const acoes = useAcoesEquipe()
  const toast = useToast()
  const [busca, setBusca] = useState('')
  const [papel, setPapel] = useState<FiltroPapel>('TODOS')
  const [mostrarDesativadas, setMostrarDesativadas] = useState(false)
  const [formulario, setFormulario] = useState<{ membro?: Membro } | null>(null)
  const [credenciais, setCredenciais] = useState<{ dados: Credenciais; motivo: MotivoCredenciais } | null>(null)
  const [confirmacao, setConfirmacao] = useState<Confirmacao | null>(null)

  const membros = useMemo(() => equipe.data ?? [], [equipe.data])
  const contagem = useMemo(() => contarPorPapel(membros), [membros])
  const desativadas = membros.filter((m) => !m.ativo).length
  const lista = useMemo(() => filtrarEquipe(membros, busca, papel, mostrarDesativadas), [membros, busca, papel, mostrarDesativadas])

  const reativar = async (m: Membro) => {
    try {
      setCredenciais({ dados: await acoes.reativar.mutateAsync(m.id), motivo: 'reativacao' })
    } catch (e) {
      toast.erro('Não foi possível reativar', e instanceof ErroApi ? e.message : undefined)
    }
  }

  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="sobretitulo">Secom</p>
          <h1 className="titulo-pagina">Equipe</h1>
          <p className="mt-1 max-w-xl text-sm text-areia-600 dark:text-areia-400">
            Quem usa o sistema de pautas: as assessorias das secretarias e a equipe da Secom.
            {me.papel === 'EDITOR' && ' Você cadastra assessorias e jornalistas; editores e gestores, só um gestor.'}
          </p>
        </div>
        <button type="button" className="btn-primario" onClick={() => setFormulario({})}>
          <UserPlus className="h-4 w-4" /> Adicionar pessoa
        </button>
      </header>

      <div className="space-y-3">
        <label className="relative block max-w-md">
          <span className="sr-only">Buscar na equipe</span>
          <Search aria-hidden className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-areia-400" />
          <input
            type="search"
            className="campo pl-10"
            placeholder="Buscar por nome, e-mail, cargo ou secretaria"
            value={busca}
            onChange={(e) => setBusca(e.target.value)}
          />
        </label>
        <div className="flex flex-wrap items-center gap-2" role="group" aria-label="Filtrar por papel">
          {FILTROS.map((f) => (
            <button
              key={f.valor}
              type="button"
              aria-pressed={papel === f.valor}
              onClick={() => setPapel(f.valor)}
              className={clsx(
                'rounded-full px-3.5 py-1.5 text-sm font-semibold ring-1 transition',
                papel === f.valor
                  ? 'bg-lagoa-700 text-white ring-lagoa-700 dark:bg-lagoa-500 dark:text-lagoa-950 dark:ring-lagoa-500'
                  : 'bg-white text-areia-700 ring-areia-200 hover:bg-areia-100 dark:bg-areia-900 dark:text-areia-200 dark:ring-areia-700 dark:hover:bg-areia-800',
              )}
            >
              {f.rotulo} <span className="tabular-nums opacity-70">{contagem[f.valor]}</span>
            </button>
          ))}
          {desativadas > 0 && (
            <label className="ml-1 flex cursor-pointer items-center gap-2 text-sm font-semibold text-areia-600 dark:text-areia-300">
              <input
                type="checkbox"
                className="h-4 w-4 rounded border-areia-300 text-lagoa-600 focus:ring-lagoa-500"
                checked={mostrarDesativadas}
                onChange={(e) => setMostrarDesativadas(e.target.checked)}
              />
              Mostrar desativadas ({desativadas})
            </label>
          )}
        </div>
      </div>

      {equipe.isPending ? (
        <ListaCarregando linhas={6} />
      ) : equipe.isError ? (
        <ErroCarga erro={equipe.error} tentar={() => equipe.refetch()} />
      ) : lista.length === 0 ? (
        <Vazio
          icone={<Users className="h-6 w-6" />}
          titulo={busca ? 'Ninguém encontrado' : 'Ninguém aqui ainda'}
          texto={busca ? 'Confira a grafia ou busque pela secretaria.' : 'Cadastre a primeira pessoa deste grupo.'}
        />
      ) : (
        <ul className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
          {lista.map((m) => (
            <CartaoMembro
              key={m.id}
              membro={m}
              aoEditar={() => setFormulario({ membro: m })}
              aoGerarSenha={() => setConfirmacao({ tipo: 'senha', membro: m })}
              aoDesativar={() => setConfirmacao({ tipo: 'desativar', membro: m })}
              aoReativar={() => reativar(m)}
              reativando={acoes.reativar.isPending && acoes.reativar.variables === m.id}
            />
          ))}
        </ul>
      )}

      <FormularioMembro
        aberto={formulario !== null}
        membro={formulario?.membro}
        aoFechar={() => setFormulario(null)}
        aoCadastrar={(c) => {
          setFormulario(null)
          setCredenciais({ dados: c, motivo: 'cadastro' })
        }}
      />

      <Confirmar
        confirmacao={confirmacao}
        aoFechar={() => setConfirmacao(null)}
        aoGerarSenha={(c) => {
          setConfirmacao(null)
          setCredenciais({ dados: c, motivo: 'nova-senha' })
        }}
      />

      <DialogoCredenciais credenciais={credenciais} aoFechar={() => setCredenciais(null)} />
    </div>
  )
}

function CartaoMembro({
  membro: m,
  aoEditar,
  aoGerarSenha,
  aoDesativar,
  aoReativar,
  reativando,
}: {
  membro: Membro
  aoEditar: () => void
  aoGerarSenha: () => void
  aoDesativar: () => void
  aoReativar: () => void
  reativando: boolean
}) {
  const podeEditar = m.ativo && !m.protegido && (m.gerenciavel || m.eu)
  const podeGerenciar = !m.protegido && m.gerenciavel && !m.eu

  return (
    <li className={clsx('cartao flex flex-col p-4', !m.ativo && 'opacity-70')}>
      <div className="flex items-start gap-3">
        <span
          aria-hidden
          className={clsx(
            'flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-sm font-extrabold text-white',
            !m.ativo && 'grayscale',
            !m.secretaria && 'bg-lagoa-600',
          )}
          style={m.secretaria ? { backgroundColor: m.secretaria.cor } : undefined}
        >
          {iniciais(m.nome)}
        </span>
        <div className="min-w-0 flex-1">
          <p className="truncate font-bold">
            {m.nome}
            {m.eu && <span className="ml-1.5 text-xs font-semibold text-areia-500">(você)</span>}
          </p>
          <p className="truncate text-sm text-areia-600 dark:text-areia-300">{m.cargo ?? ROTULO_CURTO[m.papel]}</p>
          <p className="truncate text-xs text-areia-500 dark:text-areia-400" title={m.email}>
            {m.email}
          </p>
        </div>
      </div>

      <div className="mt-3 flex flex-wrap items-center gap-1.5 text-xs font-bold">
        <span className="rounded-full bg-areia-100 px-2.5 py-1 text-areia-700 dark:bg-areia-800 dark:text-areia-200">{ROTULO_CURTO[m.papel]}</span>
        {m.secretaria && (
          <span className="rounded-full bg-areia-100 px-2.5 py-1 dark:bg-areia-800">
            <SecretariaChip secretaria={m.secretaria} />
          </span>
        )}
        {!m.ativo && (
          <span className="rounded-full bg-red-100 px-2.5 py-1 text-red-800 dark:bg-red-950 dark:text-red-200">
            Desativada{m.desativadoEm && ` em ${dataCurta(m.desativadoEm.slice(0, 10))}`}
          </span>
        )}
        {m.ativo && m.senhaProvisoria && (
          <span className="rounded-full bg-amber-100 px-2.5 py-1 text-amber-900 dark:bg-amber-950 dark:text-amber-200" title="Ainda não criou a própria senha">
            Senha provisória
          </span>
        )}
        {m.papel === 'JORNALISTA' && m.pautasEmProducao > 0 && (
          <span className="inline-flex items-center gap-1 rounded-full bg-lagoa-100 px-2.5 py-1 text-lagoa-800 dark:bg-lagoa-950 dark:text-lagoa-200">
            <Newspaper className="h-3 w-3" /> {m.pautasEmProducao} em produção
          </span>
        )}
        {m.protegido && (
          <span className="inline-flex items-center gap-1 rounded-full bg-sky-100 px-2.5 py-1 text-sky-800 dark:bg-sky-950 dark:text-sky-200">
            <Sparkles className="h-3 w-3" /> Demonstração
          </span>
        )}
      </div>

      <div className="mt-auto pt-3">
        {/* A permissão vem antes: para o editor, "só um gestor pode alterar" explica melhor do que "é da demonstração". */}
        {!m.gerenciavel && !m.eu ? (
          <p className="flex items-center gap-1 text-xs text-areia-500 dark:text-areia-400">
            <ShieldCheck className="h-3.5 w-3.5" /> Só um gestor pode alterar.
          </p>
        ) : m.protegido ? (
          <p className="text-xs text-areia-500 dark:text-areia-400">Pessoa da demonstração. Para testar, cadastre uma pessoa nova.</p>
        ) : (
          <div className="-mx-1.5 flex flex-wrap gap-1">
            {podeEditar && (
              <button type="button" className="btn-fantasma min-h-9 px-2.5 text-xs" onClick={aoEditar}>
                <Pencil className="h-3.5 w-3.5" /> Editar
              </button>
            )}
            {podeGerenciar && m.ativo && (
              <>
                <button type="button" className="btn-fantasma min-h-9 px-2.5 text-xs" onClick={aoGerarSenha}>
                  <KeyRound className="h-3.5 w-3.5" /> Nova senha
                </button>
                <button type="button" className="btn-fantasma min-h-9 px-2.5 text-xs text-red-700 dark:text-red-300" onClick={aoDesativar}>
                  <UserX className="h-3.5 w-3.5" /> Desativar
                </button>
              </>
            )}
            {podeGerenciar && !m.ativo && (
              <button type="button" className="btn-secundario min-h-9 px-3 text-xs" onClick={aoReativar} disabled={reativando}>
                {reativando ? <Girando /> : <UserCheck className="h-3.5 w-3.5" />} Reativar
              </button>
            )}
          </div>
        )}
      </div>
    </li>
  )
}

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

function FormularioMembro({
  aberto,
  membro,
  aoFechar,
  aoCadastrar,
}: {
  aberto: boolean
  membro?: Membro
  aoFechar: () => void
  aoCadastrar: (c: Credenciais) => void
}) {
  // Remonta a cada abertura, para o formulário começar com os dados certos.
  return (
    <Dialogo
      aberto={aberto}
      aoFechar={aoFechar}
      titulo={membro ? `Editar ${primeiroNome(membro.nome)}` : 'Adicionar pessoa'}
      descricao={membro ? undefined : 'A pessoa recebe uma senha provisória e cria a própria no primeiro acesso.'}
      largura="lg"
    >
      {aberto && <CamposMembro key={membro?.id ?? 'novo'} membro={membro} aoFechar={aoFechar} aoCadastrar={aoCadastrar} />}
    </Dialogo>
  )
}

function CamposMembro({ membro, aoFechar, aoCadastrar }: { membro?: Membro; aoFechar: () => void; aoCadastrar: (c: Credenciais) => void }) {
  const me = useMe()
  const secretarias = useSecretarias()
  const acoes = useAcoesEquipe()
  const toast = useToast()
  const [nome, setNome] = useState(membro?.nome ?? '')
  const [email, setEmail] = useState('')
  const [papel, setPapel] = useState<Papel>(membro?.papel ?? 'SECRETARIA')
  const [secretariaId, setSecretariaId] = useState<number | ''>(membro?.secretaria?.id ?? '')
  const [cargo, setCargo] = useState(membro?.cargo ?? '')
  const [telefone, setTelefone] = useState(membro?.telefone ?? '')
  const [tentou, setTentou] = useState(false)
  const [erro, setErro] = useState<string | null>(null)

  const editandoAMim = membro?.eu ?? false
  const papeisPermitidos = PAPEIS.filter((p) => me.papel === 'GESTOR' || p.valor === 'SECRETARIA' || p.valor === 'JORNALISTA')
  const enviando = acoes.cadastrar.isPending || acoes.editar.isPending

  const erros = {
    nome: nome.trim().length < 3 ? 'Informe o nome completo' : undefined,
    email: !membro && !EMAIL.test(email.trim()) ? 'Informe um e-mail válido' : undefined,
    secretaria: papel === 'SECRETARIA' && !secretariaId ? 'Escolha a secretaria' : undefined,
    telefone: telefone.trim() && !telefoneValido(telefone) ? 'Use DDD + número, por exemplo (11) 98765-4321' : undefined,
  }
  const valido = !Object.values(erros).some(Boolean)

  const enviar = async (e: FormEvent) => {
    e.preventDefault()
    setTentou(true)
    setErro(null)
    if (!valido) return
    const dados: DadosMembro = {
      nome: nome.trim(),
      papel,
      secretariaId: papel === 'SECRETARIA' ? Number(secretariaId) : undefined,
      cargo: cargo.trim() || undefined,
      telefone: telefone.trim() || undefined,
    }
    try {
      if (membro) {
        await acoes.editar.mutateAsync({ id: membro.id, dados })
        toast.sucesso('Dados atualizados', nome.trim())
        aoFechar()
      } else {
        aoCadastrar(await acoes.cadastrar.mutateAsync({ ...dados, email: email.trim() }))
      }
    } catch (ex) {
      setErro(ex instanceof ErroApi ? (Object.values(ex.campos ?? {})[0] ?? ex.message) : 'Não foi possível salvar.')
    }
  }

  const mostrar = (campo: keyof typeof erros) => (tentou ? erros[campo] : undefined)

  return (
    <form id="form-membro" onSubmit={enviar} noValidate className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-2">
        <div className="sm:col-span-2">
          <label htmlFor="eq-nome" className="rotulo">
            Nome completo
          </label>
          <input
            id="eq-nome"
            className={clsx('campo', mostrar('nome') && 'campo-invalido')}
            value={nome}
            onChange={(e) => setNome(e.target.value)}
            autoComplete="off"
            aria-invalid={Boolean(mostrar('nome'))}
            aria-describedby={mostrar('nome') ? 'eq-nome-erro' : undefined}
          />
          {mostrar('nome') && (
            <p id="eq-nome-erro" className="mt-1.5 text-xs font-semibold text-red-700 dark:text-red-300">
              {mostrar('nome')}
            </p>
          )}
        </div>

        <div className="sm:col-span-2">
          <label htmlFor="eq-email" className="rotulo">
            E-mail de trabalho
          </label>
          {membro ? (
            <p id="eq-email" className="text-sm text-areia-700 dark:text-areia-300">
              {membro.email} <span className="text-xs text-areia-500">(é o login; não muda)</span>
            </p>
          ) : (
            <>
              <input
                id="eq-email"
                type="email"
                inputMode="email"
                className={clsx('campo', mostrar('email') && 'campo-invalido')}
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="nome@lagoaserena.gov.br"
                autoComplete="off"
                aria-invalid={Boolean(mostrar('email'))}
                aria-describedby="eq-email-ajuda"
              />
              <p id="eq-email-ajuda" className={clsx('ajuda', mostrar('email') && 'font-semibold text-red-700 dark:text-red-300')}>
                {mostrar('email') ?? 'É com ele que a pessoa vai entrar.'}
              </p>
            </>
          )}
        </div>
      </div>

      <fieldset>
        <legend className="rotulo">Papel no sistema</legend>
        {editandoAMim && <p className="ajuda -mt-1 mb-2">Você não pode mudar o seu próprio papel.</p>}
        <div className="grid gap-2 sm:grid-cols-2">
          {papeisPermitidos.map((p) => (
            <label
              key={p.valor}
              className={clsx(
                'flex cursor-pointer gap-3 rounded-xl border p-3 transition has-[:focus-visible]:ring-2 has-[:focus-visible]:ring-lagoa-500/40',
                papel === p.valor
                  ? 'border-lagoa-500 bg-lagoa-50 dark:border-lagoa-400 dark:bg-lagoa-950'
                  : 'border-areia-200 hover:bg-areia-50 dark:border-areia-700 dark:hover:bg-areia-800',
                editandoAMim && papel !== p.valor && 'pointer-events-none opacity-40',
              )}
            >
              <input
                type="radio"
                name="papel"
                className="mt-0.5 h-4 w-4 shrink-0 text-lagoa-600 focus:ring-lagoa-500"
                checked={papel === p.valor}
                onChange={() => setPapel(p.valor)}
                disabled={editandoAMim}
              />
              <span>
                <span className="block text-sm font-bold">{p.rotulo}</span>
                <span className="block text-xs text-areia-600 dark:text-areia-400">{p.descricao}</span>
              </span>
            </label>
          ))}
        </div>
      </fieldset>

      <div className="grid gap-4 sm:grid-cols-2">
        {papel === 'SECRETARIA' && (
          <div className="sm:col-span-2">
            <label htmlFor="eq-secretaria" className="rotulo">
              Secretaria
            </label>
            <select
              id="eq-secretaria"
              className={clsx('campo', mostrar('secretaria') && 'campo-invalido')}
              value={secretariaId}
              onChange={(e) => setSecretariaId(e.target.value ? Number(e.target.value) : '')}
              disabled={editandoAMim}
              aria-invalid={Boolean(mostrar('secretaria'))}
            >
              <option value="">Escolha…</option>
              {secretarias.data
                ?.filter((s) => s.sigla !== 'Secom')
                .map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.nome}
                  </option>
                ))}
            </select>
            {mostrar('secretaria') && <p className="mt-1.5 text-xs font-semibold text-red-700 dark:text-red-300">{mostrar('secretaria')}</p>}
          </div>
        )}
        <div>
          <label htmlFor="eq-cargo" className="rotulo">
            Cargo <span className="font-normal text-areia-500">(opcional)</span>
          </label>
          <input
            id="eq-cargo"
            className="campo"
            value={cargo}
            onChange={(e) => setCargo(e.target.value)}
            placeholder={PAPEIS.find((p) => p.valor === papel)?.cargo}
            maxLength={80}
          />
        </div>
        <div>
          <label htmlFor="eq-telefone" className="rotulo">
            Celular <span className="font-normal text-areia-500">(opcional)</span>
          </label>
          <input
            id="eq-telefone"
            type="tel"
            inputMode="tel"
            className={clsx('campo', mostrar('telefone') && 'campo-invalido')}
            value={telefone}
            onChange={(e) => setTelefone(e.target.value)}
            onBlur={() => telefoneValido(telefone) && setTelefone(formatarTelefone(telefone))}
            placeholder="(11) 98765-4321"
            aria-invalid={Boolean(mostrar('telefone'))}
            aria-describedby="eq-telefone-ajuda"
          />
          <p id="eq-telefone-ajuda" className={clsx('ajuda', mostrar('telefone') && 'font-semibold text-red-700 dark:text-red-300')}>
            {mostrar('telefone') ?? 'Para enviar o acesso pelo WhatsApp.'}
          </p>
        </div>
      </div>

      {erro && (
        <p role="alert" className="rounded-xl bg-red-50 px-3 py-2 text-sm font-semibold text-red-800 dark:bg-red-950 dark:text-red-200">
          {erro}
        </p>
      )}

      <RodapeDialogo>
        <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
          <button type="button" className="btn-secundario" onClick={aoFechar}>
            Cancelar
          </button>
          <button type="submit" form="form-membro" className="btn-primario" disabled={enviando}>
            {enviando ? <Girando /> : membro ? <Check className="h-4 w-4" /> : <UserPlus className="h-4 w-4" />}
            {membro ? 'Salvar' : 'Cadastrar e gerar acesso'}
          </button>
        </div>
      </RodapeDialogo>
    </form>
  )
}

function Confirmar({
  confirmacao,
  aoFechar,
  aoGerarSenha,
}: {
  confirmacao: Confirmacao | null
  aoFechar: () => void
  aoGerarSenha: (c: Credenciais) => void
}) {
  const acoes = useAcoesEquipe()
  const toast = useToast()
  const [erro, setErro] = useState<string | null>(null)
  const m = confirmacao?.membro
  const enviando = acoes.desativar.isPending || acoes.novaSenha.isPending

  const fechar = () => {
    setErro(null)
    aoFechar()
  }

  const confirmar = async () => {
    if (!confirmacao || !m) return
    setErro(null)
    try {
      if (confirmacao.tipo === 'desativar') {
        await acoes.desativar.mutateAsync(m.id)
        toast.sucesso(`Acesso de ${primeiroNome(m.nome)} desativado`, 'A pessoa perdeu o acesso na hora, também no celular.')
        fechar()
      } else {
        aoGerarSenha(await acoes.novaSenha.mutateAsync(m.id))
      }
    } catch (e) {
      setErro(e instanceof ErroApi ? e.message : 'Não foi possível concluir.')
    }
  }

  const desativar = confirmacao?.tipo === 'desativar'
  return (
    <Dialogo
      aberto={confirmacao !== null}
      aoFechar={fechar}
      titulo={m ? (desativar ? `Desativar ${m.nome}?` : `Gerar nova senha para ${m.nome}?`) : ''}
    >
      {m && (
        <div className="space-y-4 text-sm text-areia-700 dark:text-areia-300">
          {desativar ? (
            <>
              <p>A pessoa perde o acesso na hora, também no celular: a senha dela deixa de valer. O histórico das pautas continua com o nome dela. Se reativar, você recebe uma senha provisória nova para repassar.</p>
              {m.pautasEmProducao > 0 && (
                <p className="rounded-xl bg-amber-50 px-3 py-2 font-semibold text-amber-900 dark:bg-amber-950 dark:text-amber-200">
                  {primeiroNome(m.nome)} tem {m.pautasEmProducao} {m.pautasEmProducao === 1 ? 'matéria' : 'matérias'} em produção. Depois, reatribua no Quadro.
                </p>
              )}
            </>
          ) : (
            <p>Use quando a pessoa esqueceu a senha. A senha atual deixa de funcionar, e ela cria uma nova no próximo acesso.</p>
          )}
          {erro && (
            <p role="alert" className="rounded-xl bg-red-50 px-3 py-2 font-semibold text-red-800 dark:bg-red-950 dark:text-red-200">
              {erro}
            </p>
          )}
          <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <button type="button" className="btn-secundario" onClick={fechar}>
              Cancelar
            </button>
            <button type="button" className={desativar ? 'btn-perigo' : 'btn-primario'} onClick={confirmar} disabled={enviando}>
              {enviando ? <Girando /> : desativar ? <UserX className="h-4 w-4" /> : <KeyRound className="h-4 w-4" />}
              {desativar ? 'Desativar' : 'Gerar nova senha'}
            </button>
          </div>
        </div>
      )}
    </Dialogo>
  )
}

type MotivoCredenciais = 'cadastro' | 'nova-senha' | 'reativacao'

const TITULO_CREDENCIAIS: Record<MotivoCredenciais, (nome: string) => string> = {
  cadastro: (n) => `Acesso de ${n} pronto`,
  'nova-senha': (n) => `Nova senha de ${n}`,
  reativacao: (n) => `${n} voltou a ter acesso`,
}

function DialogoCredenciais({
  credenciais,
  aoFechar,
}: {
  credenciais: { dados: Credenciais; motivo: MotivoCredenciais } | null
  aoFechar: () => void
}) {
  const [copiado, setCopiado] = useState<'senha' | 'mensagem' | null>(null)
  const m = credenciais?.dados.membro
  const senha = credenciais?.dados.senhaProvisoria ?? ''
  const endereco = window.location.origin
  const mensagem = m ? mensagemDeAcesso(m.nome, m.email, senha, endereco) : ''
  const whatsapp = m ? linkWhatsApp(m.telefone, mensagem) : undefined

  const copiar = async (alvo: 'senha' | 'mensagem') => {
    await navigator.clipboard.writeText(alvo === 'senha' ? senha : mensagem)
    setCopiado(alvo)
    setTimeout(() => setCopiado(null), 2000)
  }

  return (
    <Dialogo
      aberto={credenciais !== null}
      aoFechar={aoFechar}
      titulo={m && credenciais ? TITULO_CREDENCIAIS[credenciais.motivo](primeiroNome(m.nome)) : ''}
      descricao="Esta senha aparece só agora. Repasse à pessoa: no primeiro acesso, ela cria a própria."
    >
      {m && (
        <div className="space-y-4">
          <dl className="space-y-3 rounded-2xl bg-areia-50 p-4 text-sm ring-1 ring-areia-200 dark:bg-areia-950 dark:ring-areia-800">
            <div>
              <dt className="text-xs font-bold uppercase tracking-wide text-areia-500">Endereço</dt>
              <dd className="font-semibold">{endereco}</dd>
            </div>
            <div>
              <dt className="text-xs font-bold uppercase tracking-wide text-areia-500">E-mail</dt>
              <dd className="font-semibold">{m.email}</dd>
            </div>
            <div>
              <dt className="text-xs font-bold uppercase tracking-wide text-areia-500">Senha provisória</dt>
              <dd className="flex items-center justify-between gap-2">
                <span className="select-all font-mono text-xl font-bold tracking-wider">{senha}</span>
                <button type="button" className="btn-fantasma px-2.5" onClick={() => copiar('senha')} aria-label="Copiar a senha">
                  {copiado === 'senha' ? <Check className="h-4 w-4 text-emerald-600" /> : <Copy className="h-4 w-4" />}
                </button>
              </dd>
            </div>
          </dl>
          <div className="flex flex-col gap-2 sm:flex-row">
            <button type="button" className="btn-secundario flex-1" onClick={() => copiar('mensagem')}>
              {copiado === 'mensagem' ? <Check className="h-4 w-4 text-emerald-600" /> : <Copy className="h-4 w-4" />}
              <span className="whitespace-nowrap">{copiado === 'mensagem' ? 'Mensagem copiada!' : 'Copiar mensagem'}</span>
            </button>
            {whatsapp && (
              <a href={whatsapp} target="_blank" rel="noopener noreferrer" className="btn flex-1 whitespace-nowrap bg-[#1b7f45] text-white hover:bg-[#166b3a]">
                Enviar pelo WhatsApp
              </a>
            )}
          </div>
          <button type="button" className="btn-primario w-full" onClick={aoFechar}>
            Concluir
          </button>
        </div>
      )}
    </Dialogo>
  )
}
