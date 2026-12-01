import { AlertCircle, Info, RotateCcw } from 'lucide-react'

export function QuadroCarregando({
	mensagem = 'Carregando quadro...',
}: {
	mensagem?: string
}) {
	return (
		<section role="status" aria-live="polite" className="mt-6 space-y-4">
			<p className="text-sm text-mute">{mensagem}</p>
			<div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
				{[0, 1, 2, 3].map((coluna) => (
					<div
						key={coluna}
						className="h-56 animate-pulse rounded-lg bg-surface-card motion-reduce:animate-none"
					/>
				))}
			</div>
		</section>
	)
}

export function QuadroVazio({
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
					? 'Nenhuma atividade encontrada'
					: 'Nenhuma atividade no quadro'}
			</h2>
			<p className="mt-1 text-sm text-mute">
				{comFiltros
					? 'Ajuste os filtros para ver outras atividades da Sprint.'
					: 'Quando houver atividades alocadas na Sprint, elas aparecerão neste quadro.'}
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

export function QuadroErro({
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
						Falha ao carregar o quadro
					</h2>
					<p className="mt-1 text-sm">{mensagem}</p>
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

export function QuadroSomenteLeitura() {
	return (
		<p
			role="status"
			className="mt-5 flex items-start gap-3 rounded-md border border-state-info bg-state-info-bg px-4 py-3 text-sm text-state-info"
		>
			<Info size={18} className="mt-0.5 shrink-0" aria-hidden="true" />
			<span>
				Modo consulta: seu perfil pode abrir os detalhes das atividades,
				mas não pode atualizar o andamento nem reabrir concluídas.
			</span>
		</p>
	)
}
