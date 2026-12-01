import { useEffect, useRef, useState } from 'react'
import { CalendarRange } from 'lucide-react'
import { toast } from 'sonner'
import { useAuth } from '../../contexts/AuthContext'
import { DEMO_MODE } from '../../services/demoMode'
import {
	quadroService,
	registrarAtorQuadro,
} from '../../services/atividades/quadro'
import {
	DEMO_INDICACOES_CHANGED,
	indicacoesService,
	registrarAtorIndicacoes,
} from '../../services/atividades/indicacoes'
import {
	ROTULOS_ESTADO,
	type AtividadeNoQuadro,
	type FiltrosQuadro,
	type Indicacao,
	type OpcoesQuadro,
} from '../../services/atividades/tipos'
import { QuadroFiltros } from '../../components/pages/atividades/quadro/QuadroFiltros'
import { QuadroColunas } from '../../components/pages/atividades/quadro/QuadroColunas'
import {
	QuadroCarregando,
	QuadroErro,
	QuadroSomenteLeitura,
	QuadroVazio,
} from '../../components/pages/atividades/quadro/QuadroEstados'
import { DetalheAndamento } from '../../components/pages/atividades/quadro/DetalheAndamento'
import { Notifications } from '../../components/shared/Notifications'

type EstadoOpcoes =
	| { status: 'loading' }
	| { status: 'ready'; data: OpcoesQuadro }
	| { status: 'error'; message: string }

type EstadoQuadro =
	| { status: 'loading' }
	| { status: 'ready'; atividades: AtividadeNoQuadro[] }
	| { status: 'error'; message: string }

function mensagemErro(error: unknown, padrao: string): string {
	return error instanceof Error ? error.message : padrao
}

export default function QuadroPage() {
	const { user, dataRevision } = useAuth()
	const [opcoesState, setOpcoesState] = useState<EstadoOpcoes>({
		status: 'loading',
	})
	const [quadroState, setQuadroState] = useState<EstadoQuadro>({
		status: 'loading',
	})
	const [filtros, setFiltros] = useState<FiltrosQuadro>({})
	const [tentativaOpcoes, setTentativaOpcoes] = useState(0)
	const [tentativaQuadro, setTentativaQuadro] = useState(0)
	const [revisao, setRevisao] = useState(0)
	const [detalhe, setDetalhe] = useState<AtividadeNoQuadro | null>(null)
	const [indicacoes, setIndicacoes] = useState<Indicacao[]>([])
	const detalheAbertoId = useRef<string | null>(null)

	useEffect(() => {
		const ator = user
			? {
					id: user.id,
					perfil: user.role,
					subsistemaId: user.subsistemaId,
				}
			: null
		registrarAtorQuadro(ator)
		registrarAtorIndicacoes(ator)
	}, [user?.id, user?.role, user?.subsistemaId])

	useEffect(() => {
		let ativo = true
		setOpcoesState({ status: 'loading' })
		quadroService
			.opcoesQuadro()
			.then((data) => {
				if (ativo) setOpcoesState({ status: 'ready', data })
			})
			.catch((error: unknown) => {
				if (ativo)
					setOpcoesState({
						status: 'error',
						message: mensagemErro(
							error,
							'Não foi possível carregar as opções do quadro.',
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
			setQuadroState({ status: 'loading' })
			quadroService
				.listarQuadro(filtros)
				.then((atividades) => {
					if (ativo) setQuadroState({ status: 'ready', atividades })
				})
				.catch((error: unknown) => {
					if (ativo)
						setQuadroState({
							status: 'error',
							message: mensagemErro(
								error,
								'Não foi possível carregar o quadro.',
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
		tentativaQuadro,
		filtros,
	])

	// Uma única consulta alimenta os badges de todos os cards; as páginas são
	// somente leitura das indicações e usam o id para casar com o cartão.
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
		tentativaQuadro,
	])

	const opcoes = opcoesState.status === 'ready' ? opcoesState.data : null
	const capacidades = opcoes?.capacidades
	const atividades =
		quadroState.status === 'ready' ? quadroState.atividades : []
	const temFiltros = Boolean(filtros.subsistemaId || filtros.responsavelId)

	function aoAtualizarDetalhe(atualizada: AtividadeNoQuadro) {
		if (detalheAbertoId.current === atualizada.id) setDetalhe(atualizada)
		setRevisao((valor) => valor + 1)
		toast.success(
			`Andamento atualizado: ${ROTULOS_ESTADO[atualizada.estado]}.`,
			{ toasterId: 'atividades-quadro' },
		)
	}

	function abrirDetalhe(atividade: AtividadeNoQuadro) {
		detalheAbertoId.current = atividade.id
		setDetalhe(atividade)
	}

	function fecharDetalhe() {
		detalheAbertoId.current = null
		setDetalhe(null)
	}

	function simularFalha() {
		void quadroService.simularFalhaNaProximaConsulta?.()
		setTentativaQuadro((valor) => valor + 1)
	}

	return (
		<>
			<Notifications id="atividades-quadro" />
			<section aria-labelledby="quadro-titulo" className="min-w-0">
				<div className="mt-6 flex flex-wrap items-start justify-between gap-3">
					<div className="min-w-0">
						<h2
							id="quadro-titulo"
							tabIndex={-1}
							className="text-lg font-semibold text-ink"
						>
							Quadro
						</h2>
						<p className="mt-1 text-sm text-mute">
							Atividades alocadas na Sprint, organizadas por
							estado de andamento.
						</p>
						{opcoes?.sprint && (
							<p className="mt-2 inline-flex items-center gap-1.5 text-xs font-medium text-body">
								<CalendarRange
									size={14}
									className="text-mute"
									aria-hidden="true"
								/>
								Sprint em andamento: {opcoes.sprint.nome}
							</p>
						)}
					</div>
				</div>

				{opcoesState.status === 'loading' ? (
					<QuadroCarregando />
				) : opcoesState.status === 'error' ? (
					<QuadroErro
						mensagem={opcoesState.message}
						onTentarNovamente={() =>
							setTentativaOpcoes((valor) => valor + 1)
						}
					/>
				) : (
					<>
						{capacidades &&
							!capacidades.atualizarAndamento &&
							!capacidades.reabrir && <QuadroSomenteLeitura />}
						<QuadroFiltros
							filtros={filtros}
							subsistemas={opcoesState.data.consulta.subsistemas}
							responsaveis={
								opcoesState.data.consulta.responsaveis
							}
							total={
								quadroState.status === 'ready'
									? quadroState.atividades.length
									: null
							}
							onChange={setFiltros}
						/>

						{quadroState.status === 'loading' ? (
							<QuadroCarregando mensagem="Carregando atividades..." />
						) : quadroState.status === 'error' ? (
							<QuadroErro
								mensagem={quadroState.message}
								onTentarNovamente={() =>
									setTentativaQuadro((valor) => valor + 1)
								}
							/>
						) : atividades.length === 0 ? (
							<QuadroVazio
								comFiltros={temFiltros}
								onLimparFiltros={() => setFiltros({})}
							/>
						) : (
							<QuadroColunas
								atividades={atividades}
								subsistemas={
									opcoesState.data.consulta.subsistemas
								}
								indicacoes={indicacoes}
								onAbrir={abrirDetalhe}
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
				<DetalheAndamento
					atividade={detalhe}
					opcoes={opcoes}
					indicacoes={indicacoes}
					onClose={fecharDetalhe}
					onAtualizada={aoAtualizarDetalhe}
				/>
			)}
		</>
	)
}
