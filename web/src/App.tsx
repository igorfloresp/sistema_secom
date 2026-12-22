import { lazy, Suspense, type ReactNode } from 'react'
import { Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { useAuth } from './auth/AuthProvider'
import { Shell } from './components/Shell'
import { AvisoNovaVersao } from './components/AvisoNovaVersao'
import { Girando } from './components/Estados'
import { Marca } from './components/Logo'
import { inicioDo } from './lib/rotas'
import type { Papel } from './lib/tipos'

const Entrar = lazy(() => import('./pages/Entrar'))
const MinhasPautas = lazy(() => import('./pages/secretaria/MinhasPautas'))
const FormularioPauta = lazy(() => import('./pages/secretaria/FormularioPauta'))
const DetalhePauta = lazy(() => import('./pages/DetalhePauta'))
const Quadro = lazy(() => import('./pages/secom/Quadro'))
const Producao = lazy(() => import('./pages/jornalista/Producao'))
const Agenda = lazy(() => import('./pages/Agenda'))
const Painel = lazy(() => import('./pages/secom/Painel'))
const RelatorioPrefeito = lazy(() => import('./pages/secom/RelatorioPrefeito'))
const Equipe = lazy(() => import('./pages/secom/Equipe'))
const TrocarSenha = lazy(() => import('./pages/TrocarSenha'))

function TelaCarregando({ texto = 'Carregando…' }: { texto?: string }) {
  return (
    <div className="flex min-h-[60vh] flex-col items-center justify-center gap-4 text-areia-500">
      <Marca />
      <p className="flex items-center gap-2 text-sm">
        <Girando /> {texto}
      </p>
    </div>
  )
}

function Protegida({ papeis, children }: { papeis?: Papel[]; children: ReactNode }) {
  const { carregando, sessao, me, erroPerfil, sair } = useAuth()
  const local = useLocation()
  if (carregando) return <TelaCarregando texto="Abrindo sua área…" />
  if (!sessao) return <Navigate to="/entrar" replace state={{ de: local.pathname }} />
  if (erroPerfil || !me) {
    return (
      <div className="mx-auto max-w-md p-8 text-center">
        <p className="text-lg font-bold">Seu acesso ainda não foi liberado</p>
        <p className="mt-2 text-sm text-areia-600">Peça à Secom para cadastrar seu perfil no sistema de pautas.</p>
        <button type="button" className="btn-secundario mt-6" onClick={sair}>
          Sair
        </button>
      </div>
    )
  }
  // Quem entrou com a senha provisória cria a própria antes de qualquer outra tela.
  if (me.senhaProvisoria && local.pathname !== '/trocar-senha') return <Navigate to="/trocar-senha" replace />
  if (papeis && !papeis.includes(me.papel)) return <Navigate to={inicioDo(me.papel)} replace />
  return <>{children}</>
}

function Inicio() {
  const { me } = useAuth()
  return me ? <Navigate to={inicioDo(me.papel)} replace /> : <TelaCarregando />
}

const SECOM: Papel[] = ['EDITOR', 'GESTOR']

export function App() {
  return (
    <>
    <AvisoNovaVersao />
    <Suspense fallback={<TelaCarregando />}>
      <Routes>
        <Route path="/entrar" element={<Entrar />} />
        <Route
          path="/trocar-senha"
          element={
            <Protegida>
              <TrocarSenha />
            </Protegida>
          }
        />
        <Route
          path="/painel/relatorio"
          element={
            <Protegida papeis={SECOM}>
              <RelatorioPrefeito />
            </Protegida>
          }
        />
        <Route
          element={
            <Protegida>
              <Shell />
            </Protegida>
          }
        >
          <Route index element={<Inicio />} />
          <Route path="/minhas" element={<Protegida papeis={['SECRETARIA']}><MinhasPautas /></Protegida>} />
          <Route path="/nova" element={<Protegida papeis={['SECRETARIA']}><FormularioPauta /></Protegida>} />
          <Route path="/pautas/:id/editar" element={<Protegida papeis={['SECRETARIA']}><FormularioPauta /></Protegida>} />
          <Route path="/pautas/:id" element={<DetalhePauta />} />
          <Route path="/quadro" element={<Protegida papeis={SECOM}><Quadro /></Protegida>} />
          <Route path="/producao" element={<Protegida papeis={['JORNALISTA']}><Producao /></Protegida>} />
          <Route path="/agenda" element={<Agenda />} />
          <Route path="/painel" element={<Protegida papeis={SECOM}><Painel /></Protegida>} />
          <Route path="/equipe" element={<Protegida papeis={SECOM}><Equipe /></Protegida>} />
          <Route path="*" element={<Inicio />} />
        </Route>
      </Routes>
    </Suspense>
    </>
  )
}
