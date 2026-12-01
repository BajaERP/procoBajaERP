import type {
	Atividade,
	EstadoAtividade,
	OpcaoResumo,
} from '../../../../services/atividades/tipos'

export function nomesSubsistemas(
	atividade: Pick<Atividade, 'subsistemaIds'>,
	subsistemas: OpcaoResumo[],
): string {
	const nomes = atividade.subsistemaIds.map(
		(id) => subsistemas.find((item) => item.id === id)?.nome ?? id,
	)
	return nomes.length ? nomes.join(', ') : '—'
}

export function nomesResponsaveis(
	atividade: Pick<Atividade, 'responsaveis'>,
): string {
	if (atividade.responsaveis.length === 0) return 'Sem responsável'
	return atividade.responsaveis.map((item) => item.nome).join(', ')
}

/** Cores de estado usadas nos selos e nos textos. */
export function classeEstado(estado: EstadoAtividade): string {
	switch (estado) {
		case 'em-andamento':
			return 'bg-state-info-bg text-state-info'
		case 'pausada':
			return 'bg-state-warning-bg text-state-warning'
		case 'concluida':
			return 'bg-state-success-bg text-state-success'
		default:
			return 'bg-secondary-bg text-body'
	}
}

/** Faixa superior das colunas do quadro. */
export function faixaEstado(estado: EstadoAtividade): string {
	switch (estado) {
		case 'em-andamento':
			return 'bg-state-info'
		case 'pausada':
			return 'bg-state-warning'
		case 'concluida':
			return 'bg-state-success'
		default:
			return 'bg-ash'
	}
}
