import {
	ESTADOS_ATIVIDADE,
	ROTULOS_ESTADO,
	type AtividadeNoQuadro,
	type Indicacao,
	type OpcaoResumo,
} from '../../../../services/atividades/tipos'
import { QuadroCartao } from './QuadroCartao'
import { faixaEstado } from './utils'

export function QuadroColunas({
	atividades,
	subsistemas,
	indicacoes = [],
	onAbrir,
}: {
	atividades: AtividadeNoQuadro[]
	subsistemas: OpcaoResumo[]
	indicacoes?: readonly Indicacao[]
	onAbrir: (atividade: AtividadeNoQuadro) => void
}) {
	return (
		<div
			role="group"
			aria-label="Colunas do quadro de atividades"
			tabIndex={0}
			className="mt-4 min-w-0 overflow-x-auto overscroll-x-contain rounded-lg border border-hairline bg-surface-soft p-2 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
		>
			<div className="flex gap-3">
				{ESTADOS_ATIVIDADE.map((estado) => {
					const itens = atividades.filter(
						(atividade) => atividade.estado === estado,
					)
					const tituloId = `quadro-coluna-${estado}`

					return (
						<section
							key={estado}
							aria-labelledby={tituloId}
							className="flex min-w-[15rem] flex-1 flex-col overflow-hidden rounded-lg border border-hairline bg-surface-card"
						>
							<div
								aria-hidden="true"
								className={`h-1 ${faixaEstado(estado)}`}
							/>
							<header className="flex items-center justify-between gap-2 px-3 py-2.5">
								<h3
									id={tituloId}
									className="text-sm font-semibold text-ink"
								>
									{ROTULOS_ESTADO[estado]}
								</h3>
								<span
									aria-label={
										itens.length === 1
											? '1 atividade'
											: `${itens.length} atividades`
									}
									className="inline-flex min-w-6 items-center justify-center rounded-full bg-surface-raised px-2 py-0.5 text-xs font-semibold text-body"
								>
									{itens.length}
								</span>
							</header>
							<ul className="flex flex-1 flex-col gap-2 px-2 pb-2">
								{itens.length === 0 ? (
									<li className="rounded-md border border-dashed border-hairline px-3 py-6 text-center text-xs text-mute">
										Nenhuma atividade
									</li>
								) : (
									itens.map((atividade) => (
										<QuadroCartao
											key={atividade.id}
											atividade={atividade}
											subsistemas={subsistemas}
											indicacoes={indicacoes}
											onAbrir={onAbrir}
										/>
									))
								)}
							</ul>
						</section>
					)
				})}
			</div>
		</div>
	)
}
