import { formatarData } from '../../../../services/atividades/datas'
import {
	ROTULOS_SITUACAO_SPRINT,
	type DestinoPendencia,
	type ItemResultadoSprint,
	type OpcaoSprint,
	type SituacaoSprint,
	type Sprint,
} from '../../../../services/atividades/tipos'

/** Ordem fixa dos grupos de Sprint na tela: andamento, planejadas, encerradas. */
export const ORDEM_GRUPOS_SPRINT: readonly SituacaoSprint[] = [
	'em-andamento',
	'planejada',
	'encerrada',
]

export function rotuloSituacaoSprint(situacao: SituacaoSprint): string {
	return ROTULOS_SITUACAO_SPRINT[situacao]
}

/** Selo da situação nas capas e no detalhe. */
export function classeSituacaoSprint(situacao: SituacaoSprint): string {
	switch (situacao) {
		case 'em-andamento':
			return 'bg-state-info-bg text-state-info'
		case 'planejada':
			return 'bg-selected text-link'
		default:
			return 'bg-secondary-bg text-body'
	}
}

/** Marcador do cabeçalho de cada grupo. */
export function marcadorSituacaoSprint(situacao: SituacaoSprint): string {
	switch (situacao) {
		case 'em-andamento':
			return 'bg-state-info'
		case 'planejada':
			return 'bg-red-light'
		default:
			return 'bg-ash'
	}
}

/**
 * Período no formato `dd/mm/aaaa – dd/mm/aaaa`. O término ausente só é
 * descrito como em andamento quando o chamador confirma esse estado.
 */
export function descreverPeriodo(
	inicio: string | null | undefined,
	fim: string | null | undefined,
	fimEmAndamento = false,
): string {
	const inicioTexto = inicio ? formatarData(inicio) : '—'
	const fimTexto = fim
		? formatarData(fim)
		: fimEmAndamento
			? 'em andamento'
			: '—'
	return `${inicioTexto} – ${fimTexto}`
}

export function periodoPlanejado(
	sprint: Pick<Sprint, 'inicioPlanejado' | 'fimPlanejado'>,
): string {
	return descreverPeriodo(sprint.inicioPlanejado, sprint.fimPlanejado)
}

/** Período efetivo somente quando a Sprint já foi iniciada. */
export function periodoEfetivo(
	sprint: Pick<Sprint, 'situacao' | 'inicioEfetivo' | 'fimEfetivo'>,
): string | null {
	if (!sprint.inicioEfetivo && !sprint.fimEfetivo) return null
	return descreverPeriodo(
		sprint.inicioEfetivo,
		sprint.fimEfetivo,
		sprint.situacao === 'em-andamento',
	)
}

export function rotuloAlocadas(total: number): string {
	return total === 1 ? '1 atividade alocada' : `${total} atividades alocadas`
}

/** Sprints que aceitam destino de pendência: planejadas e diferentes da atual. */
export function sprintsPlanejadas(
	sprints: OpcaoSprint[],
	sprintAtualId: string,
): OpcaoSprint[] {
	return sprints.filter(
		(sprint) =>
			sprint.situacao === 'planejada' && sprint.id !== sprintAtualId,
	)
}

/** Nome legível do destino de uma pendência. */
export function descreverDestino(
	destino: DestinoPendencia | null | undefined,
	sprints: Array<Pick<OpcaoSprint, 'id' | 'nome'>>,
): string {
	if (!destino) return 'Sem destino'
	if (destino.tipo === 'backlog') return 'Backlog'
	return (
		sprints.find((sprint) => sprint.id === destino.sprintId)?.nome ??
		'Sprint de destino'
	)
}

/**
 * Resultado histórico exibido no resultado da Sprint. A retirada voluntária é
 * separada da atividade que terminou a Sprint sem conclusão, mesmo que ambas
 * tenham `resultado: 'nao-concluida'`.
 */
export type ResultadoHistorico =
	'concluida' | 'nao-concluida' | 'retirada' | 'em-aberto'

export function resultadoHistorico(
	item: Pick<ItemResultadoSprint, 'resultado' | 'retirada'>,
): ResultadoHistorico {
	if (item.resultado === 'concluida') return 'concluida'
	if (item.retirada) return 'retirada'
	if (item.resultado === 'nao-concluida') return 'nao-concluida'
	return 'em-aberto'
}

export function rotuloResultadoHistorico(
	resultado: ResultadoHistorico,
): string {
	switch (resultado) {
		case 'concluida':
			return 'Concluída'
		case 'nao-concluida':
			return 'Não concluída'
		case 'retirada':
			return 'Retirada'
		default:
			return 'Em aberto'
	}
}

/** Selo do resultado histórico, distinto do selo de estado de trabalho. */
export function classeResultadoHistorico(
	resultado: ResultadoHistorico,
): string {
	switch (resultado) {
		case 'concluida':
			return 'bg-state-success-bg text-state-success'
		case 'nao-concluida':
			return 'bg-state-error-bg text-state-error'
		case 'retirada':
			return 'bg-state-warning-bg text-state-warning'
		default:
			return 'bg-secondary-bg text-body'
	}
}
