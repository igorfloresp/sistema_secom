import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, enviar } from '@/lib/api'
import { DiasUteis } from '@/lib/diasUteis'
import type {
  Credenciais,
  DadosMembro,
  Membro,
  Agenda,
  Feriado,
  Jornalista,
  MotivoArquivamento,
  Notificacao,
  Pagina,
  PautaDetalhe,
  PautaResumo,
  Persona,
  Relatorio,
  Secretaria,
  StatusPauta,
} from '@/lib/tipos'

export interface FiltroPautas {
  status?: StatusPauta[]
  secretariaId?: number
  busca?: string
  recentesDias?: number
}

function query(f: FiltroPautas): string {
  const p = new URLSearchParams()
  f.status?.forEach((s) => p.append('status', s))
  if (f.secretariaId) p.set('secretariaId', String(f.secretariaId))
  if (f.busca?.trim()) p.set('busca', f.busca.trim())
  if (f.recentesDias != null) p.set('recentesDias', String(f.recentesDias))
  p.set('tamanho', '200')
  return p.toString()
}

export function usePautas(filtro: FiltroPautas = {}) {
  return useQuery({
    queryKey: ['pautas', filtro],
    queryFn: () => api<Pagina<PautaResumo>>(`/pautas?${query(filtro)}`),
    placeholderData: keepPreviousData,
    refetchInterval: 60_000,
  })
}

export function usePauta(id: string | undefined) {
  return useQuery({
    queryKey: ['pauta', id],
    queryFn: () => api<PautaDetalhe>(`/pautas/${id}`),
    enabled: Boolean(id),
  })
}

export function useSecretarias() {
  return useQuery({ queryKey: ['secretarias'], queryFn: () => api<Secretaria[]>('/secretarias'), staleTime: Infinity })
}

export function useJornalistas(habilitado = true) {
  return useQuery({ queryKey: ['jornalistas'], queryFn: () => api<Jornalista[]>('/jornalistas'), enabled: habilitado })
}

export function useDiasUteis() {
  return useQuery({
    queryKey: ['feriados'],
    queryFn: () => api<Feriado[]>('/calendario/feriados'),
    staleTime: Infinity,
    select: (f) => new DiasUteis(f),
  })
}

export function useAgenda(inicio: string, fim: string) {
  return useQuery({
    queryKey: ['agenda', inicio, fim],
    queryFn: () => api<Agenda>(`/calendario?inicio=${inicio}&fim=${fim}`),
    placeholderData: keepPreviousData,
  })
}

export function useRelatorio(mes: string) {
  return useQuery({
    queryKey: ['relatorio', mes],
    queryFn: () => api<Relatorio>(`/relatorios/mensal?mes=${mes}`),
    placeholderData: keepPreviousData,
  })
}

export function useNotificacoes(habilitado: boolean) {
  return useQuery({
    queryKey: ['notificacoes'],
    queryFn: () => api<Notificacao[]>('/notificacoes'),
    enabled: habilitado,
    refetchInterval: 120_000,
  })
}

export function usePersonas() {
  return useQuery({
    queryKey: ['personas'],
    queryFn: () => api<{ habilitado: boolean; personas: Persona[] }>('/demo/personas'),
    staleTime: Infinity,
    retry: 4,
    retryDelay: (n) => Math.min(2000 * 2 ** n, 15_000),
  })
}

/** Ações sobre uma pauta. Cada uma devolve a pauta atualizada, que já entra no cache. */
export function useAcoesPauta(id: string) {
  const qc = useQueryClient()
  const aoConcluir = (detalhe: PautaDetalhe) => {
    qc.setQueryData(['pauta', id], detalhe)
    qc.invalidateQueries({ queryKey: ['pautas'] })
    qc.invalidateQueries({ queryKey: ['jornalistas'] })
    qc.invalidateQueries({ queryKey: ['agenda'] })
  }
  const acao = <T,>(fn: (dados: T) => Promise<PautaDetalhe>) => useMutation({ mutationFn: fn, onSuccess: aoConcluir })

  return {
    analisar: acao<void>(() => enviar(`/pautas/${id}/analise`)),
    perguntar: acao<string>((texto) => enviar(`/pautas/${id}/perguntas`, { texto })),
    responder: acao<string>((texto) => enviar(`/pautas/${id}/respostas`, { texto })),
    aprovar: acao<{ jornalistaId: string; orientacao?: string }>((d) => enviar(`/pautas/${id}/aprovacao`, d)),
    reatribuir: acao<string>((jornalistaId) => enviar(`/pautas/${id}/atribuicao`, { jornalistaId })),
    publicar: acao<string>((link) => enviar(`/pautas/${id}/publicacao`, { link })),
    arquivar: acao<{ categoria: MotivoArquivamento; motivo: string }>((d) => enviar(`/pautas/${id}/arquivamento`, d)),
    cancelar: acao<string | undefined>((motivo) => enviar(`/pautas/${id}/cancelamento`, { motivo })),
    anotar: acao<string>((texto) => enviar(`/pautas/${id}/notas`, { texto })),
  }
}

// ---- Equipe -------------------------------------------------------------------------------------

export function useEquipe() {
  return useQuery({ queryKey: ['equipe'], queryFn: () => api<Membro[]>('/equipe') })
}

export function useAcoesEquipe() {
  const qc = useQueryClient()
  const aoConcluir = () => {
    qc.invalidateQueries({ queryKey: ['equipe'] })
    qc.invalidateQueries({ queryKey: ['jornalistas'] })
  }
  return {
    cadastrar: useMutation({ mutationFn: (d: DadosMembro) => enviar<Credenciais>('/equipe', d), onSuccess: aoConcluir }),
    editar: useMutation({
      mutationFn: ({ id, dados }: { id: string; dados: DadosMembro }) => enviar<Membro>(`/equipe/${id}`, dados, 'PUT'),
      onSuccess: aoConcluir,
    }),
    novaSenha: useMutation({ mutationFn: (id: string) => enviar<Credenciais>(`/equipe/${id}/senha-provisoria`), onSuccess: aoConcluir }),
    desativar: useMutation({ mutationFn: (id: string) => enviar<Membro>(`/equipe/${id}/desativacao`), onSuccess: aoConcluir }),
    reativar: useMutation({ mutationFn: (id: string) => enviar<Credenciais>(`/equipe/${id}/reativacao`), onSuccess: aoConcluir }),
  }
}
