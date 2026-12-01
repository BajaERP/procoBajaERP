import { ordenarSprints } from '../../../../services/atividades/regras'
import type {
	Indicacao,
	OpcaoSprint,
} from '../../../../services/atividades/tipos'
import { SprintCartao } from './SprintCartao'
import {
	ORDEM_GRUPOS_SPRINT,
	marcadorSituacaoSprint,
	rotuloSituacaoSprint,
} from './utils'

export function SprintsGrupos({
	sprints,
	indicacoes = [],
	onAbrir,
}: {
	sprints: OpcaoSprint[]
	indicacoes?: readonly Indicacao[]
	onAbrir: (sprint: OpcaoSprint) => void
}) {
	const ordenadas = ordenarSprints(sprints)

	return (
		<div className="mt-4 min-w-0 space-y-6">
			{ORDEM_GRUPOS_SPRINT.map((situacao) => {
				const itens = ordenadas.filter(
					(sprint) => sprint.situacao === situacao,
				)
				if (itens.length === 0) return null
				const tituloId = `sprints-grupo-${situacao}`

				return (
					<section key={situacao} aria-labelledby={tituloId}>
						<header className="flex items-center justify-between gap-2">
							<h3
								id={tituloId}
								className="flex min-w-0 items-center gap-2 text-sm font-semibold text-ink"
							>
								<span
									aria-hidden="true"
									className={`size-2.5 shrink-0 rounded-full ${marcadorSituacaoSprint(situacao)}`}
								/>
								<span className="min-w-0 break-words">
									{rotuloSituacaoSprint(situacao)}
								</span>
							</h3>
							<span
								aria-label={
									itens.length === 1
										? '1 sprint'
										: `${itens.length} sprints`
								}
								className="inline-flex min-w-6 shrink-0 items-center justify-center rounded-full bg-surface-raised px-2 py-0.5 text-xs font-semibold text-body"
							>
								{itens.length}
							</span>
						</header>
						<ul className="mt-2 grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3">
							{itens.map((sprint) => (
								<SprintCartao
									key={sprint.id}
									sprint={sprint}
									indicacoes={indicacoes}
									onAbrir={onAbrir}
								/>
							))}
						</ul>
					</section>
				)
			})}
		</div>
	)
}
