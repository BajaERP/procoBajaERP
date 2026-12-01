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
