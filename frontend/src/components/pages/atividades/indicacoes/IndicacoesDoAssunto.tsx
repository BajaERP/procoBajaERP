import { BellRing } from 'lucide-react'
import type { ReactNode } from 'react'
import { formatarData } from '../../../../services/atividades/datas'
import type { Indicacao } from '../../../../services/atividades/tipos'
import { IndicacaoBadge } from './IndicacaoBadge'

/**
 * Bloco de indicação: o selo diz o tipo, o texto do contrato explica o que
 * aconteceu e `acao` leva aonde o assunto se resolve.
 */
export function IndicacaoItem({
	indicacao,
	acao,
}: {
	indicacao: Indicacao
	acao?: ReactNode
}) {
	return (
		<li className="min-w-0 rounded-md border border-hairline bg-surface-card p-3">
			<div className="flex min-w-0 flex-wrap items-center justify-between gap-2">
				<IndicacaoBadge indicacao={indicacao} />
				{indicacao.prazo && (
					<span className="text-xs text-mute break-words">
						Prazo: {formatarData(indicacao.prazo)}
					</span>
				)}
			</div>
			{indicacao.titulo && (
				<p className="mt-2 break-words text-sm font-semibold text-ink">
					{indicacao.titulo}
				</p>
			)}
			<p className="mt-1 break-words text-sm leading-relaxed text-body">
				{indicacao.mensagem}
			</p>
			{acao}
		</li>
	)
}

/** Seção "Indicações" reutilizada pelo detalhe do Backlog e do Quadro. */
export function IndicacoesDoAssunto({
	indicacoes,
	tituloId,
}: {
	indicacoes: readonly Indicacao[]
	tituloId: string
}) {
	if (indicacoes.length === 0) return null

	return (
		<section
			aria-labelledby={tituloId}
			className="mt-6 rounded-md border border-hairline bg-surface-soft p-4"
		>
			<h3
				id={tituloId}
				className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-mute"
			>
				<BellRing size={14} aria-hidden="true" />
				Indicações de andamento e prazo
			</h3>
			<ul className="mt-3 min-w-0 space-y-2">
				{indicacoes.map((indicacao) => (
					<IndicacaoItem key={indicacao.id} indicacao={indicacao} />
				))}
			</ul>
		</section>
	)
}
