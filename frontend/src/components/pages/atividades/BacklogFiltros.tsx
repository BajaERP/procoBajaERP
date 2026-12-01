import { Search } from 'lucide-react'
import type { FiltrosBacklog } from '../../../services/atividades/tipos'

export function BacklogFiltros({
	filtros,
	subsistemas,
	responsaveis,
	total,
	onChange,
}: {
	filtros: FiltrosBacklog
	subsistemas: { id: string; nome: string }[]
	responsaveis: { id: string; nome: string; subsistemaId: string | null }[]
	total: number | null
	onChange: (filtros: FiltrosBacklog) => void
}) {
	const controle =
		'min-h-11 w-full rounded-md border border-hairline bg-canvas px-3 text-sm text-ink dark:[color-scheme:dark]'

	return (
		<section aria-label="Filtros do backlog" className="mt-6 min-w-0">
			<div className="grid gap-4 md:grid-cols-[minmax(0,1.4fr)_minmax(10rem,0.8fr)_minmax(10rem,0.8fr)]">
				<div>
					<label
						htmlFor="backlog-busca"
						className="mb-1.5 block text-xs font-medium text-body"
					>
						Buscar atividade
					</label>
					<div className="relative">
						<Search
							size={17}
							aria-hidden="true"
							className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-mute"
						/>
						<input
							id="backlog-busca"
							type="search"
							value={filtros.busca ?? ''}
							onChange={(event) =>
								onChange({
									...filtros,
									busca: event.target.value,
								})
							}
							placeholder="Buscar por título ou descrição"
							className="min-h-11 w-full rounded-md border border-hairline bg-canvas py-2 pl-10 pr-3 text-sm text-ink placeholder:text-ash"
						/>
					</div>
				</div>
				<div>
					<label
						htmlFor="backlog-subsistema"
						className="mb-1.5 block text-xs font-medium text-body"
					>
						Subsistema
					</label>
					<select
						id="backlog-subsistema"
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
						htmlFor="backlog-responsavel"
						className="mb-1.5 block text-xs font-medium text-body"
					>
						Responsável
					</label>
					<select
						id="backlog-responsavel"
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
				<label
					htmlFor="backlog-arquivadas"
					className="inline-flex min-h-11 cursor-pointer items-center gap-3 text-sm text-body"
				>
					<input
						id="backlog-arquivadas"
						type="checkbox"
						checked={filtros.incluirArquivadas === true}
						onChange={(event) =>
							onChange({
								...filtros,
								incluirArquivadas: event.target.checked,
							})
						}
						className="size-4 accent-red"
					/>
					Incluir atividades arquivadas
				</label>
				<p aria-live="polite" className="text-xs text-mute">
					{total === null
						? 'Carregando atividades...'
						: `${total} ${total === 1 ? 'atividade listada' : 'atividades listadas'}`}
				</p>
			</div>
		</section>
	)
}
