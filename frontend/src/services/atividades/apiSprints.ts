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
	FiltrosSprints,
	NovaSprint,
	OpcaoSprint,
	OpcoesSprints,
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
// planejamento e Alocação com recusa por requisitos. Endpoints provisórios:
//   GET  /api/atividades/sprints/opcoes
//   GET  /api/atividades/sprints?situacao=&busca=
//   GET  /api/atividades/sprints/{id}
//   POST /api/atividades/sprints            { nome, inicioPlanejado, fimPlanejado }
//   PUT  /api/atividades/sprints/{id}
//   POST /api/atividades/sprints/{id}/inicio      { confirmado }
//   POST /api/atividades/sprints/{id}/alocacoes   { atividadeId }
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
	// A restauração é exclusiva da demonstração.
	async restaurarDadosDemo(): Promise<void> {},
}
