import type { EstadoSla, MotivoArquivamento, Papel, StatusPauta, TipoPauta } from './tipos'

export const ROTULO_STATUS: Record<StatusPauta, string> = {
  NOVA: 'Nova',
  EM_ANALISE: 'Em análise',
  AGUARDANDO_SECRETARIA: 'Com a secretaria',
  EM_PRODUCAO: 'Em produção',
  PUBLICADA: 'Publicada',
  ARQUIVADA: 'Arquivada',
}

/** Como a secretaria lê cada status: linguagem simples, do ponto de vista dela. */
export const STATUS_PARA_SECRETARIA: Record<StatusPauta, string> = {
  NOVA: 'Enviada — aguardando a Secom',
  EM_ANALISE: 'A Secom está analisando',
  AGUARDANDO_SECRETARIA: 'A Secom precisa de uma resposta sua',
  EM_PRODUCAO: 'Aprovada — matéria em produção',
  PUBLICADA: 'Matéria publicada',
  ARQUIVADA: 'Não seguiu adiante',
}

export const COR_STATUS: Record<StatusPauta, string> = {
  NOVA: 'bg-sky-100 text-sky-800 ring-sky-200 dark:bg-sky-950 dark:text-sky-200 dark:ring-sky-800',
  EM_ANALISE: 'bg-violet-100 text-violet-800 ring-violet-200 dark:bg-violet-950 dark:text-violet-200 dark:ring-violet-800',
  AGUARDANDO_SECRETARIA: 'bg-amber-100 text-amber-900 ring-amber-200 dark:bg-amber-950 dark:text-amber-200 dark:ring-amber-800',
  EM_PRODUCAO: 'bg-lagoa-100 text-lagoa-800 ring-lagoa-200 dark:bg-lagoa-950 dark:text-lagoa-200 dark:ring-lagoa-800',
  PUBLICADA: 'bg-emerald-100 text-emerald-800 ring-emerald-200 dark:bg-emerald-950 dark:text-emerald-200 dark:ring-emerald-800',
  ARQUIVADA: 'bg-areia-100 text-areia-700 ring-areia-200 dark:bg-areia-800 dark:text-areia-200 dark:ring-areia-700',
}

export const ROTULO_TIPO: Record<TipoPauta, string> = {
  EVENTO: 'Evento',
  CAMPANHA: 'Campanha',
  SERVICO: 'Serviço',
  COMUNICADO: 'Comunicado',
  OUTRO: 'Outro',
}

export const ROTULO_PAPEL: Record<Papel, string> = {
  SECRETARIA: 'Secretaria',
  EDITOR: 'Editor(a) da Secom',
  JORNALISTA: 'Jornalista da Secom',
  GESTOR: 'Secretário de Comunicação',
}

export const ROTULO_MOTIVO: Record<MotivoArquivamento, string> = {
  FORA_DO_ESCOPO: 'Fora do escopo da Secom',
  DUPLICADA: 'Pauta duplicada',
  SEM_RETORNO: 'Sem retorno da secretaria',
  INFORMACAO_INSUFICIENTE: 'Informação insuficiente',
  CANCELADA_PELA_SECRETARIA: 'Cancelada pela secretaria',
  OUTRO: 'Outro motivo',
}

export const ROTULO_SLA: Record<EstadoSla, string> = {
  NO_PRAZO: 'No prazo',
  ATENCAO: 'Vence em breve',
  ATRASADA: 'Prazo vencido',
  PAUSADA: 'Prazo pausado',
  CUMPRIDA: 'Respondida no prazo',
  DESCUMPRIDA: 'Respondida fora do prazo',
  NAO_SE_APLICA: 'Sem prazo',
}

export const ANTECEDENCIA_MINIMA = 5
