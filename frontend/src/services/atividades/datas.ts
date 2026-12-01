export const FUSO_ATIVIDADES = 'America/Sao_Paulo'

const DATA_ISO = /^\d{4}-\d{2}-\d{2}$/

export function dataIsoValida(valor: string): boolean {
	if (!DATA_ISO.test(valor)) return false
	const [ano, mes, dia] = valor.split('-').map(Number)
	const data = new Date(Date.UTC(ano, mes - 1, dia))
	return (
		data.getUTCFullYear() === ano &&
		data.getUTCMonth() === mes - 1 &&
		data.getUTCDate() === dia
	)
}

export function formatarData(valor: string | null | undefined): string {
	if (!valor) return 'Sem prazo'
	if (DATA_ISO.test(valor)) {
		const [ano, mes, dia] = valor.split('-')
		return `${dia}/${mes}/${ano}`
	}
	const data = new Date(valor)
	if (Number.isNaN(data.getTime())) return 'Data inválida'
	return new Intl.DateTimeFormat('pt-BR', {
		dateStyle: 'short',
		timeZone: FUSO_ATIVIDADES,
	}).format(data)
}

export function formatarDataHora(valor: string | null | undefined): string {
	if (!valor) return '—'
	const data = new Date(valor)
	if (Number.isNaN(data.getTime())) return '—'
	return new Intl.DateTimeFormat('pt-BR', {
		dateStyle: 'short',
		timeStyle: 'short',
		timeZone: FUSO_ATIVIDADES,
	}).format(data)
}

export function hojeEmSaoPaulo(agora: Date = new Date()): string {
	const partes = new Intl.DateTimeFormat('en-CA', {
		year: 'numeric',
		month: '2-digit',
		day: '2-digit',
		timeZone: FUSO_ATIVIDADES,
	}).format(agora)
	return partes
}

/** Duração sugerida de uma Sprint em dias inclusivos: fim = início + 14. */
export const DURACAO_SUGERIDA_DIAS = 15

/**
 * Soma dias a uma data ISO `aaaa-mm-dd` em UTC, sem depender do fuso local.
 * Datas inválidas devolvem string vazia para o chamador tratar como ausente.
 */
export function somarDiasIso(valor: string, dias: number): string {
	if (!dataIsoValida(valor)) return ''
	const [ano, mes, dia] = valor.split('-').map(Number)
	const data = new Date(Date.UTC(ano, mes - 1, dia + dias))
	return data.toISOString().slice(0, 10)
}

/** Fim sugerido para o início informado, com a duração de 15 dias inclusivos. */
export function fimSugerido(inicio: string): string {
	return somarDiasIso(inicio, DURACAO_SUGERIDA_DIAS - 1)
}

/**
 * Dias corridos inclusivos entre duas datas ISO. Devolve `0` quando alguma
 * data é inválida ou quando o fim antecede o início.
 */
export function diasInclusivos(inicio: string, fim: string): number {
	if (!dataIsoValida(inicio) || !dataIsoValida(fim)) return 0
	const inicioMs = Date.parse(`${inicio}T00:00:00.000Z`)
	const fimMs = Date.parse(`${fim}T00:00:00.000Z`)
	if (Number.isNaN(inicioMs) || Number.isNaN(fimMs) || fimMs < inicioMs)
		return 0
	return Math.round((fimMs - inicioMs) / 86_400_000) + 1
}

/**
 * Primeiro dia da segunda metade da Sprint. O dia central conta na segunda
 * metade quando a duração é ímpar: numa Sprint de 15 dias, o dia 8.
 * Devolve string vazia para um período inválido.
 */
export function meioDaSprint(inicio: string, fim: string): string {
	const dias = diasInclusivos(inicio, fim)
	if (dias === 0) return ''
	return somarDiasIso(inicio, Math.floor(dias / 2))
}
