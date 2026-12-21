import { isoData } from './formato'
import { formatarTelefone, telefoneValido } from './validacao'
import type { PautaForm, TipoPauta } from './tipos'

/**
 * "Cole a mensagem do WhatsApp": transforma o texto solto que chega pelo celular
 * nos campos da pauta. Regras simples e previsíveis (sem IA, sem custo, sem enviar
 * o texto para fora): cada campo encontrado é destacado para a pessoa conferir.
 */
export type CampoExtraido = keyof Pick<
  PautaForm,
  'tipo' | 'titulo' | 'descricao' | 'dataEvento' | 'horaEvento' | 'local' | 'portaVozNome' | 'portaVozCargo' | 'contatoNome' | 'contatoTelefone'
>

export type Extracao = Partial<Pick<PautaForm, CampoExtraido>>

const MESES: Record<string, number> = {
  jan: 1, fev: 2, mar: 3, abr: 4, mai: 5, jun: 6, jul: 7, ago: 8, set: 9, out: 10, nov: 11, dez: 12,
}

const DIAS_SEMANA: Record<string, number> = {
  domingo: 0, segunda: 1, terca: 2, quarta: 3, quinta: 4, sexta: 5, sabado: 6,
}

const LUGARES =
  '(?:UBS|USF|UPA|EMEF|EMEI|CEI|Escola|Creche|CRAS|CREAS|Parque|Praça|Praca|Rua|Avenida|Av\\.|Ginásio|Ginasio|Teatro|Museu|Centro de Convenções|Paço|Paco|Campo|Estádio|Estadio|Biblioteca|Hospital|Ecoponto|Terminal|Orla|Câmara|Camara|Secretaria)'

function semAcento(s: string): string {
  return s.normalize('NFD').replace(/\p{M}/gu, '')
}

/** Remove cabeçalhos de exportação do WhatsApp ("[21/12/2026 14:03] Marina: ...") e a formatação *negrito*. */
export function limparMensagem(texto: string): string {
  return texto
    .split(/\r?\n/)
    .map((l) =>
      l
        .replace(/^\[?\d{1,2}\/\d{1,2}\/\d{2,4},?\s+\d{1,2}:\d{2}(?::\d{2})?\]?\s*(?:-\s*)?[^:]{1,40}:\s*/, '')
        .replace(/[*_~]{1,2}([^*_~]+)[*_~]{1,2}/g, '$1')
        .replace(/[\u{1F300}-\u{1FAFF}\u{2600}-\u{27BF}]\uFE0F?/gu, '')
        .trim(),
    )
    .join('\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
}

function proximaData(dia: number, mes: number, hoje: Date): Date {
  let d = new Date(hoje.getFullYear(), mes - 1, dia)
  if (d < new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate())) d = new Date(hoje.getFullYear() + 1, mes - 1, dia)
  return d
}

function valida(d: Date, dia: number, mes: number): boolean {
  return d.getDate() === dia && d.getMonth() === mes - 1
}

export function extrairData(texto: string, hoje = new Date()): string | undefined {
  const t = semAcento(texto.toLowerCase())

  // 15/01, 15/01/2027, 15-01-27
  const num = t.match(/\b(\d{1,2})[/.-](\d{1,2})(?:[/.-](\d{2,4}))?\b/)
  if (num) {
    const dia = Number(num[1])
    const mes = Number(num[2])
    if (mes >= 1 && mes <= 12 && dia >= 1 && dia <= 31) {
      let d: Date
      if (num[3]) {
        const ano = num[3].length === 2 ? 2000 + Number(num[3]) : Number(num[3])
        d = new Date(ano, mes - 1, dia)
      } else {
        d = proximaData(dia, mes, hoje)
      }
      if (valida(d, dia, mes)) return isoData(d)
    }
  }

  // 15 de janeiro (de 2027)
  const extenso = t.match(/\b(\d{1,2})\s+de\s+(jan|fev|mar|abr|mai|jun|jul|ago|set|out|nov|dez)[a-z]*(?:\s+de\s+(\d{4}))?/)
  if (extenso) {
    const dia = Number(extenso[1])
    const mes = MESES[extenso[2]]
    const d = extenso[3] ? new Date(Number(extenso[3]), mes - 1, dia) : proximaData(dia, mes, hoje)
    if (valida(d, dia, mes)) return isoData(d)
  }

  const base = new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate())
  if (/\bdepois de amanha\b/.test(t)) return isoData(new Date(base.getTime() + 2 * 86400000))
  if (/\bamanha\b/.test(t)) return isoData(new Date(base.getTime() + 86400000))

  // "próxima sexta", "nesta quinta-feira", "na segunda"
  // Exige um prefixo ou o sufixo "-feira", para não confundir com "segunda via".
  const semana =
    t.match(/\b(proxim[ao]|nest[ae]|ness[ae]|na|no)\s+(domingo|segunda|terca|quarta|quinta|sexta|sabado)(?:-feira)?\b/) ??
    t.match(/\b()(segunda|terca|quarta|quinta|sexta)-feira\b/)
  if (semana) {
    const alvo = DIAS_SEMANA[semana[2]]
    let delta = (alvo - base.getDay() + 7) % 7
    if (delta === 0) delta = 7
    return isoData(new Date(base.getTime() + delta * 86400000))
  }

  // "dia 15"
  const soDia = t.match(/\bdia\s+(\d{1,2})\b/)
  if (soDia) {
    const dia = Number(soDia[1])
    let d = new Date(base.getFullYear(), base.getMonth(), dia)
    if (d < base) d = new Date(base.getFullYear(), base.getMonth() + 1, dia)
    if (d.getDate() === dia) return isoData(d)
  }
  return undefined
}

export function extrairHora(texto: string): string | undefined {
  const t = semAcento(texto.toLowerCase())
  const m =
    t.match(/\b(?:as|a partir das|das|horario:?|hora:?)\s*(\d{1,2})\s*(?:h|:|horas?)\s*(\d{2})?/) ??
    t.match(/\b(\d{1,2})\s*h\s*(\d{2})?\b/) ??
    t.match(/\b(\d{1,2}):(\d{2})\b/)
  if (!m) return undefined
  const h = Number(m[1])
  const min = m[2] ? Number(m[2]) : 0
  if (h > 23 || min > 59) return undefined
  return `${String(h).padStart(2, '0')}:${String(min).padStart(2, '0')}`
}

export function extrairTelefone(texto: string): string | undefined {
  const candidatos = texto.match(/(?:\+?55\s?)?\(?\d{2}\)?[\s.-]?9?\d{4}[\s.-]?\d{4}/g) ?? []
  const valido = candidatos.find((c) => telefoneValido(c))
  return valido ? formatarTelefone(valido) : undefined
}

function rotulado(texto: string, rotulos: string[]): string | undefined {
  const re = new RegExp(`^\\s*(?:${rotulos.join('|')})\\s*[:\\-–]\\s*(.+)$`, 'im')
  return texto.match(re)?.[1]?.trim()
}

export function extrairLocal(texto: string): string | undefined {
  const r = rotulado(texto, ['local', 'onde', 'endere[çc]o', 'lugar'])
  if (r) return r.replace(/[.;]$/, '')
  const m = texto.match(new RegExp(`\\b(?:n[oa]s?|em)\\s+(${LUGARES}[^,.;\\n]{0,80}(?:,\\s*\\d+[^,.;\\n]{0,40})?)`, 'i'))
  return m?.[1]?.trim()
}

/** "Fulana, secretária de X" / "Fulana (cargo)" / "Fulana - cargo". */
function separarNomeCargo(s: string): { nome: string; cargo?: string } {
  const limpo = s.replace(/[.;]$/, '').trim()
  const parenteses = limpo.match(/^(.+?)\s*\((.+)\)$/)
  if (parenteses) return { nome: parenteses[1].trim(), cargo: parenteses[2].trim() }
  const partes = limpo.split(/\s*[,–-]\s+/)
  if (partes.length >= 2) return { nome: partes[0], cargo: partes.slice(1).join(', ') }
  return { nome: limpo }
}

export function extrairPortaVoz(texto: string): { nome: string; cargo?: string } | undefined {
  const r = rotulado(texto, ['porta[- ]voz', 'quem fala', 'fala', 'entrevista(?:do|da)?', 'fonte', 'entrevista com'])
  if (r) return separarNomeCargo(r)
  const cargoPrimeiro = texto.match(
    /\b(?:o|a)\s+((?:secret[áa]ri[oa]|diretor[a]?|coordenador[a]?|prefeit[oa])\s+(?:municipal\s+)?(?:de|da|do)\s+[A-ZÁÉÍÓÚÂÊÔÃÕÇ][\wÀ-ú ]{2,40}?),\s*((?:Dr\.?|Dra\.?|Prof\.?|Eng\.?)?\s*[A-ZÁÉÍÓÚÂÊÔÃÕÇ][\wÀ-ú.]+(?:\s+[A-ZÁÉÍÓÚÂÊÔÃÕÇ][\wÀ-ú.]+){0,3})/,
  )
  if (cargoPrimeiro) {
    const cargo = cargoPrimeiro[1].trim()
    return { nome: cargoPrimeiro[2].trim(), cargo: cargo.charAt(0).toUpperCase() + cargo.slice(1) }
  }
  return undefined
}

export function extrairContato(texto: string): string | undefined {
  const r = rotulado(texto, ['contato', 'falar com', 'respons[áa]vel', 'assessoria'])
  if (!r) return undefined
  const nome = r.replace(/(?:\+?55\s?)?\(?\d{2}\)?[\s.-]?9?\d{4}[\s.-]?\d{4}/g, '').replace(/[,:\-–/|]+\s*$/, '').trim()
  return nome.length >= 2 ? nome : undefined
}

export function extrairTitulo(texto: string): string | undefined {
  const r = rotulado(texto, ['pauta', 'assunto', 't[íi]tulo', 'evento'])
  if (r && r.length >= 5) return r.slice(0, 140)
  const primeira = texto.split('\n').map((l) => l.trim()).find((l) => l.length >= 5 && !/^(ol[áa]|oi|bom dia|boa tarde|boa noite)\b/i.test(l))
  if (!primeira) return undefined
  const frase = primeira.split(/(?<=[.!?])\s/)[0].replace(/[:.!]$/, '')
  return frase.length <= 140 ? frase : `${frase.slice(0, 137)}...`
}

export function adivinharTipo(texto: string, temEvento: boolean): TipoPauta {
  const t = semAcento(texto.toLowerCase())
  if (/\b(inaugura|festival|feira|mutirao|cerimonia|entrega d|abertura d|corrida|show|formatura|palestra|evento|reinaugura|plantio)/.test(t)) return 'EVENTO'
  if (/\b(campanha|vacinac|inscric|edital)/.test(t)) return 'CAMPANHA'
  if (/\b(horario|muda|interdi|coleta|atendimento|passa a|nova linha|agendamento)/.test(t)) return 'SERVICO'
  if (temEvento) return 'EVENTO'
  return 'COMUNICADO'
}

export function extrair(textoBruto: string, hoje = new Date()): Extracao {
  const texto = limparMensagem(textoBruto)
  if (!texto) return {}
  const r: Extracao = {}

  const titulo = extrairTitulo(texto)
  if (titulo) r.titulo = titulo
  r.descricao = texto

  const data = extrairData(texto, hoje)
  if (data) r.dataEvento = data
  const hora = extrairHora(texto)
  if (hora) r.horaEvento = hora
  const local = extrairLocal(texto)
  if (local) r.local = local

  const pv = extrairPortaVoz(texto)
  if (pv?.nome) r.portaVozNome = pv.nome
  if (pv?.cargo) r.portaVozCargo = pv.cargo

  const tel = extrairTelefone(texto)
  if (tel) r.contatoTelefone = tel
  const contato = extrairContato(texto)
  if (contato) r.contatoNome = contato

  r.tipo = adivinharTipo(texto, Boolean(data && hora && local))
  return r
}
