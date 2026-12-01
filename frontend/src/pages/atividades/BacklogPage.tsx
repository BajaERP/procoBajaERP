import { useEffect, useRef, useState } from 'react'
import { Plus } from 'lucide-react'
import { toast } from 'sonner'
import { useAuth } from '../../contexts/AuthContext'
import { DEMO_MODE } from '../../services/demoMode'
import {
	backlogService,
	registrarAtorBacklog,
} from '../../services/atividades/backlog'
import {
	DEMO_INDICACOES_CHANGED,
	indicacoesService,
} from '../../services/atividades/indicacoes'
import type {
	Atividade,
	CapacidadesBacklogAtividade,
	FiltrosBacklog,
	Indicacao,
	OpcoesBacklog,
} from '../../services/atividades/tipos'
import { BacklogFiltros } from '../../components/pages/atividades/BacklogFiltros'
import { BacklogLista } from '../../components/pages/atividades/BacklogLista'
import {
	BacklogCarregando,
	BacklogErro,
	BacklogSomenteLeitura,
	BacklogVazio,
} from '../../components/pages/atividades/BacklogEstados'
import { DetalheAtividade } from '../../components/pages/atividades/DetalheAtividade'
import { FormularioAtividade } from '../../components/pages/atividades/FormularioAtividade'
import { ArquivarAtividadeDialog } from '../../components/pages/atividades/ArquivarAtividadeDialog'
import { Notifications } from '../../components/shared/Notifications'

type EstadoOpcoes =
	| { status: 'loading' }
	| { status: 'ready'; data: OpcoesBacklog }
	| { status: 'error'; message: string }

type EstadoLista =
	| { status: 'loading' }
	| { status: 'ready'; atividades: Atividade[] }
	| { status: 'error'; message: string }

type Formulario = { modo: 'criar' } | { modo: 'editar'; atividade: Atividade }

const SEM_CAPACIDADES_DA_ATIVIDADE: CapacidadesBacklogAtividade = {
	editar: false,
	arquivar: false,
}

function mensagemErro(error: unknown, padrao: string): string {
	return error instanceof Error ? error.message : padrao
}

export default function BacklogPage() {
	const { user, dataRevision } = useAuth()
	const [opcoesState, setOpcoesState] = useState<EstadoOpcoes>({
		status: 'loading',
	})
	const [listaState, setListaState] = useState<EstadoLista>({
		status: 'loading',
	})
	const [filtros, setFiltros] = useState<FiltrosBacklog>({})
	const [tentativaOpcoes, setTentativaOpcoes] = useState(0)
	const [tentativaLista, setTentativaLista] = useState(0)
	const [revisao, setRevisao] = useState(0)
	const [detalhe, setDetalhe] = useState<Atividade | null>(null)
	const [capacidadesDetalhe, setCapacidadesDetalhe] =
		useState<CapacidadesBacklogAtividade | null>(null)
	const [formulario, setFormulario] = useState<Formulario | null>(null)
	const [arquivando, setArquivando] = useState<Atividade | null>(null)
	const [indicacoes, setIndicacoes] = useState<Indicacao[]>([])
	const [focarTitulo, setFocarTitulo] = useState(false)
	const tituloRef = useRef<HTMLHeadingElement>(null)

	useEffect(() => {
		registrarAtorBacklog(
			user
				? {
						id: user.id,
						perfil: user.role,
						subsistemaId: user.subsistemaId,
					}
				: null,
		)
	}, [user?.id, user?.role, user?.subsistemaId])

	useEffect(() => {
		let ativo = true
		setOpcoesState({ status: 'loading' })
		backlogService
			.opcoes()
			.then((data) => {
				if (ativo) setOpcoesState({ status: 'ready', data })
			})
			.catch((error: unknown) => {
				if (ativo)
					setOpcoesState({
						status: 'error',
						message: mensagemErro(
							error,
							'Não foi possível carregar as opções do backlog.',
						),
					})
			})
		return () => {
			ativo = false
		}
	}, [user?.id, dataRevision, tentativaOpcoes])

	useEffect(() => {
		let ativo = true
		const temporizador = window.setTimeout(() => {
			setListaState({ status: 'loading' })
			backlogService
				.listar(filtros)
				.then((atividades) => {
					if (ativo) setListaState({ status: 'ready', atividades })
				})
				.catch((error: unknown) => {
					if (ativo)
						setListaState({
							status: 'error',
							message: mensagemErro(
								error,
								'Não foi possível carregar o backlog.',
							),
						})
				})
		}, 180)
		return () => {
			ativo = false
			window.clearTimeout(temporizador)
		}
	}, [user?.id, dataRevision, revisao, tentativaLista, filtros])

	// Uma única consulta alimenta os selos da lista e o detalhe da atividade.
	// A falha é silenciosa: o selo é um reforço, não bloqueia o Backlog.
	useEffect(() => {
		let ativo = true
		const carregar = () => {
			indicacoesService
				.listarIndicacoes({})
				.then((lista) => {
					if (ativo) setIndicacoes(lista)
				})
				.catch(() => {
					if (ativo) setIndicacoes([])
				})
		}
		carregar()
		window.addEventListener(DEMO_INDICACOES_CHANGED, carregar)
		return () => {
			ativo = false
			window.removeEventListener(DEMO_INDICACOES_CHANGED, carregar)
		}
	}, [
		user?.id,
		user?.role,
		user?.subsistemaId,
		dataRevision,
		revisao,
		tentativaLista,
	])

	useEffect(() => {
		if (!detalhe) {
			setCapacidadesDetalhe(null)
			return
		}
		let ativo = true
		setCapacidadesDetalhe(null)
		backlogService
			.capacidadesDaAtividade(detalhe.id)
			.then((capacidades) => {
				if (ativo) setCapacidadesDetalhe(capacidades)
			})
			.catch(() => {
				if (ativo) setCapacidadesDetalhe(SEM_CAPACIDADES_DA_ATIVIDADE)
			})
		return () => {
			ativo = false
		}
	}, [detalhe?.id, revisao, dataRevision])

	useEffect(() => {
		if (!focarTitulo) return
		tituloRef.current?.focus({ preventScroll: true })
		setFocarTitulo(false)
	}, [focarTitulo])

	const opcoes = opcoesState.status === 'ready' ? opcoesState.data : null
	const capacidades = opcoes?.capacidades
	const atividades =
		listaState.status === 'ready' ? listaState.atividades : []
	const temFiltros = Boolean(
		filtros.busca?.trim() || filtros.subsistemaId || filtros.responsavelId,
	)

	function atualizarLista() {
		setRevisao((valor) => valor + 1)
	}

	function simularFalha() {
		void backlogService.simularFalhaNaProximaConsulta?.()
		setTentativaLista((valor) => valor + 1)
	}

	function aoSalvar(atividade: Atividade) {
		setFormulario(null)
		setDetalhe(atividade)
		atualizarLista()
	}

	function aoArquivar() {
		setArquivando(null)
		setDetalhe(null)
		atualizarLista()
		// A página assume o foco: a linha arquivada sai da listagem e o
		// diálogo não tem mais um botão de origem para devolver o foco.
		setFocarTitulo(true)
		toast.success('Atividade arquivada. O histórico foi preservado.', {
			toasterId: 'atividades-backlog',
		})
	}

	return (
		<>
			<Notifications id="atividades-backlog" />
			<section aria-labelledby="backlog-titulo" className="min-w-0">
				<div className="mt-6 flex flex-wrap items-start justify-between gap-3">
					<div>
						<h2
							ref={tituloRef}
							id="backlog-titulo"
							tabIndex={-1}
							className="text-lg font-semibold text-ink"
						>
							Backlog
						</h2>
						<p className="mt-1 text-sm text-mute">
							Atividades sem alocação vigente, prontas para
							planejamento.
						</p>
					</div>
					{capacidades?.criar && opcoes?.criacao && (
						<button
							type="button"
							onClick={() => setFormulario({ modo: 'criar' })}
							className="inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-md bg-red px-4 text-sm font-semibold text-white hover:bg-red-pressed sm:w-auto"
						>
							<Plus size={18} aria-hidden="true" /> Nova atividade
						</button>
					)}
				</div>

				{opcoesState.status === 'loading' ? (
					<BacklogCarregando />
				) : opcoesState.status === 'error' ? (
					<BacklogErro
						mensagem={opcoesState.message}
						onTentarNovamente={() =>
							setTentativaOpcoes((valor) => valor + 1)
						}
					/>
				) : (
					<>
						{capacidades &&
							!capacidades.editar &&
							!capacidades.arquivar && <BacklogSomenteLeitura />}
						<BacklogFiltros
							filtros={filtros}
							subsistemas={opcoesState.data.consulta.subsistemas}
							responsaveis={
								opcoesState.data.consulta.responsaveis
							}
							total={
								listaState.status === 'ready'
									? listaState.atividades.length
									: null
							}
							onChange={setFiltros}
						/>

						{listaState.status === 'loading' ? (
							<BacklogCarregando mensagem="Carregando atividades..." />
						) : listaState.status === 'error' ? (
							<BacklogErro
								mensagem={listaState.message}
								onTentarNovamente={() =>
									setTentativaLista((valor) => valor + 1)
								}
							/>
						) : atividades.length === 0 ? (
							<BacklogVazio
								comFiltros={temFiltros}
								onLimparFiltros={() => setFiltros({})}
							/>
						) : (
							<BacklogLista
								atividades={atividades}
								opcoes={opcoesState.data}
								indicacoes={indicacoes}
								onAbrir={setDetalhe}
							/>
						)}

						{DEMO_MODE && (
							<div className="mt-4 flex justify-end">
								<button
									type="button"
									onClick={simularFalha}
									className="inline-flex min-h-11 items-center text-xs text-mute underline underline-offset-4 hover:text-ink"
								>
									Simular falha na próxima consulta
								</button>
							</div>
						)}
					</>
				)}
			</section>

			{detalhe && opcoes && (
				<DetalheAtividade
					atividade={detalhe}
					opcoes={opcoes}
					indicacoes={indicacoes}
					capacidades={
						capacidadesDetalhe ?? SEM_CAPACIDADES_DA_ATIVIDADE
					}
					onClose={() => setDetalhe(null)}
					onEditar={() => {
						setFormulario({
							modo: 'editar',
							atividade: detalhe,
						})
						setDetalhe(null)
					}}
					onArquivar={() => {
						setArquivando(detalhe)
						setDetalhe(null)
					}}
				/>
			)}

			{formulario && opcoes && (
				<FormularioAtividade
					opcoes={opcoes}
					atividade={
						formulario.modo === 'editar'
							? formulario.atividade
							: undefined
					}
					onClose={() => setFormulario(null)}
					onSalvo={aoSalvar}
				/>
			)}

			{arquivando && (
				<ArquivarAtividadeDialog
					atividade={arquivando}
					onClose={() => setArquivando(null)}
					onArquivado={aoArquivar}
				/>
			)}
		</>
	)
}
