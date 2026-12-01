import { CalendarDays, Users } from 'lucide-react'
import { formatarData } from '../../../../services/atividades/datas'
import type {
	AtividadeNoQuadro,
	Indicacao,
	OpcaoResumo,
} from '../../../../services/atividades/tipos'
import { IndicacaoSinais } from '../indicacoes/IndicacaoSinais'
import { indicacoesDaAtividade } from '../indicacoes/utils'
import { nomesResponsaveis, nomesSubsistemas } from './utils'

export function QuadroCartao({
	atividade,
	subsistemas,
	indicacoes = [],
	onAbrir,
}: {
	atividade: AtividadeNoQuadro
	subsistemas: OpcaoResumo[]
	indicacoes?: readonly Indicacao[]
	onAbrir: (atividade: AtividadeNoQuadro) => void
}) {
	const sprintEncerrada = atividade.sprint?.situacao === 'encerrada'
	const daAtividade = indicacoesDaAtividade(indicacoes, atividade.id)

	return (
		<li>
			<button
				type="button"
				onClick={() => onAbrir(atividade)}
				className="group flex min-h-11 w-full flex-col gap-2 rounded-md border border-hairline bg-canvas p-3 text-left hover:border-red-light hover:bg-surface-raised focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
			>
				<span className="break-words text-sm font-semibold text-ink">
					{atividade.titulo}
				</span>
				<IndicacaoSinais indicacoes={daAtividade} />
				{(atividade.subsistemaIds.length > 1 || sprintEncerrada) && (
					<span className="flex flex-wrap items-center gap-1.5">
						{atividade.subsistemaIds.length > 1 && (
							<span className="rounded-full bg-state-info-bg px-2 py-0.5 text-[11px] font-semibold text-state-info">
								Compartilhada
							</span>
						)}
						{sprintEncerrada && (
							<span className="rounded-full bg-state-warning-bg px-2 py-0.5 text-[11px] font-semibold text-state-warning">
								Sprint encerrada
							</span>
						)}
					</span>
				)}
				<span className="break-words text-xs text-mute">
					{nomesSubsistemas(atividade, subsistemas)}
				</span>
				<span className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-body">
					<span className="inline-flex min-w-0 items-center gap-1">
						<Users
							size={13}
							className="shrink-0 text-mute"
							aria-hidden="true"
						/>
						<span className="break-words">
							{nomesResponsaveis(atividade)}
						</span>
					</span>
					<span className="inline-flex items-center gap-1">
						<CalendarDays
							size={13}
							className="shrink-0 text-mute"
							aria-hidden="true"
						/>
						{formatarData(atividade.prazo)}
					</span>
				</span>
			</button>
		</li>
	)
}
