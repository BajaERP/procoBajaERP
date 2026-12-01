import type { Estimativa, Prioridade } from '../../services/atividades/tipos.ts'
import type { Integrante, SubsistemaDemo } from '../../services/equipeTypes.ts'
import { createDemoStore } from '../equipeStore.ts'

export interface FonteEquipeBacklog {
	subsistemas: Pick<SubsistemaDemo, 'id' | 'nome' | 'ativo'>[]
	integrantes: Pick<
		Integrante,
		'id' | 'nome' | 'perfil' | 'subsistemaId' | 'ativo'
	>[]
}

/**
 * Registro interno do backlog demonstrativo. Os nomes dos responsáveis são
 * resolvidos na leitura para que a situação `ativo` acompanhe a equipe; o
 * autor do arquivamento é congelado no momento da ação.
 */
export interface ArquivamentoArmazenado {
	motivo: string
	autorId: string
	autorNome: string
	em: string
}

export interface AtividadeArmazenada {
	id: string
	titulo: string
	descricao?: string
	subsistemaIds: string[]
	responsavelIds: string[]
	prazo: string | null
	prioridade: Prioridade
	estimativa: Estimativa | null
	arquivada: boolean
	arquivamento?: ArquivamentoArmazenado | null
	criadaEm: string
	atualizadaEm: string
}

export function fonteEquipeDemo(): FonteEquipeBacklog {
	const store = createDemoStore(window.localStorage)
	const dados = store.data()
	return {
		subsistemas: dados.subsistemas,
		integrantes: dados.integrantes,
	}
}

export function criarSeedBacklog(
	fonte: FonteEquipeBacklog,
): AtividadeArmazenada[] {
	const subsistemaExiste = (id: string) =>
		fonte.subsistemas.some((item) => item.id === id)
	const pessoaAtiva = (id: string) =>
		fonte.integrantes.some((item) => item.id === id && item.ativo)
	const nomeDaPessoa = (id: string) =>
		fonte.integrantes.find((item) => item.id === id)?.nome ?? id
	const subsistemas = (...ids: string[]) => ids.filter(subsistemaExiste)
	const responsaveis = (...ids: string[]) => ids.filter(pessoaAtiva)
	const arquivamento = (autorId: string, motivo: string, em: string) => ({
		motivo,
		autorId,
		autorNome: nomeDaPessoa(autorId),
		em,
	})

	const atividades: Omit<AtividadeArmazenada, 'prioridade'>[] = [
		{
			id: 'atv-suspensao-dianteira',
			titulo: 'Revisar geometria da suspensão dianteira',
			descricao:
				'Conferir pontos de fixação, folgas e alinhamento antes da montagem final.',
			subsistemaIds: subsistemas('chassi'),
			responsavelIds: responsaveis('diego', 'elisa'),
			prazo: '2026-12-12',
			estimativa: 8,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-12T13:10:00.000Z',
			atualizadaEm: '2026-11-28T17:20:00.000Z',
		},
		{
			id: 'atv-carenagem-compartilhada',
			titulo: 'Integrar carenagem aerodinâmica ao chassi',
			descricao:
				'Atividade compartilhada entre Chassi e Projeto para alinhar fixações e acabamento.',
			subsistemaIds: subsistemas('chassi', 'projeto'),
			responsavelIds: responsaveis('isabela', 'elisa'),
			prazo: '2026-12-19',
			estimativa: 13,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-14T11:05:00.000Z',
			atualizadaEm: '2026-11-26T18:40:00.000Z',
		},
		{
			id: 'atv-chicote-externo',
			titulo: 'Validar chicote elétrico do protótipo',
			descricao:
				'Elisa, do Chassi, acompanha a validação conduzida pela Elétrica.',
			subsistemaIds: subsistemas('eletrica'),
			responsavelIds: responsaveis('elisa'),
			prazo: '2026-12-10',
			estimativa: 3,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-18T09:30:00.000Z',
			atualizadaEm: '2026-11-27T14:15:00.000Z',
		},
		{
			id: 'atv-fornecedores-parafusos',
			titulo: 'Mapear fornecedores de parafusos',
			descricao:
				'Atividade sem prazo, estimativa ou responsável definidos no Backlog.',
			subsistemaIds: subsistemas('projeto'),
			responsavelIds: [],
			prazo: null,
			estimativa: null,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-20T16:45:00.000Z',
			atualizadaEm: '2026-11-20T16:45:00.000Z',
		},
		{
			id: 'atv-bateria-antiga',
			titulo: 'Substituir bateria do protótipo anterior',
			descricao: 'Registro mantido apenas no histórico do Backlog.',
			subsistemaIds: subsistemas('eletrica'),
			responsavelIds: responsaveis('gabriel'),
			prazo: '2026-11-20',
			estimativa: 2,
			arquivada: true,
			arquivamento: arquivamento(
				'ana',
				'Peça descontinuada pelo fornecedor.',
				'2026-11-22T14:05:00.000Z',
			),
			criadaEm: '2026-11-05T10:00:00.000Z',
			atualizadaEm: '2026-11-22T14:05:00.000Z',
		},
		{
			id: 'atv-freio-estacionamento',
			titulo: 'Dimensionar freio de estacionamento',
			subsistemaIds: subsistemas('chassi'),
			responsavelIds: responsaveis('diego'),
			prazo: '2026-12-05',
			estimativa: 5,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-08T12:20:00.000Z',
			atualizadaEm: '2026-11-25T19:00:00.000Z',
		},
		{
			id: 'atv-documentacao-eletrica',
			titulo: 'Atualizar diagramas elétricos',
			descricao:
				'Elétrica e Projeto revisam juntos os diagramas antes da entrega.',
			subsistemaIds: subsistemas('eletrica', 'projeto'),
			responsavelIds: responsaveis('helena', 'isabela'),
			prazo: null,
			estimativa: 5,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-21T08:50:00.000Z',
			atualizadaEm: '2026-11-29T10:30:00.000Z',
		},
		{
			id: 'atv-calibrar-sensores',
			titulo: 'Calibrar sensores de aquisição',
			subsistemaIds: subsistemas('eletrica'),
			responsavelIds: responsaveis('helena'),
			prazo: null,
			estimativa: 2,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-23T15:10:00.000Z',
			atualizadaEm: '2026-11-23T15:10:00.000Z',
		},
		{
			id: 'atv-cronograma-testes',
			titulo: 'Organizar cronograma de testes',
			subsistemaIds: subsistemas('projeto'),
			responsavelIds: responsaveis('isabela'),
			prazo: '2026-12-15',
			estimativa: 3,
			arquivada: false,
			arquivamento: null,
			criadaEm: '2026-11-16T09:00:00.000Z',
			atualizadaEm: '2026-11-24T11:25:00.000Z',
		},
		{
			id: 'atv-pintura-carenagem',
			titulo: 'Aprovar pintura da carenagem',
			subsistemaIds: subsistemas('chassi', 'projeto'),
			responsavelIds: responsaveis('isabela'),
			prazo: null,
			estimativa: 1,
			arquivada: true,
			arquivamento: arquivamento(
				'bruno',
				'Escopo absorvido pela atividade de integração.',
				'2026-11-18T16:40:00.000Z',
			),
			criadaEm: '2026-11-02T14:00:00.000Z',
			atualizadaEm: '2026-11-18T16:40:00.000Z',
		},
	]

	return atividades
		.filter((atividade) => atividade.subsistemaIds.length > 0)
		.map((atividade) => ({ ...atividade, prioridade: 'MEDIA' }))
}
