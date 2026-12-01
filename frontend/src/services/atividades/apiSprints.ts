import { ApiError, createApiClient } from '../apiClient.ts'
import { AUTH_SESSION_EXPIRED } from '../authApi.ts'
import { ErroConflito, ErroPermissao, ErroValidacao } from './erros.ts'
import {
	mapAtividadeQuadro,
	mapSprint,
	type ApiAtividadeQuadro,
} from './apiQuadro.ts'
import type {
	AlteracaoSprint,
	CapacidadesSprints,
	ConfirmacaoSprint,
	DestinoPendencia,
	EntradaEncerramentoSprint,
	EntradaRetiradaSprint,
	EstadoAtividade,
	FiltrosSprints,
	ItemResultadoSprint,
	NovaSprint,
	OpcaoSprint,
	OpcoesSprints,
	PassagemAlocacao,
	PendenciaSprint,
	ResultadoAlocacao,
	ResultadoSprint,
	SituacaoSprint,
	SprintDetalhe,
	SprintsService,
} from './tipos.ts'

const api = createApiClient({
	onUnauthorized() {
		window.dispatchEvent(new Event(AUTH_SESSION_EXPIRED))
	},
})

const id = (value: string | number) => Number(value)

interface ApiSprint {
	id: number | string
	nome: string
	situacao: SituacaoSprint
	inicioPlanejado: string
	fimPlanejado: string
	inicioEfetivo?: string | null
	fimEfetivo?: string | null
}

interface ApiOpcaoSprint extends ApiSprint {
	totalAtividades?: number
}

interface ApiSprintDetalhe extends ApiSprint {
	atividades?: ApiAtividadeQuadro[]
}

interface ApiOpcoesSprints {
	capacidades: CapacidadesSprints
	sprints: ApiOpcaoSprint[]
	disponiveis: ApiOpcaoSprint[]
}

type ApiDestinoPendencia =
	{ tipo: 'backlog' } | { tipo: 'sprint'; sprintId: number | string }

interface ApiPassagemAlocacao {
	sprintId: number | string
	sprintNome: string
	inicioPlanejado: string
	fimPlanejado: string
	estadoNoMomento: EstadoAtividade
	prazo?: string | null
	motivo?: string | null
	autorNome?: string | null
	em: string
	resultado?: ResultadoAlocacao | null
}

interface ApiItemResultadoSprint {
	atividadeId: number | string
	titulo: string
	estadoAtual: EstadoAtividade
	resultado?: ResultadoAlocacao | null
	retirada?: {
		motivo: string
		autorNome: string
		em: string
		destino: ApiDestinoPendencia
	} | null
	passagens?: ApiPassagemAlocacao[]
	prazo?: string | null
	destino?: ApiDestinoPendencia | null
}

interface ApiResultadoSprint {
	sprint: ApiSprint
	itens?: ApiItemResultadoSprint[]
}

interface ApiPendenciaSprint {
	atividade: ApiAtividadeQuadro
}

export function mapDestinoPendencia(
	value: ApiDestinoPendencia,
): DestinoPendencia {
	return value.tipo === 'backlog'
		? { tipo: 'backlog' }
		: { tipo: 'sprint', sprintId: String(value.sprintId) }
}

function destinoParaApi(value: DestinoPendencia): ApiDestinoPendencia {
	return value.tipo === 'backlog'
		? { tipo: 'backlog' }
		: { tipo: 'sprint', sprintId: id(value.sprintId) }
}

export function mapPassagemAlocacao(
	value: ApiPassagemAlocacao,
): PassagemAlocacao {
	return {
		sprintId: String(value.sprintId),
		sprintNome: value.sprintNome,
		inicioPlanejado: value.inicioPlanejado,
		fimPlanejado: value.fimPlanejado,
		estadoNoMomento: value.estadoNoMomento,
		prazo: value.prazo ?? null,
		motivo: value.motivo ?? null,
		autorNome: value.autorNome ?? null,
		em: value.em,
		resultado: value.resultado ?? null,
	}
}

export function mapItemResultadoSprint(
	value: ApiItemResultadoSprint,
): ItemResultadoSprint {
	return {
		atividadeId: String(value.atividadeId),
		titulo: value.titulo,
		estadoAtual: value.estadoAtual,
		resultado: value.resultado ?? null,
		retirada: value.retirada
			? {
					motivo: value.retirada.motivo,
					autorNome: value.retirada.autorNome,
					em: value.retirada.em,
					destino: mapDestinoPendencia(value.retirada.destino),
				}
			: null,
		passagens: (value.passagens ?? []).map(mapPassagemAlocacao),
		prazo: value.prazo ?? null,
		destino: value.destino ? mapDestinoPendencia(value.destino) : null,
	}
}

export function mapResultadoSprint(value: ApiResultadoSprint): ResultadoSprint {
	return {
		sprint: mapSprint(value.sprint),
		itens: (value.itens ?? []).map(mapItemResultadoSprint),
	}
}

export function mapPendenciaSprint(value: ApiPendenciaSprint): PendenciaSprint {
	return { atividade: mapAtividadeQuadro(value.atividade) }
}

export function mapOpcaoSprint(value: ApiOpcaoSprint): OpcaoSprint {
	return {
		...mapSprint(value),
		totalAtividades: value.totalAtividades ?? 0,
	}
}

export function mapSprintDetalhe(value: ApiSprintDetalhe): SprintDetalhe {
	return {
		...mapSprint(value),
		atividades: (value.atividades ?? []).map(mapAtividadeQuadro),
	}
}

function traduzirErro(error: unknown): never {
	if (error instanceof ApiError) {
		if (error.status === 403) throw new ErroPermissao(error.message)
		if (error.status === 409 || error.status === 404)
			throw new ErroConflito(error.message)
		if (
			error.status === 400 ||
			error.status === 422 ||
			Object.keys(error.fields).length > 0
		)
			throw new ErroValidacao(error.message, error.fields)
	}
	throw error
}

// Os endpoints de Sprints ainda não foram publicados pelo backend. O adaptador
// segue o contrato planejado da issue #169: escopo por perfil, capacidades do
// planejamento, Alocação com recusa por requisitos, retirada com motivo e
// destino e encerramento transacional com o resultado por Alocação. Endpoints
// provisórios:
//   GET  /api/atividades/sprints/opcoes
//   GET  /api/atividades/sprints?situacao=&busca=
//   GET  /api/atividades/sprints/{id}
//   POST /api/atividades/sprints            { nome, inicioPlanejado, fimPlanejado }
//   PUT  /api/atividades/sprints/{id}
//   POST /api/atividades/sprints/{id}/inicio      { confirmado }
//   POST /api/atividades/sprints/{id}/alocacoes   { atividadeId }
//   GET  /api/atividades/sprints/{id}/pendencias
//   POST /api/atividades/sprints/{id}/retiradas   { atividadeId, motivo, destino }
//   POST /api/atividades/sprints/{id}/encerramento { confirmado, destinos }
//   GET  /api/atividades/sprints/{id}/resultado
export const apiSprintsService: SprintsService = {
	async opcoesSprints(): Promise<OpcoesSprints> {
		try {
			const response: ApiOpcoesSprints = await api.request(
				'/api/atividades/sprints/opcoes',
			)
			return {
				capacidades: response.capacidades,
				sprints: response.sprints.map(mapOpcaoSprint),
				disponiveis: response.disponiveis.map(mapOpcaoSprint),
			}
		} catch (error) {
			traduzirErro(error)
		}
	},
	async listarSprints(filtros: FiltrosSprints): Promise<OpcaoSprint[]> {
		try {
			const query = new URLSearchParams()
			if (filtros.busca) query.set('busca', filtros.busca)
			if (filtros.situacao) query.set('situacao', filtros.situacao)
			const suffix = query.size ? `?${query.toString()}` : ''
			const response: ApiOpcaoSprint[] = await api.request(
				`/api/atividades/sprints${suffix}`,
			)
			return response.map(mapOpcaoSprint)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async obterSprint(value: string): Promise<SprintDetalhe> {
		try {
			return mapSprintDetalhe(
				await api.request<ApiSprintDetalhe>(
					`/api/atividades/sprints/${id(value)}`,
				),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async criarSprint(entrada: NovaSprint): Promise<SprintDetalhe> {
		try {
			return mapSprintDetalhe(
				await api.request<ApiSprintDetalhe>('/api/atividades/sprints', {
					method: 'POST',
					body: {
						nome: entrada.nome,
						inicioPlanejado: entrada.inicioPlanejado,
						fimPlanejado: entrada.fimPlanejado,
					},
				}),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async editarSprint(
		value: string,
		alteracoes: AlteracaoSprint,
	): Promise<SprintDetalhe> {
		try {
			const body: Record<string, unknown> = {}
			if (alteracoes.nome !== undefined) body.nome = alteracoes.nome
			if (alteracoes.inicioPlanejado !== undefined)
				body.inicioPlanejado = alteracoes.inicioPlanejado
			if (alteracoes.fimPlanejado !== undefined)
				body.fimPlanejado = alteracoes.fimPlanejado
			return mapSprintDetalhe(
				await api.request<ApiSprintDetalhe>(
					`/api/atividades/sprints/${id(value)}`,
					{ method: 'PUT', body },
				),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async iniciarSprint(
		value: string,
		confirmacao: ConfirmacaoSprint,
	): Promise<SprintDetalhe> {
		try {
			return mapSprintDetalhe(
				await api.request<ApiSprintDetalhe>(
					`/api/atividades/sprints/${id(value)}/inicio`,
					{
						method: 'POST',
						body: { confirmado: confirmacao.confirmado },
					},
				),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async alocarAtividade(
		sprintId: string,
		atividadeId: string,
	): Promise<SprintDetalhe> {
		try {
			return mapSprintDetalhe(
				await api.request<ApiSprintDetalhe>(
					`/api/atividades/sprints/${id(sprintId)}/alocacoes`,
					{
						method: 'POST',
						body: { atividadeId: id(atividadeId) },
					},
				),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async listarPendencias(sprintId: string): Promise<PendenciaSprint[]> {
		try {
			const response: ApiPendenciaSprint[] = await api.request(
				`/api/atividades/sprints/${id(sprintId)}/pendencias`,
			)
			return response.map(mapPendenciaSprint)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async retirarAtividade(
		sprintId: string,
		atividadeId: string,
		entrada: EntradaRetiradaSprint,
	): Promise<SprintDetalhe> {
		try {
			return mapSprintDetalhe(
				await api.request<ApiSprintDetalhe>(
					`/api/atividades/sprints/${id(sprintId)}/retiradas`,
					{
						method: 'POST',
						body: {
							atividadeId: id(atividadeId),
							motivo: entrada.motivo,
							destino: destinoParaApi(entrada.destino),
						},
					},
				),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async encerrarSprint(
		sprintId: string,
		entrada: EntradaEncerramentoSprint,
	): Promise<ResultadoSprint> {
		try {
			const destinos = Object.fromEntries(
				Object.entries(entrada.destinos).map(
					([atividadeId, destino]) => [
						id(atividadeId),
						destinoParaApi(destino),
					],
				),
			)
			return mapResultadoSprint(
				await api.request<ApiResultadoSprint>(
					`/api/atividades/sprints/${id(sprintId)}/encerramento`,
					{
						method: 'POST',
						body: { confirmado: entrada.confirmado, destinos },
					},
				),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async obterResultado(sprintId: string): Promise<ResultadoSprint> {
		try {
			return mapResultadoSprint(
				await api.request<ApiResultadoSprint>(
					`/api/atividades/sprints/${id(sprintId)}/resultado`,
				),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	// A restauração é exclusiva da demonstração.
	async restaurarDadosDemo(): Promise<void> {},
}
