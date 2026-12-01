import { useEffect, useRef, useState } from 'react'
import {
	ArrowRight,
	Check,
	History,
	LoaderCircle,
	Lock,
	Pause,
	Play,
	Undo2,
	X,
} from 'lucide-react'
import {
	formatarData,
	formatarDataHora,
} from '../../../../services/atividades/datas'
import {
	ehErroConflito,
	ehErroPermissao,
	ehErroValidacao,
} from '../../../../services/atividades/erros'
import { transicoesDisponiveis } from '../../../../services/atividades/regras'
import { quadroService } from '../../../../services/atividades/quadro'
import {
	ROTULOS_ESTADO,
	type AtividadeNoQuadro,
	type EstadoAtividade,
	type Indicacao,
	type OpcoesQuadro,
	type RegistroAndamento,
	type ResultadoAlocacao,
} from '../../../../services/atividades/tipos'
import { ReabrirAtividadeDialog } from './ReabrirAtividadeDialog'
import { IndicacoesDoAssunto } from '../indicacoes/IndicacoesDoAssunto'
import { indicacoesDaAtividade } from '../indicacoes/utils'
import { classeEstado } from './utils'

function rotuloResultado(resultado: ResultadoAlocacao): string {
	return resultado === 'concluida' ? 'Concluída' : 'Não concluída'
}

function mensagemTransicao(error: unknown): string {
	if (ehErroPermissao(error))
		return `Permissão insuficiente: ${error.message}`
	if (ehErroConflito(error)) return `Conflito: ${error.message}`
	if (ehErroValidacao(error)) return error.message
	return error instanceof Error
		? error.message
		: 'Não foi possível atualizar o andamento.'
}

function IconeTransicao({ rotulo }: { rotulo: string }) {
	if (rotulo === 'Pausar') return <Pause size={16} aria-hidden="true" />
	if (rotulo === 'Concluir') return <Check size={16} aria-hidden="true" />
	if (rotulo === 'Reabrir') return <Undo2 size={16} aria-hidden="true" />
	return <Play size={16} aria-hidden="true" />
}

function EntradaHistorico({ registro }: { registro: RegistroAndamento }) {
	const encerramento = registro.contexto === 'encerramento-sprint'

	return (
		<li
			className={`rounded-md border p-3 ${
				encerramento
					? 'border-state-warning bg-state-warning-bg'
					: 'border-hairline bg-surface-soft'
			}`}
		>
			<div className="flex flex-wrap items-center gap-x-2 gap-y-1 text-xs">
				<span
					className={`font-semibold ${
						encerramento ? 'text-state-warning' : 'text-ink'
					}`}
				>
					{formatarDataHora(registro.em)}
				</span>
				<span
					className={
						encerramento ? 'text-state-warning' : 'text-mute'
					}
				>
					{registro.autorNome || 'Autor não disponível'}
				</span>
				{encerramento && (
					<span className="rounded-full border border-state-warning bg-surface-card px-2 py-0.5 text-[11px] font-semibold text-state-warning">
						Encerramento da Sprint
					</span>
				)}
			</div>
			{encerramento ? (
				<p className="mt-2 break-words text-sm text-state-warning">
					Estado preservado:{' '}
					<span className="font-semibold">
						{ROTULOS_ESTADO[registro.para]}
					</span>
					{registro.resultado && (
						<>
							{' · '}Resultado:{' '}
							<span className="font-semibold">
								{rotuloResultado(registro.resultado)}
							</span>
						</>
					)}
				</p>
			) : (
				<p className="mt-2 flex flex-wrap items-center gap-1.5 text-sm text-body">
					<span>
						{registro.de
							? ROTULOS_ESTADO[registro.de]
							: 'Sem estado anterior'}
					</span>
					<ArrowRight
						size={14}
						className="text-mute"
						aria-hidden="true"
					/>
					<span className="font-semibold text-ink">
						{ROTULOS_ESTADO[registro.para]}
					</span>
				</p>
			)}
			{registro.motivo && (
				<p className="mt-2 whitespace-pre-wrap break-words text-sm text-body">
					{registro.motivo}
				</p>
			)}
		</li>
	)
}

export function DetalheAndamento({
	atividade,
	opcoes,
	indicacoes = [],
	onClose,
	onAtualizada,
}: {
	atividade: AtividadeNoQuadro
	opcoes: OpcoesQuadro
	indicacoes?: readonly Indicacao[]
	onClose: () => void
	onAtualizada: (atividade: AtividadeNoQuadro) => void
}) {
	const painelRef = useRef<HTMLDialogElement>(null)
	const tituloRef = useRef<HTMLHeadingElement>(null)
	const [executando, setExecutando] = useState<EstadoAtividade | null>(null)
	const [falha, setFalha] = useState<string | null>(null)
	const [reabrindo, setReabrindo] = useState(false)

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

	const sprintEncerrada = atividade.sprint?.situacao === 'encerrada'
	// Guarda defensiva: uma Sprint encerrada nunca oferece transição, mesmo que
	// a capacidade recebida contradiga o resultado gravado no encerramento.
	const transicoes = sprintEncerrada
		? []
		: transicoesDisponiveis(atividade.estado, atividade.capacidades)
	const mudando = executando !== null
	const nomeSubsistema = (id: string) =>
		opcoes.consulta.subsistemas.find((item) => item.id === id)?.nome ?? id
	const historico = [...atividade.historico].sort((a, b) =>
		b.em.localeCompare(a.em),
	)

	async function executar(para: EstadoAtividade) {
		if (mudando) return
		setExecutando(para)
		setFalha(null)
		try {
			const atualizada = await quadroService.transicionar(
				atividade.id,
				para,
			)
			onAtualizada(atualizada)
			window.requestAnimationFrame(() =>
				tituloRef.current?.focus({ preventScroll: true }),
			)
		} catch (error) {
			setFalha(mensagemTransicao(error))
		} finally {
			setExecutando(null)
		}
	}

	function aoReabrir(atualizada: AtividadeNoQuadro) {
		setReabrindo(false)
		onAtualizada(atualizada)
		window.requestAnimationFrame(() =>
			tituloRef.current?.focus({ preventScroll: true }),
		)
	}

	return (
		<dialog
			ref={painelRef}
			aria-labelledby="detalhe-quadro-titulo"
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
						ref={tituloRef}
						id="detalhe-quadro-titulo"
						tabIndex={-1}
						className="mt-1 break-words text-lg font-bold text-ink"
					>
						{atividade.titulo}
					</h2>
					<div className="mt-2 flex flex-wrap gap-2">
						<span
							className={`inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ${classeEstado(atividade.estado)}`}
						>
							{ROTULOS_ESTADO[atividade.estado]}
						</span>
						{atividade.subsistemaIds.length > 1 && (
							<span className="inline-flex rounded-full bg-state-info-bg px-2.5 py-1 text-xs font-semibold text-state-info">
								Compartilhada
							</span>
						)}
						{sprintEncerrada && (
							<span className="inline-flex rounded-full bg-state-warning-bg px-2.5 py-1 text-xs font-semibold text-state-warning">
								Sprint encerrada
							</span>
						)}
					</div>
				</div>
				<button
					type="button"
					onClick={onClose}
					aria-label="Fechar detalhes da atividade"
					className="inline-flex size-11 shrink-0 items-center justify-center rounded-md text-mute hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
				>
					<X size={19} aria-hidden="true" />
				</button>
			</header>

			<div className="min-h-0 flex-1 overflow-y-auto px-5 py-6 md:px-7">
				{atividade.descricao && (
					<section aria-labelledby="detalhe-quadro-descricao">
						<h3
							id="detalhe-quadro-descricao"
							className="text-xs font-semibold uppercase tracking-wide text-mute"
						>
							Descrição
						</h3>
						<p className="mt-2 whitespace-pre-wrap break-words text-sm leading-relaxed text-body">
							{atividade.descricao}
						</p>
					</section>
				)}

				<section
					aria-labelledby="detalhe-quadro-planejamento"
					className={atividade.descricao ? 'mt-6' : ''}
				>
					<h3
						id="detalhe-quadro-planejamento"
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
						{atividade.sprint && (
							<div className="rounded-md border border-hairline bg-surface-soft p-3 sm:col-span-2">
								<dt className="text-xs text-mute">Sprint</dt>
								<dd className="mt-1 text-sm font-semibold text-ink">
									{atividade.sprint.nome}
								</dd>
							</div>
						)}
					</dl>
				</section>

				{/* O sinal aparece logo depois do prazo e do estado que o geraram. */}
				<IndicacoesDoAssunto
					indicacoes={indicacoesDaAtividade(indicacoes, atividade.id)}
					tituloId="detalhe-quadro-indicacoes"
				/>

				<section
					aria-labelledby="detalhe-quadro-subsistemas"
					className="mt-6"
				>
					<h3
						id="detalhe-quadro-subsistemas"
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
					aria-labelledby="detalhe-quadro-responsaveis"
					className="mt-6"
				>
					<h3
						id="detalhe-quadro-responsaveis"
						className="text-xs font-semibold uppercase tracking-wide text-mute"
					>
						Responsáveis
					</h3>
					{atividade.responsaveis.length === 0 ? (
						<p className="mt-2 text-sm text-mute">
							Sem responsável definido.
						</p>
					) : (
						<ul className="mt-2 space-y-2">
							{atividade.responsaveis.map((pessoa) => {
								const externo =
									pessoa.subsistemaId !== null &&
									!atividade.subsistemaIds.includes(
										pessoa.subsistemaId,
									)
								return (
									<li
										key={pessoa.id}
										className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-hairline bg-surface-soft px-3 py-2"
									>
										<span className="text-sm text-ink">
											{pessoa.nome}
											{pessoa.ativo ? null : (
												<span className="ml-2 rounded-full bg-state-warning-bg px-2 py-0.5 text-[11px] font-semibold text-state-warning">
													Inativo
												</span>
											)}
										</span>
										<span className="text-xs text-mute">
											{pessoa.subsistemaId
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

				{sprintEncerrada && (
					<p className="mt-6 flex items-start gap-3 rounded-md border border-state-warning bg-state-warning-bg px-4 py-3 text-sm text-state-warning">
						<Lock
							size={18}
							className="mt-0.5 shrink-0"
							aria-hidden="true"
						/>
						<span>
							Esta atividade pertence a uma Sprint encerrada. O
							resultado gravado no encerramento é somente leitura
							e não pode ser alterado pelo Quadro.
						</span>
					</p>
				)}

				{!sprintEncerrada && transicoes.length === 0 && (
					<p className="mt-6 rounded-md border border-state-info bg-state-info-bg px-4 py-3 text-sm text-state-info">
						Seu perfil pode consultar esta atividade, mas não pode
						alterar o andamento atual.
					</p>
				)}

				<section
					aria-labelledby="detalhe-quadro-historico"
					className="mt-6"
				>
					<h3
						id="detalhe-quadro-historico"
						className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-mute"
					>
						<History size={14} aria-hidden="true" />
						Histórico de andamento
					</h3>
					{historico.length === 0 ? (
						<p className="mt-2 text-sm text-mute">
							Nenhum registro de andamento.
						</p>
					) : (
						<ol className="mt-3 space-y-2">
							{historico.map((registro) => (
								<EntradaHistorico
									key={registro.id}
									registro={registro}
								/>
							))}
						</ol>
					)}
				</section>

				<p className="mt-6 border-t border-hairline-soft pt-3 text-xs text-mute">
					Criada em {formatarDataHora(atividade.criadaEm)} · última
					atualização em {formatarDataHora(atividade.atualizadaEm)}
				</p>
			</div>

			<footer className="shrink-0 border-t border-hairline px-5 py-4 md:px-7">
				{falha && (
					<p
						role="alert"
						className="mb-3 rounded-md border border-state-error bg-state-error-bg px-3 py-2 text-sm text-state-error"
					>
						{falha}
					</p>
				)}
				<div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
					<button
						type="button"
						onClick={onClose}
						className="inline-flex min-h-11 items-center justify-center rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
					>
						Fechar
					</button>
					{transicoes.map((transicao) => {
						const destaque =
							!transicao.exigeMotivo &&
							(transicao.para === 'concluida' ||
								transicao.rotulo === 'Iniciar' ||
								transicao.rotulo === 'Retomar')
						const base =
							'inline-flex min-h-11 items-center justify-center gap-2 rounded-md px-4 text-sm font-semibold focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red disabled:cursor-not-allowed disabled:opacity-50'
						const chave = `${transicao.para}-${transicao.rotulo}`

						if (transicao.exigeMotivo) {
							return (
								<button
									key={chave}
									type="button"
									onClick={() => setReabrindo(true)}
									disabled={mudando}
									className={`${base} border border-hairline bg-canvas text-ink hover:bg-surface-soft`}
								>
									<IconeTransicao rotulo={transicao.rotulo} />
									{transicao.rotulo}
								</button>
							)
						}

						return (
							<button
								key={chave}
								type="button"
								onClick={() => void executar(transicao.para)}
								disabled={mudando}
								className={`${base} ${
									destaque
										? 'bg-red text-white hover:bg-red-pressed'
										: 'border border-hairline bg-canvas text-ink hover:bg-surface-soft'
								}`}
							>
								{executando === transicao.para ? (
									<LoaderCircle
										size={16}
										className="animate-spin"
										aria-hidden="true"
									/>
								) : (
									<IconeTransicao rotulo={transicao.rotulo} />
								)}
								{transicao.rotulo}
							</button>
						)
					})}
				</div>
			</footer>

			{reabrindo && (
				<ReabrirAtividadeDialog
					atividade={atividade}
					onClose={() => setReabrindo(false)}
					onReaberta={aoReabrir}
				/>
			)}
		</dialog>
	)
}
