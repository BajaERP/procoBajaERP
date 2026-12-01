import assert from 'node:assert/strict'
import test from 'node:test'
import { criarBacklogStore } from './backlogStore.ts'
import { createDemoStore } from '../equipeStore.ts'
import {
	ErroPermissao,
	ErroValidacao,
} from '../../services/atividades/erros.ts'
import type { AtorBacklog } from '../../services/atividades/tipos.ts'
import type { FonteEquipeBacklog } from './seed.ts'

function storage() {
	const values = new Map<string, string>()
	return {
		getItem: (key: string) => values.get(key) ?? null,
		setItem: (key: string, value: string) => {
			values.set(key, value)
		},
		removeItem: (key: string) => {
			values.delete(key)
		},
	}
}

function fonte(): FonteEquipeBacklog {
	const store = createDemoStore(storage())
	const dados = store.data()
	return {
		subsistemas: dados.subsistemas,
		integrantes: dados.integrantes,
	}
}

const ana: AtorBacklog = {
	id: 'ana',
	perfil: 'capitao',
	subsistemaId: null,
}
const diego: AtorBacklog = {
	id: 'diego',
	perfil: 'lider',
	subsistemaId: 'chassi',
}
const elisa: AtorBacklog = {
	id: 'elisa',
	perfil: 'membro',
	subsistemaId: 'chassi',
}
const joao: AtorBacklog = {
	id: 'joao',
	perfil: 'orientador',
	subsistemaId: null,
}

function store() {
	return criarBacklogStore({
		fonteEquipe: fonte,
		agora: () => new Date('2026-12-01T12:00:00.000Z'),
	})
}

test('semente cobre compartilhada, responsável externo, opcionais vazios e arquivamento', () => {
	const backlog = store()
	const visiveis = backlog.listar(ana, { incluirArquivadas: true })

	const compartilhada = visiveis.find(
		(item) => item.id === 'atv-carenagem-compartilhada',
	)
	assert.deepEqual(compartilhada?.subsistemaIds.sort(), ['chassi', 'projeto'])
	assert.equal(compartilhada?.arquivada, false)

	const externo = visiveis.find((item) => item.id === 'atv-chicote-externo')
	assert.deepEqual(externo?.subsistemaIds, ['eletrica'])
	assert.deepEqual(
		externo?.responsaveis.map((item) => item.id),
		['elisa'],
	)
	assert.equal(
		fonte().integrantes.find((item) => item.id === 'elisa')?.subsistemaId,
		'chassi',
	)

	const semOpcionais = visiveis.find(
		(item) => item.id === 'atv-fornecedores-parafusos',
	)
	assert.equal(semOpcionais?.prazo, null)
	assert.equal(semOpcionais?.estimativa, null)
	assert.deepEqual(semOpcionais?.responsaveis, [])

	const arquivada = visiveis.find((item) => item.id === 'atv-bateria-antiga')
	assert.equal(arquivada?.arquivada, true)
	assert.equal(
		arquivada?.arquivamento?.motivo,
		'Peça descontinuada pelo fornecedor.',
	)
	assert.equal(arquivada?.arquivamento?.autorId, 'ana')
	assert.equal(arquivada?.arquivamento?.autorNome, 'Ana Ribeiro')

	const ativa = backlog.obter(ana, arquivada!.id)
	assert.equal(ativa.arquivamento?.em, '2026-11-22T14:05:00.000Z')
})

test('criação aplica prioridade média por padrão e preserva prioridade escolhida', () => {
	const backlog = store()
	const padrao = backlog.criar(ana, {
		titulo: 'Revisar chicote',
		subsistemaIds: ['eletrica'],
	})
	assert.equal(padrao.prioridade, 'MEDIA')

	const urgente = backlog.criar(ana, {
		titulo: 'Validar proteção elétrica',
		subsistemaIds: ['eletrica'],
		prioridade: 'URGENTE',
	})
	assert.equal(urgente.prioridade, 'URGENTE')

	const atualizada = backlog.editar(ana, urgente.id, { prioridade: 'ALTA' })
	assert.equal(atualizada.prioridade, 'ALTA')
})

test('a lista ativa exclui arquivadas e a opção de histórico as inclui', () => {
	const backlog = store()
	const ativas = backlog.listar(ana, {})
	const historico = backlog.listar(ana, { incluirArquivadas: true })
	assert.equal(
		ativas.some((item) => item.arquivada),
		false,
	)
	assert.equal(historico.filter((item) => item.arquivada).length, 2)
	assert.ok(historico.length > ativas.length)
})

test('arquivamento exige motivo e preserva autor, data e histórico', () => {
	const backlog = store()
	assert.throws(
		() => backlog.arquivar(ana, 'atv-calibrar-sensores', '   '),
		(error: unknown) =>
			error instanceof ErroValidacao &&
			error.campos.motivo === 'Informe o motivo do arquivamento.',
	)
	backlog.arquivar(ana, 'atv-calibrar-sensores', 'Peça em revisão')
	assert.equal(
		backlog
			.listar(ana, {})
			.some((item) => item.id === 'atv-calibrar-sensores'),
		false,
	)
	const arquivada = backlog.obter(ana, 'atv-calibrar-sensores')
	assert.deepEqual(arquivada.arquivamento, {
		motivo: 'Peça em revisão',
		autorId: 'ana',
		autorNome: 'Ana Ribeiro',
		em: '2026-12-01T12:00:00.000Z',
	})
	assert.throws(
		() => backlog.arquivar(ana, 'atv-calibrar-sensores', 'Outro motivo'),
		/já está arquivada/,
	)
})

test('atividade compartilhada é administrada apenas por Capitão ou Gestor', () => {
	const backlog = store()
	assert.throws(
		() =>
			backlog.criar(diego, {
				titulo: 'Nova integração',
				subsistemaIds: ['chassi', 'eletrica'],
			}),
		(error: unknown) =>
			error instanceof ErroPermissao &&
			/compartilhadas/.test(error.message),
	)
	assert.throws(
		() =>
			backlog.editar(diego, 'atv-carenagem-compartilhada', {
				titulo: 'Novo título',
			}),
		(error: unknown) => error instanceof ErroPermissao,
	)
	assert.throws(
		() =>
			backlog.arquivar(
				diego,
				'atv-carenagem-compartilhada',
				'Escopo encerrado',
			),
		(error: unknown) => error instanceof ErroPermissao,
	)
	const editada = backlog.editar(ana, 'atv-carenagem-compartilhada', {
		titulo: 'Integrar carenagem ao chassi',
	})
	assert.equal(editada.titulo, 'Integrar carenagem ao chassi')
	assert.equal(editada.atualizadaEm, '2026-12-01T12:00:00.000Z')
	backlog.arquivar(ana, 'atv-carenagem-compartilhada', 'Entrega concluída')
	assert.equal(
		backlog.obter(ana, 'atv-carenagem-compartilhada').arquivamento?.autorId,
		'ana',
	)
	assert.equal(
		backlog.obter(ana, 'atv-carenagem-compartilhada').arquivamento
			?.autorNome,
		'Ana Ribeiro',
	)
})

test('Líder cria, edita e arquiva apenas atividades exclusivas do próprio subsistema', () => {
	const backlog = store()
	const criada = backlog.criar(diego, {
		titulo: 'Revisar amortecedores',
		subsistemaIds: ['chassi'],
		responsavelIds: ['diego', 'elisa'],
		estimativa: 8,
		prazo: '2026-12-20',
	})
	assert.equal(criada.arquivada, false)
	assert.equal(criada.estimativa, 8)
	assert.throws(
		() =>
			backlog.criar(diego, {
				titulo: 'Atividade da Elétrica',
				subsistemaIds: ['eletrica'],
			}),
		(error: unknown) => error instanceof ErroPermissao,
	)
	const editada = backlog.editar(diego, 'atv-freio-estacionamento', {
		descricao: 'Atualizada pelo líder do Chassi.',
	})
	assert.equal(editada.descricao, 'Atualizada pelo líder do Chassi.')
	assert.throws(
		() =>
			backlog.editar(diego, 'atv-calibrar-sensores', {
				titulo: 'Tentativa',
			}),
		(error: unknown) => error instanceof ErroPermissao,
	)
	assert.throws(
		() =>
			backlog.editar(diego, 'atv-freio-estacionamento', {
				subsistemaIds: ['chassi', 'eletrica'],
			}),
		(error: unknown) => error instanceof ErroPermissao,
	)
	backlog.arquivar(
		diego,
		'atv-freio-estacionamento',
		'Adiado para a próxima fase',
	)
	assert.equal(
		backlog.obter(diego, 'atv-freio-estacionamento').arquivada,
		true,
	)
})

test('Membro e Orientador consultam sem permissão de edição', () => {
	const backlog = store()
	const doMembro = backlog.listar(elisa, {})
	assert.ok(doMembro.length > 0)
	assert.ok(
		doMembro.every(
			(item) =>
				item.subsistemaIds.includes('chassi') ||
				item.responsaveis.some((pessoa) => pessoa.id === 'elisa'),
		),
	)
	assert.equal(
		backlog
			.listar(elisa, {})
			.some((item) => item.id === 'atv-calibrar-sensores'),
		false,
	)
	assert.ok(backlog.listar(joao, {}).length > 0)
	assert.throws(
		() =>
			backlog.criar(elisa, {
				titulo: 'Tentativa de criação',
				subsistemaIds: ['chassi'],
			}),
		(error: unknown) => error instanceof ErroPermissao,
	)
	assert.throws(
		() =>
			backlog.editar(elisa, 'atv-suspensao-dianteira', {
				titulo: 'Tentativa',
			}),
		(error: unknown) => error instanceof ErroPermissao,
	)
	assert.throws(
		() => backlog.arquivar(elisa, 'atv-suspensao-dianteira', 'Tentativa'),
		(error: unknown) => error instanceof ErroPermissao,
	)
	assert.throws(
		() => backlog.listar(null, {}),
		(error: unknown) => error instanceof ErroPermissao,
	)
})

test('filtros do serviço combinam busca, subsistema e responsável', () => {
	const backlog = store()
	assert.deepEqual(
		backlog.listar(ana, { busca: 'carenagem' }).map((item) => item.id),
		['atv-carenagem-compartilhada'],
	)
	assert.deepEqual(
		backlog
			.listar(ana, { subsistemaId: 'eletrica' })
			.map((item) => item.id),
		[
			'atv-sprint-homologar-sensores',
			'atv-chicote-externo',
			'atv-documentacao-eletrica',
			'atv-calibrar-sensores',
		],
	)
	assert.deepEqual(
		backlog
			.listar(ana, { responsavelId: 'isabela' })
			.map((item) => item.id),
		[
			'atv-cronograma-testes',
			'atv-sprint-orcamento-rodas',
			'atv-carenagem-compartilhada',
			'atv-sprint-cronograma-fabricacao',
			'atv-documentacao-eletrica',
		],
	)
	assert.deepEqual(backlog.listar(ana, { busca: 'inexistente' }), [])
})

test('falha simulada e restauração da demonstração', () => {
	const backlog = store()
	backlog.simularFalhaNaProximaConsulta()
	assert.throws(() => backlog.listar(ana, {}), /backlog demonstrativo/)
	assert.ok(backlog.listar(ana, {}).length > 0)
	backlog.arquivar(ana, 'atv-calibrar-sensores', 'Arquivo de teste')
	assert.equal(backlog.obter(ana, 'atv-calibrar-sensores').arquivada, true)
	backlog.restaurar()
	assert.equal(backlog.obter(ana, 'atv-calibrar-sensores').arquivada, false)
})
