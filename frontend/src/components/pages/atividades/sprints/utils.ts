import { formatarData } from '../../../../services/atividades/datas'
import {
	ROTULOS_SITUACAO_SPRINT,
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
