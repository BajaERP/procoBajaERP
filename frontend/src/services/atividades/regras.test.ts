import assert from 'node:assert/strict'
import test from 'node:test'
import {
	atividadeVisivelPara,
	capacidadesPorPerfil,
	filtrarBacklog,
	podeCriarAtividade,
	validarAtividade,
} from './regras.ts'
import type { Atividade, AtorBacklog, OpcaoPessoa } from './tipos.ts'

const pessoa = (
	id: string,
	nome: string,
	subsistemaId: string | null = 'chassi',
	ativo = true,
): OpcaoPessoa => ({ id, nome, subsistemaId, ativo })

const atividade = (
	overrides: Partial<Atividade> & Pick<Atividade, 'id' | 'titulo'>,
): Atividade => ({
	descricao: undefined,
	subsistemaIds: ['chassi'],
	responsaveis: [],
	prazo: null,
	prioridade: 'MEDIA',
	estimativa: null,
	arquivada: false,
	arquivamento: null,
	criadaEm: '2026-11-01T12:00:00.000Z',
	atualizadaEm: '2026-11-01T12:00:00.000Z',
	...overrides,
})

const contexto = {
	subsistemaIds: new Set(['chassi', 'eletrica', 'projeto']),
	responsavelIds: new Set(['ana', 'diego', 'elisa', 'helena']),
}

test('capacidades do backlog derivam do perfil', () => {
	assert.deepEqual(capacidadesPorPerfil('capitao'), {
		consultar: true,
		criar: true,
		editar: true,
		arquivar: true,
	})
	assert.deepEqual(capacidadesPorPerfil('gestor'), {
		consultar: true,
		criar: true,
		editar: true,
		arquivar: true,
	})
	assert.deepEqual(capacidadesPorPerfil('lider'), {
		consultar: true,
		criar: true,
		editar: true,
		arquivar: true,
	})
	assert.deepEqual(capacidadesPorPerfil('membro'), {
		consultar: true,
		criar: false,
		editar: false,
		arquivar: false,
	})
	assert.deepEqual(capacidadesPorPerfil('orientador'), {
		consultar: true,
		criar: false,
		editar: false,
		arquivar: false,
	})
	assert.deepEqual(capacidadesPorPerfil(null), {
		consultar: false,
		criar: false,
		editar: false,
		arquivar: false,
	})
})

test('estimativa aceita somente 1, 2, 3, 5, 8, 13 e 21', () => {
	const base = {
		titulo: 'Revisar suspensão',
		subsistemaIds: ['chassi'],
	}
	for (const estimativa of [1, 2, 3, 5, 8, 13, 21] as const) {
		assert.deepEqual(
			validarAtividade({ ...base, estimativa }, contexto),
			{},
		)
	}
	assert.equal(
		validarAtividade({ ...base, estimativa: 4 as never }, contexto)
			.estimativa,
		'Use 1, 2, 3, 5, 8, 13 ou 21.',
	)
	assert.equal(
		validarAtividade({ ...base, estimativa: 0 as never }, contexto)
			.estimativa,
		'Use 1, 2, 3, 5, 8, 13 ou 21.',
	)
})

test('prioridade aceita os valores do contrato e rejeita valores desconhecidos', () => {
	const base = {
		titulo: 'Revisar suspensão',
		subsistemaIds: ['chassi'],
	}
	for (const prioridade of ['BAIXA', 'MEDIA', 'ALTA', 'URGENTE'] as const) {
		assert.deepEqual(
			validarAtividade({ ...base, prioridade }, contexto),
			{},
		)
	}
	assert.equal(
		validarAtividade({ ...base, prioridade: 'CRITICA' as never }, contexto)
			.prioridade,
		'Use uma prioridade válida.',
	)
})

test('validação exige título, subsistema e data válida', () => {
	const erros = validarAtividade(
		{
			titulo: '   ',
			subsistemaIds: [],
			prazo: '2026-02-31',
			estimativa: null,
		},
		contexto,
	)
	assert.equal(erros.titulo, 'Informe o título da atividade.')
	assert.equal(erros.subsistemaIds, 'Selecione ao menos um subsistema.')
	assert.equal(erros.prazo, 'Informe uma data válida.')
	assert.deepEqual(
		validarAtividade(
			{
				titulo: 'Atividade sem opcionais',
				subsistemaIds: ['projeto'],
				prazo: null,
				estimativa: null,
				responsavelIds: [],
			},
			contexto,
		),
		{},
	)
})

test('filtros aplicam busca, subsistema, responsável e arquivamento', () => {
	const atividades = [
		atividade({
			id: '1',
			titulo: 'Calibrar sensores',
			subsistemaIds: ['eletrica'],
			responsaveis: [pessoa('helena', 'Helena Martins', 'eletrica')],
			prazo: '2026-12-10',
		}),
		atividade({
			id: '2',
			titulo: 'Integrar carenagem',
			descricao: 'Revisão da aerodinâmica',
			subsistemaIds: ['chassi', 'projeto'],
			responsaveis: [pessoa('elisa', 'Elisa Costa')],
			prazo: null,
		}),
		atividade({
			id: '3',
			titulo: 'Bateria antiga',
			subsistemaIds: ['eletrica'],
			arquivada: true,
			arquivamento: {
				motivo: 'Peça descontinuada',
				autorId: 'ana',
				autorNome: 'Ana Ribeiro',
				em: '2026-11-22T14:05:00.000Z',
			},
		}),
	]

	assert.deepEqual(
		filtrarBacklog(atividades, {}).map((item) => item.id),
		['1', '2'],
	)
	assert.deepEqual(
		filtrarBacklog(atividades, { incluirArquivadas: true }).map(
			(item) => item.id,
		),
		['1', '2', '3'],
	)
	assert.deepEqual(
		filtrarBacklog(atividades, { busca: 'aerodinamica' }).map(
			(item) => item.id,
		),
		['2'],
	)
	assert.deepEqual(
		filtrarBacklog(atividades, { subsistemaId: 'projeto' }).map(
			(item) => item.id,
		),
		['2'],
	)
	assert.deepEqual(
		filtrarBacklog(atividades, { responsavelId: 'helena' }).map(
			(item) => item.id,
		),
		['1'],
	)
	assert.deepEqual(filtrarBacklog(atividades, { busca: 'inexistente' }), [])
})

test('escopo de consulta respeita membro e orientador', () => {
	const compartilhada = atividade({
		id: 'compartilhada',
		titulo: 'Integração',
		subsistemaIds: ['chassi', 'projeto'],
		responsaveis: [pessoa('elisa', 'Elisa Costa')],
	})
	const eletrica = atividade({
		id: 'eletrica',
		titulo: 'Sensores',
		subsistemaIds: ['eletrica'],
	})
	const inativa = atividade({
		id: 'inativa',
		titulo: 'Suspensão',
		subsistemaIds: ['inativo'],
	})
	const membro: AtorBacklog = {
		id: 'elisa',
		perfil: 'membro',
		subsistemaId: 'chassi',
	}
	const orientador: AtorBacklog = {
		id: 'joao',
		perfil: 'orientador',
		subsistemaId: null,
	}
	const ativos = new Set(['chassi', 'eletrica', 'projeto'])

	assert.equal(atividadeVisivelPara(compartilhada, membro, ativos), true)
	assert.equal(atividadeVisivelPara(eletrica, membro, ativos), false)
	assert.equal(atividadeVisivelPara(inativa, membro, ativos), false)
	assert.equal(atividadeVisivelPara(eletrica, orientador, ativos), true)
	assert.equal(atividadeVisivelPara(inativa, orientador, ativos), false)
	assert.equal(
		atividadeVisivelPara(
			{ ...eletrica, responsaveis: [pessoa('elisa', 'Elisa Costa')] },
			membro,
			ativos,
		),
		true,
	)
})

test('criação de atividade compartilhada é exclusiva de Capitão e Gestor', () => {
	const lider: AtorBacklog = {
		id: 'diego',
		perfil: 'lider',
		subsistemaId: 'chassi',
	}
	const capitao: AtorBacklog = {
		id: 'ana',
		perfil: 'capitao',
		subsistemaId: null,
	}
	assert.equal(podeCriarAtividade(lider, ['chassi']), true)
	assert.equal(podeCriarAtividade(lider, ['chassi', 'eletrica']), false)
	assert.equal(podeCriarAtividade(lider, ['eletrica']), false)
	assert.equal(podeCriarAtividade(capitao, ['chassi', 'eletrica']), true)
	assert.equal(
		podeCriarAtividade(
			{ id: 'elisa', perfil: 'membro', subsistemaId: 'chassi' },
			['chassi'],
		),
		false,
	)
})
