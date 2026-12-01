import { useEffect, useRef, useState, type FormEvent } from 'react'
import { LoaderCircle, RotateCcw, Save, X } from 'lucide-react'
import { toast } from 'sonner'
import { backlogService } from '../../../services/atividades/backlog'
import {
	ehErroConflito,
	ehErroPermissao,
	ehErroValidacao,
} from '../../../services/atividades/erros'
import {
	TITULO_MAXIMO,
	DESCRICAO_MAXIMA,
	validarAtividade,
} from '../../../services/atividades/regras'
import {
	ESTIMATIVAS,
	PRIORIDADES,
	type Atividade,
	type ErrosAtividade,
	type EscopoOpcoes,
	type Estimativa,
	type NovaAtividade,
	type OpcoesBacklog,
	type Prioridade,
} from '../../../services/atividades/tipos'

const controle =
	'w-full rounded-md border border-hairline bg-canvas px-3 py-2 text-sm text-ink aria-invalid:border-state-error dark:[color-scheme:dark]'

function ErroCampo({ id, mensagem }: { id: string; mensagem?: string }) {
	if (!mensagem) return null
	return (
		<p id={id} className="mt-1 text-xs text-state-error">
			{mensagem}
		</p>
	)
}

export function FormularioAtividade({
	opcoes,
	atividade,
	onClose,
	onSalvo,
}: {
	opcoes: OpcoesBacklog
	atividade?: Atividade
	onClose: () => void
	onSalvo: (atividade: Atividade) => void
}) {
	const dialogRef = useRef<HTMLDialogElement>(null)
	const tituloRef = useRef<HTMLInputElement>(null)
	const primeiroSubsistemaRef = useRef<HTMLInputElement>(null)
	const primeiroResponsavelRef = useRef<HTMLInputElement>(null)
	const [titulo, setTitulo] = useState(atividade?.titulo ?? '')
	const [descricao, setDescricao] = useState(atividade?.descricao ?? '')
	const [subsistemaIds, setSubsistemaIds] = useState<string[]>(
		atividade?.subsistemaIds ?? [],
	)
	const [responsavelIds, setResponsavelIds] = useState<string[]>(
		atividade?.responsaveis.map((item) => item.id) ?? [],
	)
	const [prazo, setPrazo] = useState(atividade?.prazo ?? '')
	const [prioridade, setPrioridade] = useState<Prioridade>(
		atividade?.prioridade ?? 'MEDIA',
	)
	const [estimativa, setEstimativa] = useState(
		atividade?.estimativa ? String(atividade.estimativa) : '',
	)
	const [erros, setErros] = useState<ErrosAtividade>({})
	const [falha, setFalha] = useState<string | null>(null)
	const [salvando, setSalvando] = useState(false)
	const [escopoEdicao, setEscopoEdicao] = useState<EscopoOpcoes | null>(null)
	const [erroEscopo, setErroEscopo] = useState<string | null>(null)
	const [tentativaEscopo, setTentativaEscopo] = useState(0)

	const escopo: EscopoOpcoes | null = atividade
		? escopoEdicao
		: (opcoes.criacao ?? null)

	useEffect(() => {
		if (!atividade) return
		let ativo = true
		setEscopoEdicao(null)
		setErroEscopo(null)
		backlogService
			.opcoesEdicao(atividade.id)
			.then((escopo) => {
				if (ativo) setEscopoEdicao(escopo)
			})
			.catch((error: unknown) => {
				if (ativo)
					setErroEscopo(
						error instanceof Error
							? error.message
							: 'Não foi possível carregar os responsáveis disponíveis.',
					)
			})
		return () => {
			ativo = false
		}
	}, [atividade?.id, tentativaEscopo])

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
		if (salvando) return
		focarPrimeiroErro(erros)
	}, [erros, salvando])

	function alternar(lista: string[], valor: string): string[] {
		return lista.includes(valor)
			? lista.filter((item) => item !== valor)
			: [...lista, valor]
	}

	function nomeSubsistema(subsistemaId: string | null): string {
		if (!subsistemaId) return 'Sem subsistema'
		return (
			escopo?.subsistemas.find((item) => item.id === subsistemaId)
				?.nome ??
			opcoes.consulta.subsistemas.find((item) => item.id === subsistemaId)
				?.nome ??
			'Sem subsistema'
		)
	}

	function focarPrimeiroErro(campos: ErrosAtividade) {
		if (campos.titulo) tituloRef.current?.focus()
		else if (campos.subsistemaIds) primeiroSubsistemaRef.current?.focus()
		else if (campos.responsavelIds) primeiroResponsavelRef.current?.focus()
	}

	const subsistemasDisponiveis = escopo?.subsistemas ?? []
	const responsaveisDisponiveis = escopo?.responsaveis ?? []

	async function enviar(event: FormEvent<HTMLFormElement>) {
		event.preventDefault()
		if (salvando || !escopo) return
		const entrada: NovaAtividade = {
			titulo,
			descricao: descricao.trim() || null,
			subsistemaIds,
			responsavelIds,
			prazo: prazo || null,
			prioridade,
			estimativa:
				estimativa === '' ? null : (Number(estimativa) as Estimativa),
		}
		const contexto = {
			subsistemaIds: new Set(escopo.subsistemas.map((item) => item.id)),
			responsavelIds: new Set(escopo.responsaveis.map((item) => item.id)),
		}
		const locais = validarAtividade(entrada, contexto)
		if (Object.keys(locais).length) {
			setErros(locais)
			setFalha('Confira os campos indicados.')
			toast.error('Confira os campos indicados.', {
				toasterId: 'atividades-backlog',
			})
			return
		}
		setSalvando(true)
		setErros({})
		setFalha(null)
		try {
			const salva = atividade
				? await backlogService.editar(atividade.id, entrada)
				: await backlogService.criar(entrada)
			toast.success(
				atividade
					? 'Atividade atualizada.'
					: 'Atividade cadastrada no backlog.',
				{ toasterId: 'atividades-backlog' },
			)
			onSalvo(salva)
		} catch (error) {
			if (ehErroValidacao(error)) {
				setErros(error.campos)
				setFalha(error.message)
			} else if (ehErroPermissao(error)) {
				setFalha(`Permissão insuficiente: ${error.message}`)
			} else if (ehErroConflito(error)) {
				setFalha(`Conflito: ${error.message}`)
			} else {
				setFalha(
					error instanceof Error
						? error.message
						: 'Não foi possível salvar a atividade.',
				)
			}
		} finally {
			setSalvando(false)
		}
	}

	function fechar() {
		if (salvando) return
		onClose()
	}

	return (
		<dialog
			ref={dialogRef}
			aria-labelledby="formulario-atividade-titulo"
			onCancel={(event) => {
				event.preventDefault()
				fechar()
			}}
			onClick={(event) => {
				if (event.target === event.currentTarget) fechar()
			}}
			className="fixed inset-0 m-auto max-h-dvh w-full max-w-none overflow-y-auto border border-hairline bg-surface-card p-0 text-ink backdrop:bg-black/60 sm:max-h-[calc(100dvh-2rem)] sm:max-w-[680px] sm:rounded-lg"
		>
			<header className="relative border-b border-hairline px-4 py-5 sm:px-7">
				<h2
					id="formulario-atividade-titulo"
					className="pr-12 text-xl font-bold"
				>
					{atividade ? 'Editar atividade' : 'Nova atividade'}
				</h2>
				<p className="mt-1 pr-8 text-sm text-mute">
					Prazo, estimativa e responsáveis são opcionais no Backlog.
				</p>
				<button
					type="button"
					onClick={fechar}
					disabled={salvando}
					aria-label="Fechar formulário"
					className="absolute right-3 top-3 inline-flex size-11 items-center justify-center rounded-md text-mute hover:bg-surface-raised disabled:opacity-50"
				>
					<X size={20} aria-hidden="true" />
				</button>
			</header>

			<form onSubmit={enviar} noValidate>
				<fieldset
					disabled={salvando}
					className="space-y-5 px-4 py-6 sm:px-7"
				>
					<div>
						<label
							htmlFor="atividade-titulo"
							className="mb-1.5 block text-xs font-medium text-body"
						>
							Título
						</label>
						<input
							id="atividade-titulo"
							name="titulo"
							ref={tituloRef}
							value={titulo}
							onChange={(event) => setTitulo(event.target.value)}
							maxLength={TITULO_MAXIMO}
							required
							aria-invalid={!!erros.titulo}
							aria-describedby={
								erros.titulo
									? 'atividade-titulo-erro'
									: undefined
							}
							className={controle}
						/>
						<ErroCampo
							id="atividade-titulo-erro"
							mensagem={erros.titulo}
						/>
					</div>

					<div>
						<label
							htmlFor="atividade-descricao"
							className="mb-1.5 block text-xs font-medium text-body"
						>
							Descrição{' '}
							<span className="font-normal text-mute">
								(opcional)
							</span>
						</label>
						<textarea
							id="atividade-descricao"
							name="descricao"
							value={descricao}
							onChange={(event) =>
								setDescricao(event.target.value)
							}
							rows={3}
							maxLength={DESCRICAO_MAXIMA}
							aria-invalid={!!erros.descricao}
							aria-describedby={
								erros.descricao
									? 'atividade-descricao-erro'
									: undefined
							}
							className={controle}
						/>
						<ErroCampo
							id="atividade-descricao-erro"
							mensagem={erros.descricao}
						/>
					</div>

					{escopo ? (
						<>
							<fieldset
								aria-describedby={
									erros.subsistemaIds
										? 'atividade-subsistemas-erro'
										: undefined
								}
							>
								<legend className="mb-1.5 block text-xs font-medium text-body">
									Subsistemas
								</legend>
								<p className="mb-2 text-xs text-mute">
									Selecione ao menos um. Atividades com mais
									de um subsistema são compartilhadas e
									administradas por Capitão ou Gestor.
								</p>
								<div className="max-h-52 space-y-1 overflow-y-auto rounded-md border border-hairline bg-canvas p-2">
									{subsistemasDisponiveis.map(
										(subsistema, indice) => (
											<label
												key={subsistema.id}
												className="flex min-h-11 cursor-pointer items-center gap-3 rounded-md px-2 text-sm text-body hover:bg-surface-soft"
											>
												<input
													type="checkbox"
													ref={
														indice === 0
															? primeiroSubsistemaRef
															: undefined
													}
													checked={subsistemaIds.includes(
														subsistema.id,
													)}
													onChange={() =>
														setSubsistemaIds(
															(atual) =>
																alternar(
																	atual,
																	subsistema.id,
																),
														)
													}
													className="size-4 accent-red"
												/>
												{subsistema.nome}
											</label>
										),
									)}
								</div>
								<ErroCampo
									id="atividade-subsistemas-erro"
									mensagem={erros.subsistemaIds}
								/>
							</fieldset>

							<fieldset
								aria-describedby={
									erros.responsavelIds
										? 'atividade-responsaveis-erro'
										: undefined
								}
							>
								<legend className="mb-1.5 block text-xs font-medium text-body">
									Responsáveis{' '}
									<span className="font-normal text-mute">
										(opcional)
									</span>
								</legend>
								<p className="mb-2 text-xs text-mute">
									É permitido indicar pessoas de outros
									subsistemas.
								</p>
								<div className="max-h-52 space-y-1 overflow-y-auto rounded-md border border-hairline bg-canvas p-2">
									{responsaveisDisponiveis.map(
										(responsavel, indice) => (
											<label
												key={responsavel.id}
												className="flex min-h-11 cursor-pointer items-center gap-3 rounded-md px-2 text-sm text-body hover:bg-surface-soft"
											>
												<input
													type="checkbox"
													ref={
														indice === 0
															? primeiroResponsavelRef
															: undefined
													}
													checked={responsavelIds.includes(
														responsavel.id,
													)}
													onChange={() =>
														setResponsavelIds(
															(atual) =>
																alternar(
																	atual,
																	responsavel.id,
																),
														)
													}
													className="size-4 accent-red"
												/>
												<span className="min-w-0 flex-1">
													{responsavel.nome}
													{responsavel.ativo ? null : (
														<span className="ml-2 rounded-full bg-state-warning-bg px-2 py-0.5 text-[11px] font-semibold text-state-warning">
															Inativo
														</span>
													)}
												</span>
												<span className="text-xs text-mute">
													{nomeSubsistema(
														responsavel.subsistemaId,
													)}
												</span>
											</label>
										),
									)}
								</div>
								<ErroCampo
									id="atividade-responsaveis-erro"
									mensagem={erros.responsavelIds}
								/>
							</fieldset>
						</>
					) : erroEscopo ? (
						<div
							role="alert"
							className="rounded-md border border-state-error bg-state-error-bg p-4"
						>
							<p className="text-sm text-state-error">
								{erroEscopo}
							</p>
							<button
								type="button"
								onClick={() =>
									setTentativaEscopo((atual) => atual + 1)
								}
								className="mt-3 inline-flex min-h-11 items-center gap-2 rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft"
							>
								<RotateCcw size={16} aria-hidden="true" />{' '}
								Tentar novamente
							</button>
						</div>
					) : (
						<div
							role="status"
							className="rounded-md border border-hairline bg-canvas p-6 text-center text-sm text-mute"
						>
							<LoaderCircle
								size={20}
								className="mx-auto mb-2 animate-spin motion-reduce:animate-none"
								aria-hidden="true"
							/>
							Carregando opções...
						</div>
					)}

					<div className="grid gap-4 sm:grid-cols-2">
						<div>
							<label
								htmlFor="atividade-prioridade"
								className="mb-1.5 block text-xs font-medium text-body"
							>
								Prioridade
							</label>
							<select
								id="atividade-prioridade"
								name="prioridade"
								value={prioridade}
								onChange={(event) =>
									setPrioridade(
										event.target.value as Prioridade,
									)
								}
								aria-invalid={!!erros.prioridade}
								aria-describedby={
									erros.prioridade
										? 'atividade-prioridade-erro'
										: undefined
								}
								className={controle}
							>
								{PRIORIDADES.map((valor) => (
									<option key={valor} value={valor}>
										{
											{
												BAIXA: 'Baixa',
												MEDIA: 'Média',
												ALTA: 'Alta',
												URGENTE: 'Urgente',
											}[valor]
										}
									</option>
								))}
							</select>
							<ErroCampo
								id="atividade-prioridade-erro"
								mensagem={erros.prioridade}
							/>
						</div>
						<div>
							<label
								htmlFor="atividade-prazo"
								className="mb-1.5 block text-xs font-medium text-body"
							>
								Prazo{' '}
								<span className="font-normal text-mute">
									(opcional)
								</span>
							</label>
							<input
								id="atividade-prazo"
								name="prazo"
								type="date"
								value={prazo}
								onChange={(event) =>
									setPrazo(event.target.value)
								}
								aria-invalid={!!erros.prazo}
								aria-describedby={
									erros.prazo
										? 'atividade-prazo-erro'
										: undefined
								}
								className={`${controle} min-h-11`}
							/>
							<ErroCampo
								id="atividade-prazo-erro"
								mensagem={erros.prazo}
							/>
						</div>
						<div>
							<label
								htmlFor="atividade-estimativa"
								className="mb-1.5 block text-xs font-medium text-body"
							>
								Estimativa{' '}
								<span className="font-normal text-mute">
									(opcional)
								</span>
							</label>
							<select
								id="atividade-estimativa"
								name="estimativa"
								value={estimativa}
								onChange={(event) =>
									setEstimativa(event.target.value)
								}
								aria-invalid={!!erros.estimativa}
								aria-describedby={
									erros.estimativa
										? 'atividade-estimativa-erro'
										: 'atividade-estimativa-ajuda'
								}
								className={controle}
							>
								<option value="">Sem estimativa</option>
								{ESTIMATIVAS.map((valor) => (
									<option key={valor} value={valor}>
										{valor} pontos
									</option>
								))}
							</select>
							<p
								id="atividade-estimativa-ajuda"
								className="mt-1 text-xs text-mute"
							>
								Valores aceitos: 1, 2, 3, 5, 8, 13 ou 21.
							</p>
							<ErroCampo
								id="atividade-estimativa-erro"
								mensagem={erros.estimativa}
							/>
						</div>
					</div>

					{falha && (
						<p role="alert" className="text-sm text-state-error">
							{falha}
						</p>
					)}
				</fieldset>

				<footer className="flex flex-col-reverse gap-2 border-t border-hairline px-4 py-5 sm:flex-row sm:justify-end sm:px-7">
					<button
						type="button"
						onClick={fechar}
						disabled={salvando}
						className="inline-flex min-h-11 items-center justify-center rounded-md border border-hairline bg-canvas px-4 text-sm font-semibold text-ink hover:bg-surface-soft disabled:opacity-50"
					>
						Cancelar
					</button>
					<button
						type="submit"
						disabled={salvando || !escopo}
						className="inline-flex min-h-11 items-center justify-center gap-2 rounded-md bg-red px-4 text-sm font-semibold text-white hover:bg-red-pressed disabled:cursor-not-allowed disabled:opacity-50"
					>
						{salvando ? (
							<LoaderCircle
								size={16}
								className="animate-spin"
								aria-hidden="true"
							/>
						) : (
							<Save size={16} aria-hidden="true" />
						)}
						{atividade
							? 'Salvar alterações'
							: 'Cadastrar atividade'}
					</button>
				</footer>
			</form>
		</dialog>
	)
}
