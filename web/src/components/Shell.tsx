import { useState, type ReactNode } from 'react'
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { BarChart3, CalendarDays, FilePlus2, Inbox, KanbanSquare, KeyRound, LogOut, Moon, Newspaper, Sun, Users } from 'lucide-react'
import clsx from 'clsx'
import { useAuth, useMe } from '@/auth/AuthProvider'
import { useNotificacoesAoVivo } from '@/hooks/useRealtime'
import { ROTULO_PAPEL } from '@/lib/rotulos'
import { aplicarTema, temaAtual } from '@/lib/tema'
import type { Papel } from '@/lib/tipos'
import { Marca } from './Logo'
import { SinoNotificacoes } from './Notificacoes'

interface ItemMenu {
  para: string
  rotulo: string
  icone: ReactNode
}

function menuDo(papel: Papel): ItemMenu[] {
  const agenda = { para: '/agenda', rotulo: 'Agenda', icone: <CalendarDays className="h-5 w-5" /> }
  switch (papel) {
    case 'SECRETARIA':
      return [
        { para: '/minhas', rotulo: 'Minhas pautas', icone: <Inbox className="h-5 w-5" /> },
        { para: '/nova', rotulo: 'Nova pauta', icone: <FilePlus2 className="h-5 w-5" /> },
        agenda,
      ]
    case 'JORNALISTA':
      return [{ para: '/producao', rotulo: 'Minhas matérias', icone: <Newspaper className="h-5 w-5" /> }, agenda]
    default:
      return [
        { para: '/quadro', rotulo: 'Quadro', icone: <KanbanSquare className="h-5 w-5" /> },
        agenda,
        { para: '/painel', rotulo: 'Painel', icone: <BarChart3 className="h-5 w-5" /> },
        { para: '/equipe', rotulo: 'Equipe', icone: <Users className="h-5 w-5" /> },
      ]
  }
}

function iniciais(nome: string) {
  return nome
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0])
    .join('')
    .toUpperCase()
}

export function Shell() {
  const me = useMe()
  const { sair } = useAuth()
  const navigate = useNavigate()
  const [tema, setTema] = useState(temaAtual())
  useNotificacoesAoVivo(me.id)
  const menu = menuDo(me.papel)

  const alternarTema = () => {
    const novo = tema === 'escuro' ? 'claro' : 'escuro'
    aplicarTema(novo)
    setTema(novo)
  }

  return (
    <div className="min-h-screen lg:pl-64">
      <a href="#conteudo" className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-50 btn-primario">
        Pular para o conteúdo
      </a>

      {/* Barra lateral (desktop) */}
      <aside className="nao-imprimir fixed inset-y-0 left-0 z-30 hidden w-64 flex-col border-r border-areia-200 bg-white/80 px-4 py-5 backdrop-blur lg:flex dark:border-areia-800 dark:bg-areia-900/80">
        <Marca />
        <nav className="mt-8 space-y-1" aria-label="Principal">
          {menu.map((m) => (
            <NavLink
              key={m.para}
              to={m.para}
              className={({ isActive }) =>
                clsx(
                  'flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-semibold transition',
                  isActive
                    ? 'bg-lagoa-700 text-white shadow-sm dark:bg-lagoa-500 dark:text-lagoa-950'
                    : 'text-areia-700 hover:bg-areia-100 dark:text-areia-300 dark:hover:bg-areia-800',
                )
              }
            >
              {m.icone}
              {m.rotulo}
            </NavLink>
          ))}
        </nav>
        <div className="mt-auto rounded-2xl bg-areia-100 p-3 dark:bg-areia-800">
          <div className="flex items-center gap-3">
            <span className="flex h-10 w-10 items-center justify-center rounded-full bg-lagoa-600 text-sm font-extrabold text-white">{iniciais(me.nome)}</span>
            <div className="min-w-0">
              <p className="truncate text-sm font-bold">{me.nome}</p>
              <p className="line-clamp-2 text-xs leading-snug text-areia-500 dark:text-areia-400">{me.secretaria?.nome ?? ROTULO_PAPEL[me.papel]}</p>
            </div>
          </div>
          <div className="mt-3 flex gap-2">
            {!me.demonstracao && (
              <Link to="/trocar-senha" className="btn-secundario flex-1 px-2" aria-label="Trocar senha" title="Trocar senha">
                <KeyRound className="h-4 w-4" />
              </Link>
            )}
            <button type="button" onClick={alternarTema} className="btn-secundario flex-1 px-2" aria-label="Alternar tema claro/escuro">
              {tema === 'escuro' ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
            </button>
            <button
              type="button"
              onClick={async () => {
                await sair()
                navigate('/entrar')
              }}
              className="btn-secundario flex-1 px-2"
            >
              <LogOut className="h-4 w-4" /> Sair
            </button>
          </div>
        </div>
      </aside>

      {/* Topo */}
      <header className="nao-imprimir sticky top-0 z-20 border-b border-areia-200/80 bg-areia-50/85 backdrop-blur dark:border-areia-800 dark:bg-areia-950/85">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-6">
          <div className="lg:hidden">
            <Marca />
          </div>
          <p className="hidden text-sm font-semibold text-areia-500 lg:block">
            {ROTULO_PAPEL[me.papel]}
            {me.secretaria && ` · ${me.secretaria.nome}`}
          </p>
          <div className="flex items-center gap-1">
            <SinoNotificacoes />
            {!me.demonstracao && (
              <Link to="/trocar-senha" className="btn-fantasma px-2.5 lg:hidden" aria-label="Trocar senha">
                <KeyRound className="h-5 w-5" />
              </Link>
            )}
            <button type="button" onClick={alternarTema} className="btn-fantasma px-2.5 lg:hidden" aria-label="Alternar tema claro/escuro">
              {tema === 'escuro' ? <Sun className="h-5 w-5" /> : <Moon className="h-5 w-5" />}
            </button>
            <button
              type="button"
              onClick={async () => {
                await sair()
                navigate('/entrar')
              }}
              className="btn-fantasma px-2.5 lg:hidden"
              aria-label="Sair"
            >
              <LogOut className="h-5 w-5" />
            </button>
          </div>
        </div>
      </header>

      <main id="conteudo" className="mx-auto max-w-7xl px-4 pb-28 pt-6 sm:px-6 lg:pb-12">
        <Outlet />
      </main>

      {/* Navegação inferior (celular) */}
      <nav
        aria-label="Principal"
        className="nao-imprimir fixed inset-x-0 bottom-0 z-30 border-t border-areia-200 bg-white/95 pb-seguro backdrop-blur lg:hidden dark:border-areia-800 dark:bg-areia-900/95"
      >
        <div className="mx-auto flex max-w-md justify-around px-2 pt-1.5">
          {menu.map((m) => (
            <NavLink
              key={m.para}
              to={m.para}
              className={({ isActive }) =>
                clsx(
                  'flex min-w-16 flex-col items-center gap-0.5 rounded-xl px-3 py-1.5 text-[11px] font-bold',
                  isActive ? 'text-lagoa-700 dark:text-lagoa-300' : 'text-areia-500',
                )
              }
            >
              {m.icone}
              {m.rotulo}
            </NavLink>
          ))}
        </div>
      </nav>
    </div>
  )
}
