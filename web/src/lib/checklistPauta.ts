// O que a secretaria precisa preencher antes de enviar. Espelha a validação do servidor
// (PautaService.validar): lá é a palavra final; aqui é para avisar na hora.
import { marcadoresPendentes, telefoneValido } from './validacao'
import type { PautaForm, TipoPauta } from './tipos'

/** Data e local valem para todo tipo de pauta; o que muda é como perguntamos. */
export const ROTULO_DATA: Record<TipoPauta, string> = {
  EVENTO: 'Data do evento',
  CAMPANHA: 'Início da campanha',
  SERVICO: 'A partir de quando vale',
  COMUNICADO: 'Data para divulgar',
  OUTRO: 'Data',
}

export const ROTULO_LOCAL: Record<TipoPauta, { rotulo: string; ajuda: string; exemplo: string }> = {
  EVENTO: { rotulo: 'Local', ajuda: 'Nome do lugar e endereço.', exemplo: 'Ex.: UBS Vila Esperança — Rua das Flores, 120' },
  CAMPANHA: { rotulo: 'Onde acontece', ajuda: 'Locais de atendimento ou a abrangência.', exemplo: 'Ex.: nas 18 UBSs da cidade' },
  SERVICO: { rotulo: 'Onde vale', ajuda: 'Endereço do serviço ou a região afetada.', exemplo: 'Ex.: bairros Centro e Jardim Lagoa' },
  COMUNICADO: { rotulo: 'Abrangência', ajuda: 'A quem ou a que região o comunicado se refere.', exemplo: 'Ex.: toda a cidade' },
  OUTRO: { rotulo: 'Local ou abrangência', ajuda: 'Onde acontece ou a quem se refere.', exemplo: 'Ex.: Paço Municipal' },
}

/** Campos de texto em que procuramos sobras do modelo, como "[telefone]". */
export const ROTULO_CAMPO: Record<string, string> = {
  titulo: 'Título',
  descricao: 'Descrição',
  local: 'Local',
  portaVozNome: 'Porta-voz',
  portaVozCargo: 'Cargo do porta-voz',
  contatoNome: 'Contato',
  contatoTelefone: 'Telefone',
  publicoAlvo: 'Público',
  materiais: 'Materiais',
}

export interface ItemChecklist {
  id: string
  rotulo: string
  ok: boolean
  obrigatorio: boolean
}

/** {@code hoje} (AAAA-MM-DD) só na criação: uma pauta nova não pode ter data no passado. */
export function checklist(f: PautaForm, hoje?: string): ItemChecklist[] {
  const evento = f.tipo === 'EVENTO'
  const pendentes = Object.keys(ROTULO_CAMPO).flatMap((k) => marcadoresPendentes(String(f[k as keyof PautaForm] ?? '')))
  const dataOk = Boolean(f.dataEvento) && (!hoje || f.dataEvento >= hoje)
  return [
    { id: 'titulo', rotulo: 'Título claro', ok: f.titulo.trim().length >= 5, obrigatorio: true },
    { id: 'descricao', rotulo: 'Descrição com o essencial', ok: f.descricao.trim().length >= 20, obrigatorio: true },
    { id: 'dataEvento', rotulo: ROTULO_DATA[f.tipo], ok: dataOk, obrigatorio: true },
    ...(evento ? [{ id: 'horaEvento', rotulo: 'Horário', ok: Boolean(f.horaEvento), obrigatorio: true }] : []),
    { id: 'local', rotulo: ROTULO_LOCAL[f.tipo].rotulo, ok: f.local.trim().length > 2, obrigatorio: true },
    { id: 'portaVozNome', rotulo: 'Quem fala pela secretaria', ok: Boolean(f.portaVozNome.trim() && f.portaVozCargo.trim()), obrigatorio: true },
    { id: 'contatoTelefone', rotulo: 'Contato com telefone válido', ok: Boolean(f.contatoNome.trim()) && telefoneValido(f.contatoTelefone), obrigatorio: true },
    { id: 'marcadores', rotulo: 'Sem campos do modelo em branco', ok: pendentes.length === 0, obrigatorio: true },
    ...(f.sigilosa ? [{ id: 'embargoAte', rotulo: 'Data de fim do sigilo', ok: Boolean(f.embargoAte), obrigatorio: true }] : []),
  ]
}

export const podeEnviar = (f: PautaForm, hoje?: string) => checklist(f, hoje).every((i) => !i.obrigatorio || i.ok)
