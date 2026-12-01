import { useEffect, useRef, useState } from 'react'
import {
	ArrowRight,
	CheckCircle2,
	Clock,
	LoaderCircle,
	RotateCcw,
	Undo2,
	X,
	XCircle,
} from 'lucide-react'
import {
	formatarData,
	formatarDataHora,
} from '../../../../services/atividades/datas'
import { sprintsService } from '../../../../services/atividades/sprints'
import {
	ROTULOS_ESTADO,
	type DestinoPendencia,
	type ItemResultadoSprint,
	type OpcaoSprint,
	type PassagemAlocacao,
	type ResultadoSprint,
	type Sprint,
} from '../../../../services/atividades/tipos'
import { classeEstado } from '../quadro/utils'
import {
	classeResultadoHistorico,
	classeSituacaoSprint,
	descreverDestino,
	resultadoHistorico,
	rotuloResultadoHistorico,
	rotuloSituacaoSprint,
	type ResultadoHistorico,
} from './utils'

function IconeResultado({ resultado }: { resultado: ResultadoHistorico }) {
	switch (resultado) {
		case 'concluida':
			return <CheckCircle2 size={14} aria-hidden="true" />
		case 'nao-concluida':
			return <XCircle size={14} aria-hidden="true" />
		case 'retirada':
			return <Undo2 size={14} aria-hidden="true" />
		default:
			return <Clock size={14} aria-hidden="true" />
	}
}

function rotuloEstadoNaPassagem(passagem: PassagemAlocacao): string {
	const prazo = passagem.prazo ? formatarData(passagem.prazo) : 'sem prazo'
	return `Estado no momento: ${ROTULOS_ESTADO[passagem.estadoNoMomento]} · Prazo preservado: ${prazo}`
}

/**
 * Destino de uma passagem. A passagem não carrega o destino no contrato, então
 * ele é derivado: a próxima passagem é a Sprint de destino; a última usa o
 * destino final do item ou, quando a Alocação ainda está aberta, a própria
 * Sprint do resultado.
 */
function destinoDaPassagem(
	item: ItemResultadoSprint,
	indice: number,
	sprintId: string,
): DestinoPendencia | null {
	const proxima = item.passagens[indice + 1]
	if (proxima) return { tipo: 'sprint', sprintId: proxima.sprintId }
	if (item.destino) return item.destino
	if (item.resultado === null) return { tipo: 'sprint', sprintId }
	return null
}

function CartaoItemResultado({
	item,
	sprintId,
	sprints,
}: {
	item: ItemResultadoSprint
	sprintId: string
	sprints: OpcaoSprint[]
}) {
	const historico = resultadoHistorico(item)

	return (
		<li className="min-w-0 rounded-lg border border-hairline bg-surface-card p-4">
			<h3 className="break-words text-sm font-semibold text-ink">
				{item.titulo}
			</h3>

			<div className="mt-3 grid grid-cols-1 gap-3 sm:grid-cols-2">
				<div className="min-w-0 rounded-md border border-hairline bg-canvas p-3">
					<p className="text-[11px] font-semibold uppercase tracking-wide text-mute">
						Estado atual · trabalho de hoje
					</p>
					<span
						className={`mt-2 inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ${classeEstado(item.estadoAtual)}`}
					>
						{ROTULOS_ESTADO[item.estadoAtual]}
					</span>
					<p className="mt-2 text-xs text-mute">
						Pode mudar no Quadro e não altera o resultado gravado.
					</p>
				</div>
				<div
					className={`min-w-0 rounded-md border p-3 ${classeResultadoHistorico(historico)}`}
				>
					<p className="text-[11px] font-semibold uppercase tracking-wide">
						Resultado histórico · no fechamento
					</p>
					<span className="mt-2 inline-flex items-center gap-1.5 rounded-full bg-surface-card px-2.5 py-1 text-xs font-semibold">
						<IconeResultado resultado={historico} />
						{rotuloResultadoHistorico(historico)}
					</span>
					{historico === 'em-aberto' && (
						<p className="mt-2 text-xs">
							Aguardando o encerramento da Sprint.
						</p>
					)}
				</div>
			</div>

			<dl className="mt-3 grid grid-cols-1 gap-2 text-sm sm:grid-cols-2">
				<div className="min-w-0">
					<dt className="text-xs text-mute">Prazo preservado</dt>
					<dd className="break-words font-semibold text-ink">
						{item.prazo ? formatarData(item.prazo) : 'Sem prazo'}
					</dd>
				</div>
				{item.destino && (
					<div className="min-w-0">
						<dt className="text-xs text-mute">Destino</dt>
						<dd className="break-words font-semibold text-ink">
							{descreverDestino(item.destino, sprints)}
						</dd>
					</div>
				)}
			</dl>

			{item.retirada && (
				<p className="mt-3 break-words rounded-md border border-state-warning bg-state-warning-bg px-3 py-2 text-xs text-state-warning">
					Retirada por {item.retirada.autorNome} em{' '}
					{formatarDataHora(item.retirada.em)}. Motivo:{' '}
					{item.retirada.motivo}
				</p>
			)}

			<section
				aria-label={`Linha do tempo de ${item.titulo}`}
				className="mt-4 border-t border-hairline-soft pt-3"
			>
				<h4 className="text-[11px] font-semibold uppercase tracking-wide text-mute">
					Linha do tempo
				</h4>
				{item.passagens.length === 0 ? (
					<p className="mt-1 text-xs text-mute">
						Sem passagens anteriores registradas.
					</p>
				) : (
					<ol className="mt-3 space-y-3 border-l border-hairline-soft pl-4">
						{item.passagens.map((passagem, indice) => (
							<li
								key={`${passagem.sprintId}-${passagem.em}-${indice}`}
								className="relative min-w-0"
							>
								<span
									className="absolute -left-[21px] top-1.5 size-2 rounded-full bg-ash"
									aria-hidden="true"
								/>
								<p className="flex min-w-0 flex-wrap items-baseline gap-x-2 gap-y-1 text-sm text-body">
									<span className="break-words font-semibold text-ink">
										{passagem.sprintNome}
									</span>
									<ArrowRight
										size={14}
										className="shrink-0 text-mute"
										aria-hidden="true"
									/>
									<span className="break-words font-semibold text-ink">
										{descreverDestino(
											destinoDaPassagem(
												item,
												indice,
												sprintId,
											),
											sprints,
										)}
									</span>
								</p>
								<p className="mt-1 break-words text-xs text-body">
									Decidido por{' '}
									{passagem.autorNome ??
										'autor não registrado'}{' '}
									em {formatarDataHora(passagem.em)}.
								</p>
								<p className="mt-0.5 break-words text-xs text-mute">
									{rotuloEstadoNaPassagem(passagem)}
								</p>
								{passagem.motivo && (
									<p className="mt-1 break-words text-xs text-body">
										Motivo: {passagem.motivo}
									</p>
								)}
							</li>
						))}
					</ol>
				)}
			</section>
		</li>
	)
}

export function ResultadoSprintDialog({
	sprint,
	sprints,
	onClose,
}: {
	sprint: Pick<Sprint, 'id' | 'nome' | 'situacao'>
	sprints: OpcaoSprint[]
	onClose: () => void
}) {
	const dialogRef = useRef<HTMLDialogElement>(null)
	const [resultado, setResultado] = useState<ResultadoSprint | null>(null)
	const [erro, setErro] = useState<string | null>(null)
	const [tentativa, setTentativa] = useState(0)

	useEffect(() => {
		const dialog = dialogRef.current!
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

	useEffect(() => {
		let ativo = true
		setResultado(null)
		setErro(null)
		sprintsService
			.obterResultado(sprint.id)
			.then((carregado) => {
				if (ativo) setResultado(carregado)
			})
			.catch((error: unknown) => {
				if (ativo)
					setErro(
						error instanceof Error
							? error.message
							: 'Não foi possível carregar o resultado da Sprint.',
					)
			})
		return () => {
			ativo = false
		}
	}, [sprint.id, tentativa])

	return (
		<dialog
			ref={dialogRef}
			aria-labelledby="resultado-sprint-titulo"
			onCancel={(event) => {
				event.preventDefault()
				onClose()
			}}
			onClick={(event) => {
				if (event.target === event.currentTarget) onClose()
			}}
			className="fixed inset-0 m-auto max-h-dvh w-full max-w-none overflow-y-auto border border-hairline bg-surface-card p-0 text-ink backdrop:bg-black/60 sm:max-h-[calc(100dvh-2rem)] sm:max-w-[720px] sm:rounded-lg"
		>
			<header className="relative border-b border-hairline px-4 py-5 sm:px-7">
				<h2
					id="resultado-sprint-titulo"
					className="pr-12 text-xl font-bold"
				>
					Resultado da sprint
				</h2>
				<div className="mt-1 pr-8">
					<p className="break-words text-sm text-mute">
						{resultado?.sprint.nome ?? sprint.nome}
					</p>
					<span
						className={`mt-2 inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ${classeSituacaoSprint(resultado?.sprint.situacao ?? sprint.situacao)}`}
					>
						{rotuloSituacaoSprint(
							resultado?.sprint.situacao ?? sprint.situacao,
						)}
					</span>
				</div>
				<button
					type="button"
					onClick={onClose}
					aria-label="Fechar resultado da sprint"
					className="absolute right-3 top-3 inline-flex size-11 items-center justify-center rounded-md text-mute hover:bg-surface-raised focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
				>
					<X size={20} aria-hidden="true" />
				</button>
			</header>

			<div className="px-4 py-6 sm:px-7">
				{erro ? (
					<div
						role="alert"
						className="rounded-md border border-state-error bg-state-error-bg p-4"
					>
						<p className="break-words text-sm text-state-error">
							{erro}
						</p>
						<button
							type="button"
							onClick={() => setTentativa((valor) => valor + 1)}
							className="mt-3 inline-flex min-h-11 items-center gap-2 rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
						>
							<RotateCcw size={16} aria-hidden="true" /> Tentar
							novamente
						</button>
					</div>
				) : resultado === null ? (
					<p
						role="status"
						className="flex items-center gap-2 text-sm text-mute"
					>
						<LoaderCircle
							size={16}
							className="animate-spin motion-reduce:animate-none"
							aria-hidden="true"
						/>
						Carregando resultado...
					</p>
				) : (
					<>
						{resultado.sprint.situacao === 'em-andamento' ? (
							<p className="rounded-md border border-state-info bg-state-info-bg px-3 py-2 text-sm text-state-info">
								Resultado parcial: a Sprint ainda está em
								andamento. Os itens sem decisão aparecem como{' '}
								<strong className="font-semibold">
									Em aberto
								</strong>
								.
							</p>
						) : (
							<p className="rounded-md border border-hairline bg-surface-soft px-3 py-2 text-sm text-body">
								O resultado histórico abaixo foi gravado no
								encerramento e não muda com o andamento atual
								das atividades.
							</p>
						)}

						{resultado.itens.length === 0 ? (
							<p
								role="status"
								className="mt-4 rounded-md border border-hairline bg-surface-soft px-3 py-6 text-center text-sm text-mute"
							>
								Nenhuma atividade passou por esta sprint.
							</p>
						) : (
							<ul className="mt-4 space-y-3">
								{resultado.itens.map((item) => (
									<CartaoItemResultado
										key={item.atividadeId}
										item={item}
										sprintId={resultado.sprint.id}
										sprints={sprints}
									/>
								))}
							</ul>
						)}
					</>
				)}
			</div>

			<footer className="border-t border-hairline px-4 py-5 sm:px-7">
				<div className="flex justify-end">
					<button
						type="button"
						onClick={onClose}
						className="inline-flex min-h-11 items-center justify-center rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
					>
						Fechar
					</button>
				</div>
			</footer>
		</dialog>
	)
}
