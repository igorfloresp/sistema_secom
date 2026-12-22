// Espelho dos DTOs da API (br.gov.lagoaserena.pautas.pauta.dto.Respostas).

export type Papel = 'SECRETARIA' | 'EDITOR' | 'JORNALISTA' | 'GESTOR'
export type TipoPauta = 'EVENTO' | 'CAMPANHA' | 'SERVICO' | 'COMUNICADO' | 'OUTRO'
export type StatusPauta = 'NOVA' | 'EM_ANALISE' | 'AGUARDANDO_SECRETARIA' | 'EM_PRODUCAO' | 'PUBLICADA' | 'ARQUIVADA'
export type EstadoSla = 'NO_PRAZO' | 'ATENCAO' | 'ATRASADA' | 'PAUSADA' | 'CUMPRIDA' | 'DESCUMPRIDA' | 'NAO_SE_APLICA'
export type MotivoArquivamento =
  | 'FORA_DO_ESCOPO'
  | 'DUPLICADA'
  | 'SEM_RETORNO'
  | 'INFORMACAO_INSUFICIENTE'
  | 'CANCELADA_PELA_SECRETARIA'
  | 'OUTRO'
export type AcaoPauta =
  | 'INICIAR_ANALISE'
  | 'PERGUNTAR'
  | 'RESPONDER'
  | 'EDITAR'
  | 'APROVAR'
  | 'REATRIBUIR'
  | 'PUBLICAR'
  | 'ARQUIVAR'
  | 'CANCELAR'
  | 'ANOTAR'

export interface Secretaria {
  id: number
  nome: string
  sigla: string
  cor: string
}

export interface Pessoa {
  id: string
  nome: string
}

export interface Me {
  id: string
  nome: string
  email: string
  papel: Papel
  cargo?: string
  secretaria?: Secretaria
  /** Entrou com a senha provisória gerada pela Secom: precisa criar a própria. */
  senhaProvisoria: boolean
  /** Persona do modo demonstração (a senha dela é fixa). */
  demonstracao: boolean
}

/** Pessoa da equipe, vista na tela Equipe (br.gov.lagoaserena.pautas.equipe.EquipeDtos). */
export interface Membro {
  id: string
  nome: string
  email: string
  papel: Papel
  secretaria?: Secretaria
  cargo?: string
  telefone?: string
  ativo: boolean
  senhaProvisoria: boolean
  desativadoEm?: string
  pautasEmProducao: number
  /** É quem está logado. */
  eu: boolean
  /** Persona da demonstração: não pode ser alterada. */
  protegido: boolean
  /** O papel de quem está logado permite alterar esta pessoa. */
  gerenciavel: boolean
}

export interface DadosMembro {
  nome: string
  email?: string
  papel: Papel
  secretariaId?: number
  cargo?: string
  telefone?: string
}

export interface Credenciais {
  membro: Membro
  senhaProvisoria: string
}

export interface SituacaoSla {
  estado: EstadoSla
  prazo?: string
  restanteSeg: number
  consumidoSeg: number
}

export interface PautaResumo {
  id: string
  protocolo: string
  titulo: string
  tipo: TipoPauta
  status: StatusPauta
  secretaria: Secretaria
  dataEvento?: string
  horaEvento?: string
  local?: string
  criadaEm: string
  atualizadaEm: string
  sla: SituacaoSla
  antecedenciaDiasUteis?: number
  foraDoPrazo: boolean
  sigilosa: boolean
  embargoAte?: string
  jornalista?: Pessoa
  linkPublicacao?: string
  publicadaEm?: string
  conflitos?: number
}

export interface Mensagem {
  id: number
  autor: Pessoa
  autorPapel: Papel
  tipo: 'PERGUNTA' | 'RESPOSTA' | 'NOTA_INTERNA'
  texto: string
  criadaEm: string
}

export interface EventoPauta {
  id: number
  ator?: Pessoa
  tipo: string
  descricao: string
  interno: boolean
  criadoEm: string
}

export interface PautaDetalhe {
  resumo: PautaResumo
  descricao: string
  portaVozNome: string
  portaVozCargo: string
  contatoNome: string
  contatoTelefone: string
  publicoAlvo?: string
  materiais?: string
  autor: Pessoa
  editor?: Pessoa
  orientacaoEditorial?: string
  motivoCategoria?: MotivoArquivamento
  motivoArquivamento?: string
  respondidaEm?: string
  tempoAguardandoSecretariaSeg: number
  mensagens: Mensagem[]
  eventos: EventoPauta[]
  acoes: AcaoPauta[]
  conflitos: PautaResumo[]
  versao: number
}

export interface Pagina<T> {
  itens: T[]
  total: number
  pagina: number
  tamanho: number
}

export interface PautaForm {
  tipo: TipoPauta
  titulo: string
  descricao: string
  dataEvento: string
  horaEvento: string
  local: string
  portaVozNome: string
  portaVozCargo: string
  contatoNome: string
  contatoTelefone: string
  publicoAlvo: string
  materiais: string
  sigilosa: boolean
  embargoAte: string
}

export interface Jornalista {
  id: string
  nome: string
  cargo?: string
  emProducao: number
  publicadasUltimos30Dias: number
}

export interface Notificacao {
  id: number
  pautaId?: string
  titulo: string
  mensagem: string
  lida: boolean
  criadaEm: string
}

export interface Feriado {
  data: string
  nome: string
}

export interface Agenda {
  inicio: string
  fim: string
  eventos: PautaResumo[]
  feriados: Feriado[]
}

export interface Persona {
  chave: string
  nome: string
  titulo: string
  descricao: string
  papel: Papel
  secretaria?: string
}

export interface Indicadores {
  recebidas: number
  publicadas: number
  arquivadas: number
  canceladas: number
  respondidas: number
  respondidasNoPrazo: number
  percentualSla?: number
  horasUteisMediasResposta?: number
  eventos: number
  eventosComAntecedencia: number
  percentualAntecedencia?: number
  diasUteisMediosAtePublicacao?: number
}

export interface Relatorio {
  mes: string
  indicadores: Indicadores
  mesAnterior: Indicadores
  secretarias: {
    secretaria: Secretaria
    recebidas: number
    publicadas: number
    arquivadas: number
    eventos: number
    eventosComAntecedencia: number
    percentualAntecedencia?: number
    perguntasRecebidas: number
    horasUteisMediasParaResponder?: number
  }[]
  jornalistas: { jornalista: Pessoa; publicadas: number }[]
  motivosArquivamento: { categoria: MotivoArquivamento; total: number }[]
  dias: { data: string; recebidas: number; publicadas: number }[]
  pendenciasAgora: { aguardandoSecom: number; atrasadasAgora: number; aguardandoSecretarias: number }
  destaques: string[]
  geradoEm: string
}
