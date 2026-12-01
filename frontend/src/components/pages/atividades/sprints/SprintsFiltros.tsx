import { Search } from 'lucide-react'
import {
	SITUACOES_SPRINT,
	ROTULOS_SITUACAO_SPRINT,
	type FiltrosSprints,
} from '../../../../services/atividades/tipos'

export function SprintsFiltros({
	filtros,
	total,
	onChange,
}: {
	filtros: FiltrosSprints
	total: number | null
	onChange: (filtros: FiltrosSprints) => void
}) {
	const controle =
		'min-h-11 w-full rounded-md border border-hairline bg-canvas px-3 text-sm text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red dark:[color-scheme:dark]'

	return (
		<section aria-label="Filtros das sprints" className="mt-6 min-w-0">
			<div className="grid gap-4 sm:grid-cols-[minmax(0,1.4fr)_minmax(10rem,0.8fr)]">
				<div>
					<label
						htmlFor="sprints-busca"
						className="mb-1.5 block text-xs font-medium text-body"
					>
						Buscar sprint
					</label>
					<div className="relative">
						<Search
							size={17}
							aria-hidden="true"
							className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-mute"
						/>
						<input
							id="sprints-busca"
							type="search"
							value={filtros.busca ?? ''}
							onChange={(event) =>
								onChange({
									...filtros,
									busca: event.target.value,
								})
							}
							placeholder="Buscar por nome"
							className="min-h-11 w-full rounded-md border border-hairline bg-canvas py-2 pl-10 pr-3 text-sm text-ink placeholder:text-ash focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
						/>
					</div>
				</div>
				<div>
					<label
						htmlFor="sprints-situacao"
						className="mb-1.5 block text-xs font-medium text-body"
					>
						Situação
					</label>
					<select
						id="sprints-situacao"
						value={filtros.situacao ?? ''}
						onChange={(event) =>
							onChange({
								...filtros,
								situacao:
									(event.target
										.value as FiltrosSprints['situacao']) ||
									undefined,
							})
						}
						className={controle}
					>
						<option value="">Todas as situações</option>
						{SITUACOES_SPRINT.map((situacao) => (
							<option key={situacao} value={situacao}>
								{ROTULOS_SITUACAO_SPRINT[situacao]}
							</option>
						))}
					</select>
				</div>
			</div>
			<div className="mt-3 flex flex-wrap items-center justify-between gap-3">
				<p className="text-xs text-mute">
					Abra uma sprint para consultar as atividades e as ações
					disponíveis.
				</p>
				<p aria-live="polite" className="text-xs text-mute">
					{total === null
						? 'Carregando sprints...'
						: `${total} ${total === 1 ? 'sprint listada' : 'sprints listadas'}`}
				</p>
			</div>
		</section>
	)
}
