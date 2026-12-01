import { IndicacaoBadge } from './IndicacaoBadge'
import { SELOS_POR_CARTAO } from './utils'
import type { Indicacao } from '../../../../services/atividades/tipos'

function rotuloRestantes(restantes: number): string {
	return restantes === 1 ? 'mais 1 indicação' : `mais ${restantes} indicações`
}

/**
 * Fileira de selos de indicação para cartões e linhas. Recebe a lista já
 * filtrada pelo assunto, mostra no máximo `limite` selos e resume o resto em
 * um contador acessível: nada é cortado em silêncio e a lista completa continua
 * no painel e no detalhe.
 */
export function IndicacaoSinais({
	indicacoes,
	limite = SELOS_POR_CARTAO,
	className = '',
}: {
	indicacoes: readonly Indicacao[]
	limite?: number
	className?: string
}) {
	if (indicacoes.length === 0) return null
	const exibidas = indicacoes.slice(0, limite)
	const restantes = indicacoes.length - exibidas.length

	return (
		<span
			className={`flex min-w-0 flex-wrap items-center gap-1 ${className}`}
		>
			{exibidas.map((indicacao) => (
				<IndicacaoBadge key={indicacao.id} indicacao={indicacao} />
			))}
			{restantes > 0 && (
				<span className="inline-flex rounded-full border border-hairline bg-surface-raised px-2 py-0.5 text-[11px] font-semibold text-body">
					<span aria-hidden="true">+{restantes}</span>
					<span className="sr-only">
						{rotuloRestantes(restantes)}
					</span>
				</span>
			)}
		</span>
	)
}
