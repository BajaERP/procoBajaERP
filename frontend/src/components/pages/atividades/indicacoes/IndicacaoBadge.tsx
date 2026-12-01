import {
	AlertTriangle,
	ArrowRightLeft,
	CalendarClock,
	TrendingDown,
	UserX,
	type LucideIcon,
} from 'lucide-react'
import {
	ROTULOS_TIPO_INDICACAO,
	type GravidadeIndicacao,
	type Indicacao,
	type TipoIndicacao,
} from '../../../../services/atividades/tipos'

const ICONE_POR_TIPO: Record<TipoIndicacao, LucideIcon> = {
	'pouco-progresso': TrendingDown,
	atraso: AlertTriangle,
	'data-final': CalendarClock,
	transferida: ArrowRightLeft,
	'sem-responsavel': UserX,
}

// A cor reforça a gravidade, mas o rótulo textual é sempre visível: cor nunca
// é o único canal de informação.
const TOM_POR_GRAVIDADE: Record<GravidadeIndicacao, string> = {
	atraso: 'border-state-error bg-state-error-bg text-state-error',
	atencao: 'border-state-warning bg-state-warning-bg text-state-warning',
	informativa: 'border-hairline bg-surface-raised text-body',
}

export function IndicacaoBadge({
	indicacao,
	className = '',
}: {
	indicacao: Indicacao
	className?: string
}) {
	const Icone = ICONE_POR_TIPO[indicacao.tipo]

	return (
		<span
			title={indicacao.mensagem}
			data-tipo={indicacao.tipo}
			data-gravidade={indicacao.gravidade}
			className={`inline-flex max-w-full items-start gap-1 rounded-full border px-2 py-0.5 text-[11px] font-semibold leading-tight ${TOM_POR_GRAVIDADE[indicacao.gravidade]} ${className}`}
		>
			<Icone size={12} className="mt-px shrink-0" aria-hidden="true" />
			<span className="min-w-0 break-words">
				{ROTULOS_TIPO_INDICACAO[indicacao.tipo]}
			</span>
		</span>
	)
}
