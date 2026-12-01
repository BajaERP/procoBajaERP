import { useEffect, useRef } from 'react'
import { Archive, Pencil, X } from 'lucide-react'
import {
	formatarData,
	formatarDataHora,
} from '../../../services/atividades/datas'
import type {
	Atividade,
	OpcoesBacklog,
} from '../../../services/atividades/tipos'

function Badge({
	children,
	tom,
}: {
	children: string
	tom: 'sucesso' | 'aviso' | 'info'
}) {
	const classe =
		tom === 'sucesso'
			? 'bg-state-success-bg text-state-success'
			: tom === 'aviso'
				? 'bg-state-warning-bg text-state-warning'
				: 'bg-state-info-bg text-state-info'
	return (
		<span
			className={`inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ${classe}`}
		>
			{children}
		</span>
	)
}

export function DetalheAtividade({
	atividade,
	opcoes,
	onClose,
	onEditar,
	onArquivar,
}: {
	atividade: Atividade
	opcoes: OpcoesBacklog
	onClose: () => void
	onEditar?: () => void
	onArquivar?: () => void
}) {
	const painelRef = useRef<HTMLDialogElement>(null)
	const capacidades = opcoes.capacidades
	const podeEditar = capacidades.editar && !atividade.arquivada && !!onEditar
	const podeArquivar =
		capacidades.arquivar && !atividade.arquivada && !!onArquivar

	useEffect(() => {
		const dialog = painelRef.current!
		const previousFocus = document.activeElement
		const previousOverflow = document.body.style.overflow
		dialog.showModal()
		document.body.style.overflow = 'hidden'
		return () => {
			dialog.close()
			document.body.style.overflow = previousOverflow
			if (
				previousFocus instanceof HTMLElement &&
				previousFocus.isConnected
			)
				previousFocus.focus()
		}
	}, [])

	const nomeSubsistema = (id: string) =>
		opcoes.subsistemas.find((item) => item.id === id)?.nome ?? id
	const responsavel = (id: string) =>
		opcoes.responsaveis.find((item) => item.id === id)
	const autor = atividade.arquivamento
		? opcoes.responsaveis.find(
				(item) => item.id === atividade.arquivamento?.autorId,
			)
		: undefined

	return (
		<dialog
			ref={painelRef}
			aria-labelledby="detalhe-atividade-titulo"
			onCancel={(event) => {
				event.preventDefault()
				onClose()
			}}
			onClick={(event) => {
				if (event.target === event.currentTarget) onClose()
			}}
			className="fixed inset-0 m-0 flex h-dvh max-h-dvh w-full max-w-none flex-col overflow-hidden border-0 bg-surface-card p-0 text-ink shadow-xl backdrop:bg-black/60 md:inset-y-0 md:left-auto md:right-0 md:h-dvh md:w-[min(42vw,620px)] md:min-w-[420px] md:border-l md:border-hairline"
		>
			<header className="flex shrink-0 items-start justify-between gap-4 border-b border-hairline px-5 py-4 md:px-7">
				<div className="min-w-0">
					<p className="text-xs font-semibold uppercase tracking-wide text-mute">
						Atividades e sprints
					</p>
					<h2
						id="detalhe-atividade-titulo"
						className="mt-1 break-words text-lg font-bold text-ink"
					>
						{atividade.titulo}
					</h2>
					<div className="mt-2 flex flex-wrap gap-2">
						<Badge tom={atividade.arquivada ? 'aviso' : 'sucesso'}>
							{atividade.arquivada ? 'Arquivada' : 'Ativa'}
						</Badge>
						{atividade.subsistemaIds.length > 1 && (
							<Badge tom="info">Compartilhada</Badge>
						)}
					</div>
				</div>
				<button
					type="button"
					onClick={onClose}
					aria-label="Fechar detalhes da atividade"
					className="inline-flex size-11 shrink-0 items-center justify-center rounded-md text-mute hover:bg-surface-soft"
				>
					<X size={19} aria-hidden="true" />
				</button>
			</header>

			<div className="min-h-0 flex-1 overflow-y-auto px-5 py-6 md:px-7">
				<section aria-labelledby="detalhe-descricao">
					<h3
						id="detalhe-descricao"
						className="text-xs font-semibold uppercase tracking-wide text-mute"
					>
						Descrição
					</h3>
					<p className="mt-2 whitespace-pre-wrap break-words text-sm leading-relaxed text-body">
						{atividade.descricao || 'Sem descrição informada.'}
					</p>
				</section>

				<section
					aria-labelledby="detalhe-planejamento"
					className="mt-6"
				>
					<h3
						id="detalhe-planejamento"
						className="text-xs font-semibold uppercase tracking-wide text-mute"
					>
						Planejamento
					</h3>
					<dl className="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-2">
						<div className="rounded-md border border-hairline bg-surface-soft p-3">
							<dt className="text-xs text-mute">Prazo</dt>
							<dd className="mt-1 text-sm font-semibold text-ink">
								{formatarData(atividade.prazo)}
							</dd>
						</div>
						<div className="rounded-md border border-hairline bg-surface-soft p-3">
							<dt className="text-xs text-mute">
								Estimativa de esforço
							</dt>
							<dd className="mt-1 text-sm font-semibold text-ink">
								{atividade.estimativa === null
									? 'Sem estimativa'
									: `${atividade.estimativa} pontos`}
							</dd>
						</div>
					</dl>
				</section>

				<section aria-labelledby="detalhe-subsistemas" className="mt-6">
					<h3
						id="detalhe-subsistemas"
						className="text-xs font-semibold uppercase tracking-wide text-mute"
					>
						Subsistemas
					</h3>
					<ul className="mt-2 flex flex-wrap gap-2">
						{atividade.subsistemaIds.map((id) => (
							<li
								key={id}
								className="rounded-full bg-selected px-3 py-1 text-xs font-semibold text-link"
							>
								{nomeSubsistema(id)}
							</li>
						))}
					</ul>
				</section>

				<section
					aria-labelledby="detalhe-responsaveis"
					className="mt-6"
				>
					<h3
						id="detalhe-responsaveis"
						className="text-xs font-semibold uppercase tracking-wide text-mute"
					>
						Responsáveis
					</h3>
					{atividade.responsavelIds.length === 0 ? (
						<p className="mt-2 text-sm text-mute">
							Sem responsável definido.
						</p>
					) : (
						<ul className="mt-2 space-y-2">
							{atividade.responsavelIds.map((id) => {
								const pessoa = responsavel(id)
								const externo =
									pessoa?.subsistemaId !== null &&
									pessoa?.subsistemaId !== undefined &&
									!atividade.subsistemaIds.includes(
										pessoa.subsistemaId,
									)
								return (
									<li
										key={id}
										className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-hairline bg-surface-soft px-3 py-2"
									>
										<span className="text-sm text-ink">
											{pessoa?.nome ?? id}
										</span>
										<span className="text-xs text-mute">
											{pessoa?.subsistemaId
												? nomeSubsistema(
														pessoa.subsistemaId,
													)
												: 'Sem subsistema'}
											{externo
												? ' · outro subsistema'
												: ''}
										</span>
									</li>
								)
							})}
						</ul>
					)}
				</section>

				{atividade.arquivada && atividade.arquivamento && (
					<section
						aria-labelledby="detalhe-arquivamento"
						className="mt-6 rounded-md border border-state-warning bg-state-warning-bg p-4 text-state-warning"
					>
						<h3
							id="detalhe-arquivamento"
							className="text-xs font-semibold uppercase tracking-wide"
						>
							Arquivamento
						</h3>
						<p className="mt-2 whitespace-pre-wrap break-words text-sm">
							{atividade.arquivamento.motivo}
						</p>
						<p className="mt-3 text-xs">
							{autor?.nome ?? 'Autor não disponível'} ·{' '}
							{formatarDataHora(atividade.arquivamento.em)}
						</p>
					</section>
				)}

				{!capacidades.editar && !capacidades.arquivar && (
					<p className="mt-6 rounded-md border border-state-info bg-state-info-bg px-4 py-3 text-sm text-state-info">
						Seu perfil pode consultar esta atividade, mas não editar
						nem arquivar.
					</p>
				)}

				<p className="mt-6 border-t border-hairline-soft pt-3 text-xs text-mute">
					Criada em {formatarDataHora(atividade.criadaEm)} · última
					atualização em {formatarDataHora(atividade.atualizadaEm)}
				</p>
			</div>

			<footer className="flex shrink-0 flex-col-reverse gap-2 border-t border-hairline px-5 py-4 sm:flex-row sm:justify-end md:px-7">
				<button
					type="button"
					onClick={onClose}
					className="inline-flex min-h-11 items-center justify-center rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft"
				>
					Fechar
				</button>
				{podeArquivar && (
					<button
						type="button"
						onClick={onArquivar}
						className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft"
					>
						<Archive size={16} aria-hidden="true" /> Arquivar
					</button>
				)}
				{podeEditar && (
					<button
						type="button"
						onClick={onEditar}
						className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md bg-red px-4 text-sm font-semibold text-white hover:bg-red-pressed"
					>
						<Pencil size={16} aria-hidden="true" /> Editar
					</button>
				)}
			</footer>
		</dialog>
	)
}
