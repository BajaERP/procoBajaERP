import type { Indicacao } from '../../../../services/atividades/tipos'

/**
 * Quantos selos cabem em um cartão antes de resumir o resto em "+N". O limite
 * mantém o cartão legível em 320 px; a lista completa vive no painel e no
 * detalhe do assunto.
 */
export const SELOS_POR_CARTAO = 2

/** Indicações de uma Atividade, na ordem entregue pelo serviço. */
export function indicacoesDaAtividade(
	indicacoes: readonly Indicacao[],
	atividadeId: string,
): Indicacao[] {
	return indicacoes.filter(
		(indicacao) => indicacao.atividadeId === atividadeId,
	)
}

/**
 * Indicações da própria Sprint. Os sinais das Atividades aparecem nos cartões
 * delas; repetir tudo na Sprint só polui a lista.
 */
export function indicacoesDaSprint(
	indicacoes: readonly Indicacao[],
	sprintId: string,
): Indicacao[] {
	return indicacoes.filter(
		(indicacao) =>
			indicacao.sprintId === sprintId && indicacao.contexto === 'sprint',
	)
}

/**
 * A indicação é resolvida no contexto em que o assunto aparece: a Sprint em
 * Sprints, a Atividade no Quadro quando está alocada ou no Backlog quando não
 * tem alocação vigente.
 */
export function destinoDaIndicacao(
	indicacao: Indicacao,
): { to: string; rotulo: string } | null {
	if (indicacao.contexto === 'sprint' || indicacao.tipo === 'data-final')
		return { to: '/app/atividades/sprints', rotulo: 'Ver sprint' }
	if (indicacao.atividadeId)
		return {
			to: indicacao.sprintId
				? '/app/atividades/quadro'
				: '/app/atividades/backlog',
			rotulo: 'Ver atividade',
		}
	return null
}
