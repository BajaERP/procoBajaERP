import { Eye } from 'lucide-react'
import { formatarData } from '../../../services/atividades/datas'
import type {
	Atividade,
	Indicacao,
	OpcoesBacklog,
} from '../../../services/atividades/tipos'
import { IndicacaoSinais } from './indicacoes/IndicacaoSinais'
import { indicacoesDaAtividade } from './indicacoes/utils'

function nomesSubsistemas(atividade: Atividade, opcoes: OpcoesBacklog): string {
	const nomes = atividade.subsistemaIds.map(
		(id) =>
			opcoes.consulta.subsistemas.find((item) => item.id === id)?.nome ??
			id,
	)
	return nomes.length ? nomes.join(', ') : '—'
}

function nomesResponsaveis(atividade: Atividade): string {
	if (atividade.responsaveis.length === 0) return 'Sem responsável'
	return atividade.responsaveis.map((item) => item.nome).join(', ')
}

function Estimativa({ valor }: { valor: Atividade['estimativa'] }) {
	return valor === null ? (
		<span className="text-mute">—</span>
	) : (
		<span>{valor} pontos</span>
	)
}

function Prioridade({ valor }: { valor: Atividade['prioridade'] }) {
	const nomes = {
		BAIXA: 'Baixa',
		MEDIA: 'Média',
		ALTA: 'Alta',
		URGENTE: 'Urgente',
	} satisfies Record<Atividade['prioridade'], string>

	return <span>{nomes[valor]}</span>
}

function Status({ arquivada }: { arquivada: boolean }) {
	return (
		<span
			className={`inline-flex justify-center rounded-full px-2.5 py-1 text-xs font-semibold ${arquivada ? 'bg-state-warning-bg text-state-warning' : 'bg-state-success-bg text-state-success'}`}
		>
			{arquivada ? 'Arquivada' : 'Ativa'}
		</span>
	)
}

export function BacklogLista({
	atividades,
	opcoes,
	indicacoes = [],
	onAbrir,
}: {
	atividades: Atividade[]
	opcoes: OpcoesBacklog
	indicacoes?: readonly Indicacao[]
	onAbrir: (atividade: Atividade) => void
}) {
	return (
		<>
			<div className="mt-4 hidden overflow-x-auto rounded-lg border border-hairline bg-surface-card md:block">
				<table className="w-full min-w-[840px] border-collapse text-left text-xs">
					<caption className="sr-only">Atividades do backlog</caption>
					<thead className="border-b border-hairline bg-surface-raised text-[11px] font-semibold uppercase text-mute">
						<tr>
							<th scope="col" className="px-4 py-3">
								Atividade
							</th>
							<th scope="col" className="px-4 py-3">
								Subsistemas
							</th>
							<th scope="col" className="px-4 py-3">
								Responsáveis
							</th>
							<th scope="col" className="px-4 py-3">
								Prazo
							</th>
							<th scope="col" className="px-4 py-3">
								Prioridade
							</th>
							<th scope="col" className="px-4 py-3">
								Estimativa
							</th>
							<th scope="col" className="px-4 py-3">
								Situação
							</th>
							<th scope="col" className="px-4 py-3">
								Ações
							</th>
						</tr>
					</thead>
					<tbody>
						{atividades.map((atividade) => (
							<tr
								key={atividade.id}
								className="border-b border-hairline-soft last:border-b-0"
							>
								<th
									scope="row"
									className="max-w-[22rem] px-4 py-3 align-top font-semibold text-ink"
								>
									<span className="flex flex-wrap items-center gap-2 break-words">
										{atividade.titulo}
										{atividade.subsistemaIds.length > 1 && (
											<span className="rounded-full bg-state-info-bg px-2 py-0.5 text-[11px] font-semibold text-state-info">
												Compartilhada
											</span>
										)}
									</span>
									<IndicacaoSinais
										indicacoes={indicacoesDaAtividade(
											indicacoes,
											atividade.id,
										)}
										className="mt-1.5"
									/>
									{atividade.descricao && (
										<span className="mt-1 block font-normal text-mute break-words">
											{atividade.descricao}
										</span>
									)}
								</th>
								<td className="px-4 py-3 align-top text-body">
									{nomesSubsistemas(atividade, opcoes)}
								</td>
								<td className="px-4 py-3 align-top text-body">
									{nomesResponsaveis(atividade)}
								</td>
								<td className="px-4 py-3 align-top text-body">
									{formatarData(atividade.prazo)}
								</td>
								<td className="px-4 py-3 align-top text-body">
									<Prioridade valor={atividade.prioridade} />
								</td>
								<td className="px-4 py-3 align-top text-body">
									<Estimativa valor={atividade.estimativa} />
								</td>
								<td className="px-4 py-3 align-top">
									<Status arquivada={atividade.arquivada} />
								</td>
								<td className="px-4 py-3 align-top">
									<button
										type="button"
										onClick={() => onAbrir(atividade)}
										className="inline-flex min-h-11 items-center gap-2 rounded-md px-2 text-xs font-semibold text-link hover:bg-selected"
									>
										<Eye size={15} aria-hidden="true" />{' '}
										Detalhes
									</button>
								</td>
							</tr>
						))}
					</tbody>
				</table>
			</div>

			<div className="mt-4 space-y-2 md:hidden">
				{atividades.map((atividade) => (
					<article
						key={atividade.id}
						className="rounded-lg border border-hairline bg-surface-card p-4"
					>
						<div className="flex flex-wrap items-start justify-between gap-2">
							<h2 className="min-w-0 flex-1 font-semibold text-ink break-words">
								{atividade.titulo}
							</h2>
							<Status arquivada={atividade.arquivada} />
						</div>
						<div className="mt-1 flex flex-wrap gap-2">
							{atividade.subsistemaIds.length > 1 && (
								<span className="rounded-full bg-state-info-bg px-2 py-0.5 text-[11px] font-semibold text-state-info">
									Compartilhada
								</span>
							)}
							<IndicacaoSinais
								indicacoes={indicacoesDaAtividade(
									indicacoes,
									atividade.id,
								)}
							/>
						</div>
						{atividade.descricao && (
							<p className="mt-2 text-xs text-mute break-words">
								{atividade.descricao}
							</p>
						)}
						<dl className="mt-3 space-y-1 border-t border-hairline-soft pt-3 text-xs">
							<div className="flex gap-2">
								<dt className="shrink-0 text-mute">
									Subsistemas:
								</dt>
								<dd className="text-body">
									{nomesSubsistemas(atividade, opcoes)}
								</dd>
							</div>
							<div className="flex gap-2">
								<dt className="shrink-0 text-mute">
									Responsáveis:
								</dt>
								<dd className="text-body">
									{nomesResponsaveis(atividade)}
								</dd>
							</div>
							<div className="flex gap-2">
								<dt className="shrink-0 text-mute">Prazo:</dt>
								<dd className="text-body">
									{formatarData(atividade.prazo)}
								</dd>
							</div>
							<div className="flex gap-2">
								<dt className="shrink-0 text-mute">
									Prioridade:
								</dt>
								<dd className="text-body">
									<Prioridade valor={atividade.prioridade} />
								</dd>
							</div>
							<div className="flex gap-2">
								<dt className="shrink-0 text-mute">
									Estimativa:
								</dt>
								<dd className="text-body">
									<Estimativa valor={atividade.estimativa} />
								</dd>
							</div>
						</dl>
						<button
							type="button"
							onClick={() => onAbrir(atividade)}
							className="mt-3 inline-flex min-h-11 items-center gap-2 rounded-md px-2 text-xs font-semibold text-link hover:bg-selected"
						>
							<Eye size={15} aria-hidden="true" /> Ver detalhes
						</button>
					</article>
				))}
			</div>
		</>
	)
}
