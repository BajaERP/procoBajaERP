import { ApiError, createApiClient } from '../apiClient.ts'
import { AUTH_SESSION_EXPIRED } from '../authApi.ts'
import { ErroConflito, ErroPermissao, ErroValidacao } from './erros.ts'
import { mapAtividade, mapEscopo, type ApiAtividade } from './apiBacklog.ts'
import type {
	AtividadeNoQuadro,
	CapacidadesAtividade,
	CapacidadesQuadro,
	EstadoAtividade,
	FiltrosQuadro,
	OpcoesQuadro,
	QuadroService,
	SituacaoSprint,
	Sprint,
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

export interface ApiAtividadeQuadro extends ApiAtividade {
	capacidades: CapacidadesAtividade
}

export interface ApiOpcoesQuadro {
	capacidades: CapacidadesQuadro
	consulta: {
		subsistemas: { id: number; nome: string }[]
		responsaveis: {
			id: number
			nome: string
			subsistemaId: number | null
			ativo: boolean
		}[]
	}
	sprint: ApiSprint | null
}

export function mapSprint(value: ApiSprint): Sprint {
	return {
		id: String(value.id),
		nome: value.nome,
		situacao: value.situacao,
		inicioPlanejado: value.inicioPlanejado,
		fimPlanejado: value.fimPlanejado,
		inicioEfetivo: value.inicioEfetivo ?? null,
		fimEfetivo: value.fimEfetivo ?? null,
	}
}

export function mapAtividadeQuadro(
	value: ApiAtividadeQuadro,
): AtividadeNoQuadro {
	return {
		...mapAtividade(value),
		capacidades: {
			editar: value.capacidades?.editar ?? false,
			arquivar: value.capacidades?.arquivar ?? false,
			atualizarAndamento: value.capacidades?.atualizarAndamento ?? false,
			reabrir: value.capacidades?.reabrir ?? false,
		},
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

// Os endpoints do Quadro ainda não foram publicados pelo backend. O adaptador
// segue o contrato planejado da issue #169: escopo por perfil, capacidades por
// Atividade e histórico com autoria. Endpoints provisórios:
//   GET  /api/atividades/quadro/opcoes
//   GET  /api/atividades/quadro?subsistemaId=&responsavelId=
//   GET  /api/atividades/{id}/quadro
//   POST /api/atividades/{id}/andamento  { para, motivo? }
export const apiQuadroService: QuadroService = {
	async opcoesQuadro(): Promise<OpcoesQuadro> {
		try {
			const response: ApiOpcoesQuadro = await api.request(
				'/api/atividades/quadro/opcoes',
			)
			return {
				capacidades: response.capacidades,
				consulta: mapEscopo(response.consulta),
				sprint: response.sprint ? mapSprint(response.sprint) : null,
			}
		} catch (error) {
			traduzirErro(error)
		}
	},
	async listarQuadro(filtros: FiltrosQuadro): Promise<AtividadeNoQuadro[]> {
		try {
			const query = new URLSearchParams()
			if (filtros.subsistemaId)
				query.set('subsistemaId', filtros.subsistemaId)
			if (filtros.responsavelId)
				query.set('responsavelId', filtros.responsavelId)
			const suffix = query.size ? `?${query.toString()}` : ''
			const response: ApiAtividadeQuadro[] = await api.request(
				`/api/atividades/quadro${suffix}`,
			)
			return response.map(mapAtividadeQuadro)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async obterQuadro(value: string): Promise<AtividadeNoQuadro> {
		try {
			return mapAtividadeQuadro(
				await api.request<ApiAtividadeQuadro>(
					`/api/atividades/${id(value)}/quadro`,
				),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async transicionar(
		value: string,
		para: EstadoAtividade,
		motivo?: string,
	): Promise<AtividadeNoQuadro> {
		try {
			return mapAtividadeQuadro(
				await api.request<ApiAtividadeQuadro>(
					`/api/atividades/${id(value)}/andamento`,
					{
						method: 'POST',
						body: {
							para,
							...(motivo ? { motivo } : {}),
						},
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
