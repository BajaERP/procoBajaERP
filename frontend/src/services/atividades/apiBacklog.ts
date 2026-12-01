import { ApiError, createApiClient } from '../apiClient.ts'
import { AUTH_SESSION_EXPIRED } from '../authApi.ts'
import { ErroConflito, ErroPermissao, ErroValidacao } from './erros.ts'
import type {
	AlteracaoAtividade,
	Atividade,
	BacklogService,
	CapacidadesBacklog,
	CapacidadesBacklogAtividade,
	EscopoOpcoes,
	Estimativa,
	EstadoAtividade,
	FiltrosBacklog,
	NovaAtividade,
	OpcoesBacklog,
	Prioridade,
	RegistroAndamento,
	ResultadoAlocacao,
	SituacaoSprint,
} from './tipos.ts'

const api = createApiClient({
	onUnauthorized() {
		window.dispatchEvent(new Event(AUTH_SESSION_EXPIRED))
	},
})

const id = (value: string | number) => Number(value)

interface ApiResumo {
	id: number
	nome: string
}

interface ApiResponsavel extends ApiResumo {
	subsistemaId: number | null
	ativo: boolean
}

interface ApiArquivamento {
	motivo: string
	autor: ApiResumo | null
	em: string
}

export interface ApiAtividade {
	id: number
	titulo: string
	descricao: string | null
	subsistemas: ApiResumo[]
	responsaveis: ApiResponsavel[]
	prazo: string | null
	prioridade?: Prioridade | null
	estimativa: number | null
	arquivada: boolean
	arquivamento: ApiArquivamento | null
	estado?: EstadoAtividade
	historico?: ApiRegistroAndamento[]
	alocacao?: ApiAlocacao | null
	criadaEm: string
	atualizadaEm: string
}

interface ApiRegistroAndamento {
	id: number | string
	de: EstadoAtividade | null
	para: EstadoAtividade
	motivo?: string | null
	autor: ApiResumo | null
	em: string
	contexto: 'quadro' | 'encerramento-sprint'
	resultado?: ResultadoAlocacao | null
}

interface ApiAlocacao {
	id: number | string
	atividadeId: number | string
	sprintId: number | string
	resultado?: ResultadoAlocacao | null
	sprint?: {
		id: number | string
		nome: string
		situacao: SituacaoSprint
		inicioPlanejado: string
		fimPlanejado: string
		inicioEfetivo?: string | null
		fimEfetivo?: string | null
	} | null
}

interface ApiEscopoOpcoes {
	subsistemas: ApiResumo[]
	responsaveis: ApiResponsavel[]
}

export interface ApiOpcoesBacklog {
	capacidades: CapacidadesBacklog
	consulta: ApiEscopoOpcoes
	criacao: ApiEscopoOpcoes | null
}

function mapResumo(value: ApiResumo) {
	return { id: String(value.id), nome: value.nome }
}

function mapResponsavel(value: ApiResponsavel) {
	return {
		id: String(value.id),
		nome: value.nome,
		subsistemaId:
			value.subsistemaId === null ? null : String(value.subsistemaId),
		ativo: value.ativo,
	}
}

export function mapEscopo(value: ApiEscopoOpcoes): EscopoOpcoes {
	return {
		subsistemas: value.subsistemas.map(mapResumo),
		responsaveis: value.responsaveis.map(mapResponsavel),
	}
}

export function mapAtividade(value: ApiAtividade): Atividade {
	return {
		id: String(value.id),
		titulo: value.titulo,
		descricao: value.descricao ?? undefined,
		subsistemaIds: value.subsistemas.map((item) => String(item.id)),
		responsaveis: value.responsaveis.map(mapResponsavel),
		prazo: value.prazo ?? null,
		prioridade: value.prioridade ?? 'MEDIA',
		estimativa: (value.estimativa as Estimativa | null) ?? null,
		arquivada: value.arquivada,
		arquivamento: value.arquivamento
			? {
					motivo: value.arquivamento.motivo,
					autorId: value.arquivamento.autor
						? String(value.arquivamento.autor.id)
						: '',
					autorNome: value.arquivamento.autor?.nome ?? '',
					em: value.arquivamento.em,
				}
			: null,
		estado: value.estado ?? 'nao-iniciada',
		historico: (value.historico ?? []).map(mapRegistro),
		alocacao: value.alocacao
			? {
					id: String(value.alocacao.id),
					atividadeId: String(value.alocacao.atividadeId),
					sprintId: String(value.alocacao.sprintId),
					...(value.alocacao.resultado
						? { resultado: value.alocacao.resultado }
						: {}),
				}
			: null,
		sprint: value.alocacao?.sprint
			? {
					id: String(value.alocacao.sprint.id),
					nome: value.alocacao.sprint.nome,
					situacao: value.alocacao.sprint.situacao,
					inicioPlanejado: value.alocacao.sprint.inicioPlanejado,
					fimPlanejado: value.alocacao.sprint.fimPlanejado,
					inicioEfetivo: value.alocacao.sprint.inicioEfetivo ?? null,
					fimEfetivo: value.alocacao.sprint.fimEfetivo ?? null,
				}
			: null,
		criadaEm: value.criadaEm,
		atualizadaEm: value.atualizadaEm,
	}
}

function mapRegistro(value: ApiRegistroAndamento): RegistroAndamento {
	return {
		id: String(value.id),
		de: value.de,
		para: value.para,
		...(value.motivo ? { motivo: value.motivo } : {}),
		autorId: value.autor ? String(value.autor.id) : '',
		autorNome: value.autor?.nome ?? '',
		em: value.em,
		contexto: value.contexto,
		...(value.resultado ? { resultado: value.resultado } : {}),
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

// Os endpoints do Backlog ainda não foram publicados pelo backend. O adaptador
// segue o contrato planejado da issue #169 (escopo por perfil e capacidades por
// atividade) e fica isolado atrás de BacklogService.
export const apiBacklogService: BacklogService = {
	async opcoes(): Promise<OpcoesBacklog> {
		try {
			const response: ApiOpcoesBacklog = await api.request(
				'/api/atividades/backlog/opcoes',
			)
			return {
				capacidades: response.capacidades,
				consulta: mapEscopo(response.consulta),
				criacao: response.criacao ? mapEscopo(response.criacao) : null,
			}
		} catch (error) {
			traduzirErro(error)
		}
	},
	async capacidadesDaAtividade(
		atividadeId: string,
	): Promise<CapacidadesBacklogAtividade> {
		try {
			return await api.request<CapacidadesBacklogAtividade>(
				`/api/atividades/${id(atividadeId)}/capacidades`,
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async opcoesEdicao(atividadeId: string): Promise<EscopoOpcoes> {
		try {
			const response: ApiEscopoOpcoes = await api.request(
				`/api/atividades/${id(atividadeId)}/opcoes-edicao`,
			)
			return mapEscopo(response)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async listar(filtros: FiltrosBacklog): Promise<Atividade[]> {
		try {
			const query = new URLSearchParams()
			if (filtros.busca) query.set('busca', filtros.busca)
			if (filtros.subsistemaId)
				query.set('subsistemaId', filtros.subsistemaId)
			if (filtros.responsavelId)
				query.set('responsavelId', filtros.responsavelId)
			if (filtros.incluirArquivadas)
				query.set('incluirArquivadas', 'true')
			const suffix = query.size ? `?${query.toString()}` : ''
			const response: ApiAtividade[] = await api.request(
				`/api/atividades/backlog${suffix}`,
			)
			return response.map(mapAtividade)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async obter(value: string): Promise<Atividade> {
		try {
			return mapAtividade(
				await api.request<ApiAtividade>(`/api/atividades/${id(value)}`),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async criar(entrada: NovaAtividade): Promise<Atividade> {
		try {
			return mapAtividade(
				await api.request<ApiAtividade>('/api/atividades', {
					method: 'POST',
					body: {
						titulo: entrada.titulo,
						descricao: entrada.descricao ?? null,
						subsistemaIds: entrada.subsistemaIds.map(id),
						responsavelIds: (entrada.responsavelIds ?? []).map(id),
						prazo: entrada.prazo ?? null,
						prioridade: entrada.prioridade ?? 'MEDIA',
						estimativa: entrada.estimativa ?? null,
					},
				}),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async editar(
		value: string,
		alteracoes: AlteracaoAtividade,
	): Promise<Atividade> {
		try {
			const body: Record<string, unknown> = {}
			if (alteracoes.titulo !== undefined) body.titulo = alteracoes.titulo
			if (alteracoes.descricao !== undefined)
				body.descricao = alteracoes.descricao
			if (alteracoes.subsistemaIds !== undefined)
				body.subsistemaIds = alteracoes.subsistemaIds.map(id)
			if (alteracoes.responsavelIds !== undefined)
				body.responsavelIds = alteracoes.responsavelIds.map(id)
			if (alteracoes.prazo !== undefined) body.prazo = alteracoes.prazo
			if (alteracoes.prioridade !== undefined)
				body.prioridade = alteracoes.prioridade
			if (alteracoes.estimativa !== undefined)
				body.estimativa = alteracoes.estimativa
			return mapAtividade(
				await api.request<ApiAtividade>(
					`/api/atividades/${id(value)}`,
					{ method: 'PUT', body },
				),
			)
		} catch (error) {
			traduzirErro(error)
		}
	},
	async arquivar(value: string, motivo: string): Promise<void> {
		try {
			await api.request(`/api/atividades/${id(value)}/arquivamento`, {
				method: 'POST',
				body: { motivo },
			})
		} catch (error) {
			traduzirErro(error)
		}
	},
	// A restauração é exclusiva da demonstração. Como os endpoints do Backlog
	// ainda não foram publicados, o adaptador mantém a operação sem efeito.
	async restaurarDadosDemo(): Promise<void> {},
}
