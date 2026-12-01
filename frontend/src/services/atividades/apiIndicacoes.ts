import { ApiError, createApiClient } from '../apiClient.ts'
import { AUTH_SESSION_EXPIRED } from '../authApi.ts'
import { ErroConflito, ErroPermissao, ErroValidacao } from './erros.ts'
import {
	TIPOS_INDICACAO,
	type ContextoIndicacao,
	type FiltrosIndicacoes,
	type GravidadeIndicacao,
	type Indicacao,
	type IndicacoesService,
	type OpcoesIndicacoes,
	type TipoIndicacao,
} from './tipos.ts'

const api = createApiClient({
	onUnauthorized() {
		window.dispatchEvent(new Event(AUTH_SESSION_EXPIRED))
	},
})

interface ApiIndicacao {
	id: number | string
	tipo: TipoIndicacao
	gravidade: GravidadeIndicacao
	contexto: ContextoIndicacao
	mensagem: string
	titulo?: string | null
	atividadeId?: number | string | null
	sprintId?: number | string | null
	origem?: string | null
	destino?: string | null
	prazo?: string | null
}

interface ApiOpcoesIndicacoes {
	total?: number
	porTipo?: Partial<Record<TipoIndicacao, number>>
}

export function mapIndicacao(value: ApiIndicacao): Indicacao {
	return {
		id: String(value.id),
		tipo: value.tipo,
		gravidade: value.gravidade,
		contexto: value.contexto,
		mensagem: value.mensagem,
		titulo: value.titulo ?? undefined,
		atividadeId:
			value.atividadeId !== null && value.atividadeId !== undefined
				? String(value.atividadeId)
				: undefined,
		sprintId:
			value.sprintId !== null && value.sprintId !== undefined
				? String(value.sprintId)
				: undefined,
		origem: value.origem ?? undefined,
		destino: value.destino ?? undefined,
		prazo: value.prazo ?? null,
	}
}

export function mapOpcoesIndicacoes(
	value: ApiOpcoesIndicacoes,
): OpcoesIndicacoes {
	const porTipo = Object.fromEntries(
		TIPOS_INDICACAO.map((tipo) => [tipo, value.porTipo?.[tipo] ?? 0]),
	) as Record<TipoIndicacao, number>
	return {
		total:
			value.total ??
			TIPOS_INDICACAO.reduce((soma, tipo) => soma + porTipo[tipo], 0),
		porTipo,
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

// Os endpoints de indicações ainda não foram publicados pelo backend. O
// adaptador segue o contrato planejado da issue #169: escopo por perfil e os
// mesmos filtros da listagem demonstrativa. Endpoints provisórios:
//   GET /api/atividades/indicacoes?tipo=&sprintId=&subsistemaId=&responsavelId=
//   GET /api/atividades/indicacoes/opcoes
export const apiIndicacoesService: IndicacoesService = {
	async opcoesIndicacoes(): Promise<OpcoesIndicacoes> {
		try {
			return mapOpcoesIndicacoes(
				await api.request<ApiOpcoesIndicacoes>(
					'/api/atividades/indicacoes/opcoes',
				),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async listarIndicacoes(filtros: FiltrosIndicacoes): Promise<Indicacao[]> {
		try {
			const query = new URLSearchParams()
			if (filtros.tipo) query.set('tipo', filtros.tipo)
			if (filtros.sprintId) query.set('sprintId', filtros.sprintId)
			if (filtros.subsistemaId)
				query.set('subsistemaId', filtros.subsistemaId)
			if (filtros.responsavelId)
				query.set('responsavelId', filtros.responsavelId)
			const suffix = query.size ? `?${query.toString()}` : ''
			const response: ApiIndicacao[] = await api.request(
				`/api/atividades/indicacoes${suffix}`,
			)
			return response.map(mapIndicacao)
		} catch (error) {
			traduzirErro(error)
		}
	},
	// A restauração é exclusiva da demonstração.
	async restaurarDadosDemo(): Promise<void> {},
}
