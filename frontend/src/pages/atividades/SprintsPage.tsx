import { useEffect, useState } from 'react'
import { Plus } from 'lucide-react'
import { useAuth } from '../../contexts/AuthContext'
import { DEMO_MODE } from '../../services/demoMode'
import { backlogService } from '../../services/atividades/backlog'
import {
	registrarAtorSprints,
	sprintsService,
} from '../../services/atividades/sprints'
import {
	DEMO_INDICACOES_CHANGED,
	indicacoesService,
	registrarAtorIndicacoes,
} from '../../services/atividades/indicacoes'
import type {
	FiltrosSprints,
	Indicacao,
	OpcaoResumo,
	OpcaoSprint,
	OpcoesSprints,
	Sprint,
	SprintDetalhe,
} from '../../services/atividades/tipos'
import { SprintsFiltros } from '../../components/pages/atividades/sprints/SprintsFiltros'
import { SprintsGrupos } from '../../components/pages/atividades/sprints/SprintsGrupos'
import {
	SprintsCarregando,
	SprintsErro,
	SprintsSomenteLeitura,
	SprintsVazio,
} from '../../components/pages/atividades/sprints/SprintsEstados'
import {
	DetalheSprint,
	type ResumoSprint,
} from '../../components/pages/atividades/sprints/DetalheSprint'
import { FormularioSprint } from '../../components/pages/atividades/sprints/FormularioSprint'
import { Notifications } from '../../components/shared/Notifications'

type EstadoOpcoes =
	| { status: 'loading' }
	| { status: 'ready'; data: OpcoesSprints }
	| { status: 'error'; message: string }

type EstadoLista =
	| { status: 'loading' }
	| { status: 'ready'; sprints: OpcaoSprint[] }
	| { status: 'error'; message: string }

type Formulario = { modo: 'criar' } | { modo: 'editar'; sprint: SprintDetalhe }

function mensagemErro(error: unknown, padrao: string): string {
	return error instanceof Error ? error.message : padrao
}

export default function SprintsPage() {
	const { user, dataRevision } = useAuth()
	const [opcoesState, setOpcoesState] = useState<EstadoOpcoes>({
		status: 'loading',
	})
	const [listaState, setListaState] = useState<EstadoLista>({
		status: 'loading',
	})
	const [filtros, setFiltros] = useState<FiltrosSprints>({})
	const [tentativaOpcoes, setTentativaOpcoes] = useState(0)
	const [tentativaLista, setTentativaLista] = useState(0)
	const [revisao, setRevisao] = useState(0)
	const [detalhe, setDetalhe] = useState<ResumoSprint | null>(null)
	const [formulario, setFormulario] = useState<Formulario | null>(null)
	const [subsistemas, setSubsistemas] = useState<OpcaoResumo[]>([])
	const [indicacoes, setIndicacoes] = useState<Indicacao[]>([])

	useEffect(() => {
		const ator = user
			? {
					id: user.id,
					perfil: user.role,
					subsistemaId: user.subsistemaId,
				}
			: null
		registrarAtorSprints(ator)
		registrarAtorIndicacoes(ator)
	}, [user?.id, user?.role, user?.subsistemaId])

	useEffect(() => {
		let ativo = true
		setOpcoesState({ status: 'loading' })
		sprintsService
			.opcoesSprints()
			.then((data) => {
				if (ativo) setOpcoesState({ status: 'ready', data })
			})
			.catch((error: unknown) => {
				if (ativo)
					setOpcoesState({
						status: 'error',
						message: mensagemErro(
							error,
							'Não foi possível carregar as opções das sprints.',
						),
					})
			})
		return () => {
			ativo = false
		}
	}, [
		user?.id,
		user?.role,
		user?.subsistemaId,
		dataRevision,
		tentativaOpcoes,
	])

	useEffect(() => {
		let ativo = true
		const temporizador = window.setTimeout(() => {
			setListaState({ status: 'loading' })
			sprintsService
				.listarSprints(filtros)
				.then((sprints) => {
					if (ativo) setListaState({ status: 'ready', sprints })
				})
				.catch((error: unknown) => {
					if (ativo)
						setListaState({
							status: 'error',
							message: mensagemErro(
								error,
								'Não foi possível carregar as sprints.',
							),
						})
				})
		}, 180)
		return () => {
			ativo = false
			window.clearTimeout(temporizador)
		}
	}, [
		user?.id,
		user?.role,
		user?.subsistemaId,
		dataRevision,
		revisao,
		tentativaLista,
		filtros,
	])

	// O contrato de Sprints não expõe o catálogo de subsistemas; o detalhe e a
	// seleção de alocação usam o escopo de consulta do Backlog para exibir nomes.
	useEffect(() => {
		let ativo = true
		backlogService
			.opcoes()
			.then((opcoes) => {
				if (ativo) setSubsistemas(opcoes.consulta.subsistemas)
			})
			.catch(() => {
				if (ativo) setSubsistemas([])
			})
		return () => {
			ativo = false
		}
	}, [user?.id, dataRevision, tentativaOpcoes])

	// Consulta única para os badges de todos os cards de Sprint.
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

	const opcoes = opcoesState.status === 'ready' ? opcoesState.data : null
	const capacidades = opcoes?.capacidades
	const sprints = listaState.status === 'ready' ? listaState.sprints : []
	const temFiltros = Boolean(filtros.busca?.trim() || filtros.situacao)

	function recarregar() {
		setRevisao((valor) => valor + 1)
		setTentativaOpcoes((valor) => valor + 1)
	}

	function aoSalvar(salva: SprintDetalhe) {
		setFormulario(null)
		recarregar()
		setDetalhe({
			id: salva.id,
			nome: salva.nome,
			situacao: salva.situacao,
		})
	}

	function aoAtualizarDetalhe() {
		recarregar()
	}

	function simularFalha() {
		void sprintsService.simularFalhaNaProximaConsulta?.()
		setTentativaLista((valor) => valor + 1)
	}

	return (
		<>
			<Notifications id="atividades-sprints" />
			<section aria-labelledby="sprints-titulo" className="min-w-0">
				<div className="mt-6 flex flex-wrap items-start justify-between gap-3">
					<div className="min-w-0">
						<h2
							id="sprints-titulo"
							tabIndex={-1}
							className="text-lg font-semibold text-ink"
						>
							Sprints
						</h2>
						<p className="mt-1 text-sm text-mute">
							Planeje o período, inicie a sprint em andamento e
							aloque atividades do Backlog.
						</p>
					</div>
					{capacidades?.criar && (
						<button
							type="button"
							onClick={() => setFormulario({ modo: 'criar' })}
							className="inline-flex min-h-11 w-full items-center justify-center gap-2 rounded-md bg-red px-4 text-sm font-semibold text-white hover:bg-red-pressed focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red sm:w-auto"
						>
							<Plus size={18} aria-hidden="true" /> Nova sprint
						</button>
					)}
				</div>

				{opcoesState.status === 'loading' ? (
					<SprintsCarregando />
				) : opcoesState.status === 'error' ? (
					<SprintsErro
						mensagem={opcoesState.message}
						onTentarNovamente={() =>
							setTentativaOpcoes((valor) => valor + 1)
						}
					/>
				) : (
					<>
						{capacidades &&
							!capacidades.criar &&
							!capacidades.editar &&
							!capacidades.iniciar &&
							!capacidades.alocar &&
							!capacidades.retirar &&
							!capacidades.encerrar && <SprintsSomenteLeitura />}
						<SprintsFiltros
							filtros={filtros}
							total={
								listaState.status === 'ready'
									? listaState.sprints.length
									: null
							}
							onChange={setFiltros}
						/>

						{listaState.status === 'loading' ? (
							<SprintsCarregando mensagem="Carregando sprints..." />
						) : listaState.status === 'error' ? (
							<SprintsErro
								mensagem={listaState.message}
								onTentarNovamente={() =>
									setTentativaLista((valor) => valor + 1)
								}
							/>
						) : sprints.length === 0 ? (
							<SprintsVazio
								comFiltros={temFiltros}
								onLimparFiltros={() => setFiltros({})}
							/>
						) : (
							<SprintsGrupos
								sprints={sprints}
								indicacoes={indicacoes}
								onAbrir={(sprint) =>
									setDetalhe({
										id: sprint.id,
										nome: sprint.nome,
										situacao: sprint.situacao,
									})
								}
							/>
						)}

						{DEMO_MODE && (
							<div className="mt-4 flex justify-end">
								<button
									type="button"
									onClick={simularFalha}
									className="inline-flex min-h-11 items-center text-xs text-mute underline underline-offset-4 hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red"
								>
									Simular falha na próxima consulta
								</button>
							</div>
						)}
					</>
				)}
			</section>

			{detalhe && opcoes && (
				<DetalheSprint
					key={detalhe.id}
					sprint={detalhe}
					capacidades={opcoes.capacidades}
					sprints={opcoes.sprints}
					sprintsDisponiveis={opcoes.disponiveis}
					subsistemas={subsistemas}
					onClose={() => setDetalhe(null)}
					onEditar={(sprint) => {
						setFormulario({ modo: 'editar', sprint })
						setDetalhe(null)
					}}
					onAtualizada={aoAtualizarDetalhe}
				/>
			)}

			{formulario && (
				<FormularioSprint
					sprint={
						formulario.modo === 'editar'
							? formulario.sprint
							: undefined
					}
					onClose={() => setFormulario(null)}
					onSalvo={aoSalvar}
				/>
			)}
		</>
	)
}
