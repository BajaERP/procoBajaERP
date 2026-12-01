import { CalendarDays, Users } from 'lucide-react'
import { formatarData } from '../../../../services/atividades/datas'
import type {
	AtividadeNoQuadro,
	Indicacao,
	OpcaoResumo,
} from '../../../../services/atividades/tipos'
import { IndicacaoBadge } from '../indicacoes/IndicacaoBadge'
import { nomesResponsaveis, nomesSubsistemas } from './utils'

export function QuadroCartao({
	atividade,
	subsistemas,
	indicacoes = [],
	onAbrir,
}: {
	atividade: AtividadeNoQuadro
	subsistemas: OpcaoResumo[]
	indicacoes?: Indicacao[]
	onAbrir: (atividade: AtividadeNoQuadro) => void
}) {
	const sprintEncerrada = atividade.sprint?.situacao === 'encerrada'
	const daAtividade = indicacoes.filter(
		(indicacao) => indicacao.atividadeId === atividade.id,
	)
	const exibidas = daAtividade.slice(0, 2)
	const restantes = daAtividade.length - exibidas.length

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
				{daAtividade.length > 0 && (
					<span className="flex flex-wrap items-center gap-1">
						{exibidas.map((indicacao) => (
							<IndicacaoBadge
								key={indicacao.id}
								indicacao={indicacao}
							/>
						))}
						{restantes > 0 && (
							<span
								title={`${restantes} outras indicações`}
								className="inline-flex rounded-full border border-hairline bg-surface-raised px-2 py-0.5 text-[11px] font-semibold text-body"
							>
								+{restantes}
							</span>
						)}
					</span>
				)}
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
