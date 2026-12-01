import type {
	FiltrosQuadro,
	OpcaoPessoa,
	OpcaoResumo,
} from '../../../../services/atividades/tipos'

export function QuadroFiltros({
	filtros,
	subsistemas,
	responsaveis,
	total,
	onChange,
}: {
	filtros: FiltrosQuadro
	subsistemas: OpcaoResumo[]
	responsaveis: OpcaoPessoa[]
	total: number | null
	onChange: (filtros: FiltrosQuadro) => void
}) {
	const controle =
		'min-h-11 w-full rounded-md border border-hairline bg-canvas px-3 text-sm text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red dark:[color-scheme:dark]'

	return (
		<section aria-label="Filtros do quadro" className="mt-6 min-w-0">
			<div className="grid gap-4 sm:grid-cols-2">
				<div>
					<label
						htmlFor="quadro-subsistema"
						className="mb-1.5 block text-xs font-medium text-body"
					>
						Subsistema
					</label>
					<select
						id="quadro-subsistema"
						value={filtros.subsistemaId ?? ''}
						onChange={(event) =>
							onChange({
								...filtros,
								subsistemaId: event.target.value,
							})
						}
						className={controle}
					>
						<option value="">Todos os subsistemas</option>
						{subsistemas.map((subsistema) => (
							<option key={subsistema.id} value={subsistema.id}>
								{subsistema.nome}
							</option>
						))}
					</select>
				</div>
				<div>
					<label
						htmlFor="quadro-responsavel"
						className="mb-1.5 block text-xs font-medium text-body"
					>
						Responsável
					</label>
					<select
						id="quadro-responsavel"
						value={filtros.responsavelId ?? ''}
						onChange={(event) =>
							onChange({
								...filtros,
								responsavelId: event.target.value,
							})
						}
						className={controle}
					>
						<option value="">Todos os responsáveis</option>
						{responsaveis.map((responsavel) => (
							<option key={responsavel.id} value={responsavel.id}>
								{responsavel.nome}
							</option>
						))}
					</select>
				</div>
			</div>
			<div className="mt-3 flex flex-wrap items-center justify-between gap-3">
				<p className="text-xs text-mute">
					Abra uma atividade para consultar o histórico e atualizar o
					andamento.
				</p>
				<p aria-live="polite" className="text-xs text-mute">
					{total === null
						? 'Carregando atividades...'
						: `${total} ${total === 1 ? 'atividade no quadro' : 'atividades no quadro'}`}
				</p>
			</div>
		</section>
	)
}
