import { AlertCircle, Info, RotateCcw } from 'lucide-react'

export function SprintsCarregando({
	mensagem = 'Carregando sprints...',
}: {
	mensagem?: string
}) {
	return (
		<section role="status" aria-live="polite" className="mt-6 space-y-4">
			<p className="text-sm text-mute">{mensagem}</p>
			<div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3">
				{[0, 1, 2].map((cartao) => (
					<div
						key={cartao}
						className="h-32 animate-pulse rounded-lg bg-surface-card motion-reduce:animate-none"
					/>
				))}
			</div>
		</section>
	)
}

export function SprintsVazio({
	comFiltros,
	onLimparFiltros,
}: {
	comFiltros: boolean
	onLimparFiltros?: () => void
}) {
	return (
		<div
			role="status"
			className="mt-6 rounded-lg border border-hairline bg-surface-card px-5 py-10 text-center"
		>
			<h2 className="font-semibold text-ink">
				{comFiltros
					? 'Nenhuma sprint encontrada'
					: 'Nenhuma sprint planejada'}
			</h2>
			<p className="mt-1 text-sm text-mute">
				{comFiltros
					? 'Ajuste a busca ou a situação para ver outras sprints.'
					: 'Quando houver sprints criadas, elas aparecerão agrupadas por situação.'}
			</p>
			{comFiltros && onLimparFiltros && (
				<button
					type="button"
					onClick={onLimparFiltros}
					className="mt-4 inline-flex min-h-11 items-center justify-center rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
				>
					Limpar filtros
				</button>
			)}
		</div>
	)
}

export function SprintsErro({
	mensagem,
	onTentarNovamente,
}: {
	mensagem: string
	onTentarNovamente?: () => void
}) {
	return (
		<section
			role="alert"
			className="mt-6 rounded-lg border border-state-error bg-state-error-bg p-6"
		>
			<div className="flex items-start gap-3 text-state-error">
				<AlertCircle
					size={20}
					className="mt-0.5 shrink-0"
					aria-hidden="true"
				/>
				<div className="min-w-0">
					<h2 className="font-semibold">
						Falha ao carregar as sprints
					</h2>
					<p className="mt-1 break-words text-sm">{mensagem}</p>
				</div>
			</div>
			{onTentarNovamente && (
				<button
					type="button"
					onClick={onTentarNovamente}
					className="mt-4 inline-flex min-h-11 items-center gap-2 rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
				>
					<RotateCcw size={16} aria-hidden="true" /> Tentar novamente
				</button>
			)}
		</section>
	)
}

export function SprintsSomenteLeitura() {
	return (
		<p
			role="status"
			className="mt-5 flex items-start gap-3 rounded-md border border-state-info bg-state-info-bg px-4 py-3 text-sm text-state-info"
		>
			<Info size={18} className="mt-0.5 shrink-0" aria-hidden="true" />
			<span>
				Modo consulta: seu perfil pode abrir os detalhes das sprints e
				consultar as atividades alocadas, mas não pode criar, editar,
				iniciar, alocar, retirar ou encerrar.
			</span>
		</p>
	)
}
