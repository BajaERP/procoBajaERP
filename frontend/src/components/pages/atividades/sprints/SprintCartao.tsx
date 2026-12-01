import { CalendarClock, CalendarDays, Users } from 'lucide-react'
import type {
	Indicacao,
	OpcaoSprint,
} from '../../../../services/atividades/tipos'
import { IndicacaoBadge } from '../indicacoes/IndicacaoBadge'
import {
	classeSituacaoSprint,
	periodoEfetivo,
	periodoPlanejado,
	rotuloAlocadas,
	rotuloSituacaoSprint,
} from './utils'

export function SprintCartao({
	sprint,
	indicacoes = [],
	onAbrir,
}: {
	sprint: OpcaoSprint
	indicacoes?: Indicacao[]
	onAbrir: (sprint: OpcaoSprint) => void
}) {
	const efetivo = periodoEfetivo(sprint)
	const daSprint = indicacoes.filter(
		(indicacao) => indicacao.sprintId === sprint.id,
	)

	return (
		<li>
			<button
				type="button"
				onClick={() => onAbrir(sprint)}
				className="group flex min-h-11 w-full flex-col gap-2 rounded-md border border-hairline bg-canvas p-3 text-left hover:border-red-light hover:bg-surface-raised focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
			>
				<span className="flex min-w-0 flex-wrap items-start justify-between gap-2">
					<span className="min-w-0 break-words text-sm font-semibold text-ink">
						{sprint.nome}
					</span>
					<span
						className={`inline-flex shrink-0 rounded-full px-2 py-0.5 text-[11px] font-semibold ${classeSituacaoSprint(sprint.situacao)}`}
					>
						{rotuloSituacaoSprint(sprint.situacao)}
					</span>
				</span>
				{daSprint.length > 0 && (
					<span className="flex flex-wrap items-center gap-1">
						{daSprint.map((indicacao) => (
							<IndicacaoBadge
								key={indicacao.id}
								indicacao={indicacao}
							/>
						))}
					</span>
				)}
				<span className="flex flex-col gap-1 text-xs">
					<span className="flex min-w-0 items-start gap-1.5 text-mute">
						<CalendarDays
							size={13}
							className="mt-0.5 shrink-0"
							aria-hidden="true"
						/>
						<span className="min-w-0 break-words">
							<span className="font-medium text-body">
								Planejado:
							</span>{' '}
							{periodoPlanejado(sprint)}
						</span>
					</span>
					{efetivo && (
						<span className="flex min-w-0 items-start gap-1.5 text-body">
							<CalendarClock
								size={13}
								className="mt-0.5 shrink-0 text-ink"
								aria-hidden="true"
							/>
							<span className="min-w-0 break-words">
								<span className="font-medium text-ink">
									Efetivo:
								</span>{' '}
								{efetivo}
							</span>
						</span>
					)}
					<span className="flex min-w-0 items-center gap-1.5 text-mute">
						<Users
							size={13}
							className="shrink-0"
							aria-hidden="true"
						/>
						{rotuloAlocadas(sprint.totalAtividades)}
					</span>
				</span>
			</button>
		</li>
	)
}
