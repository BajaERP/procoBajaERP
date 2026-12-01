import assert from 'node:assert/strict'
import test from 'node:test'
import { criarBacklogStore } from './backlogStore.ts'
import { createDemoStore } from '../equipeStore.ts'
import { ErroValidacao } from '../../services/atividades/erros.ts'
import type { AtorBacklog } from '../../services/atividades/tipos.ts'
import type { FonteEquipeBacklog } from './seed.ts'

/**
 * O responsável de uma atividade pode ser desativado (ou sair da equipe) depois
 * da atribuição. A atividade precisa continuar editável, a pessoa precisa
 * continuar visível e removível no formulário e salvar um campo qualquer não
 * pode ser bloqueado por essa atribuição histórica — era o que travava toda
 * edição.
 */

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

function equipe() {
	const dados = createDemoStore(storage()).data()
	const fonte: FonteEquipeBacklog = {
		subsistemas: dados.subsistemas.map((item) => ({ ...item })),
		integrantes: dados.integrantes.map((item) => ({ ...item })),
	}
	return {
		fonte: () => fonte,
		desativarPessoa(id: string) {
			const pessoa = fonte.integrantes.find((item) => item.id === id)
			assert.ok(pessoa, `a equipe demo precisa de ${id}`)
			pessoa.ativo = false
		},
		removerPessoa(id: string) {
			fonte.integrantes = fonte.integrantes.filter(
				(item) => item.id !== id,
			)
		},
		desativarSubsistema(id: string) {
			const subsistema = fonte.subsistemas.find((item) => item.id === id)
			assert.ok(subsistema, `a equipe demo precisa de ${id}`)
			subsistema.ativo = false
		},
	}
}

const capitao: AtorBacklog = {
	id: 'ana',
	perfil: 'capitao',
	subsistemaId: null,
}
const lider: AtorBacklog = {
	id: 'diego',
	perfil: 'lider',
	subsistemaId: 'chassi',
}
const membro: AtorBacklog = {
	id: 'elisa',
	perfil: 'membro',
	subsistemaId: 'chassi',
}

function comEquipe() {
	const equipeDemo = equipe()
	const backlog = criarBacklogStore({
		fonteEquipe: equipeDemo.fonte,
		agora: () => new Date('2026-12-01T12:00:00.000Z'),
	})
	return { backlog, equipe: equipeDemo }
}

function responsaveisDe(
	escopo: { responsaveis: { id: string }[] },
	id: string,
) {
	return escopo.responsaveis.find((item) => item.id === id)
}

test('responsável desativado segue visível, marcado como inativo e removível', () => {
	const { backlog, equipe: equipeDemo } = comEquipe()
	const atividade = backlog.criar(capitao, {
		titulo: 'Trocar o pneu traseiro',
		subsistemaIds: ['chassi'],
		responsavelIds: ['diego', 'elisa'],
	})

	equipeDemo.desativarPessoa('elisa')

	assert.deepEqual(backlog.capacidadesDaAtividade(capitao, atividade.id), {
		editar: true,
		arquivar: true,
	})
	assert.deepEqual(
		backlog
			.obter(capitao, atividade.id)
			.responsaveis.map((item) => [item.id, item.ativo]),
		[
			['diego', true],
			['elisa', false],
		],
	)
	assert.equal(
		responsaveisDe(backlog.obter(capitao, atividade.id), 'elisa')?.nome,
		'Elisa Costa',
		'o nome precisa continuar resolvido, não o id cru',
	)

	const opcoes = backlog.opcoesEdicao(capitao, atividade.id)
	const elisa = responsaveisDe(opcoes, 'elisa')
	assert.ok(elisa, 'a pessoa desativada deve continuar nas opções de edição')
	assert.equal(elisa.ativo, false)
	assert.equal(elisa.nome, 'Elisa Costa')
	assert.equal(elisa.subsistemaId, 'chassi')
	assert.deepEqual(
		opcoes.responsaveis
			.filter((item) => !item.ativo)
			.map((item) => item.id),
		['elisa'],
	)

	const semElisa = backlog.editar(capitao, atividade.id, {
		responsavelIds: ['diego'],
	})
	assert.deepEqual(
		semElisa.responsaveis.map((item) => item.id),
		['diego'],
	)
})

test('salvar campo não relacionado mantendo o responsável desativado', () => {
	const { backlog, equipe: equipeDemo } = comEquipe()
	equipeDemo.desativarPessoa('elisa')

	const peloTitulo = backlog.editar(capitao, 'atv-suspensao-dianteira', {
		titulo: 'Revisar geometria da suspensão',
	})
	assert.equal(peloTitulo.titulo, 'Revisar geometria da suspensão')
	assert.deepEqual(
		peloTitulo.responsaveis.map((item) => [item.id, item.ativo]),
		[
			['diego', true],
			['elisa', false],
		],
		'a atribuição histórica precisa ser preservada',
	)
	assert.equal(peloTitulo.atualizadaEm, '2026-12-01T12:00:00.000Z')

	const peloPrazo = backlog.editar(capitao, 'atv-suspensao-dianteira', {
		prazo: '2026-12-30',
	})
	assert.equal(peloPrazo.prazo, '2026-12-30')
	assert.equal(
		'responsavelIds' in peloPrazo,
		false,
		'a UI recebe pessoas resolvidas, não ids crus',
	)
	assert.deepEqual(
		peloPrazo.responsaveis.map((item) => item.id),
		['diego', 'elisa'],
	)

	const semDescricao = backlog.editar(capitao, 'atv-suspensao-dianteira', {
		descricao: null,
	})
	assert.equal(semDescricao.descricao, undefined)
	assert.deepEqual(
		semDescricao.responsaveis.map((item) => item.id),
		['diego', 'elisa'],
	)

	backlog.arquivar(capitao, 'atv-suspensao-dianteira', 'Escopo encerrado')
	assert.equal(
		backlog.obter(capitao, 'atv-suspensao-dianteira').arquivada,
		true,
	)
})

test('Líder do próprio subsistema também salva com responsável desativado', () => {
	const { backlog, equipe: equipeDemo } = comEquipe()
	equipeDemo.desativarPessoa('elisa')

	assert.deepEqual(
		backlog.capacidadesDaAtividade(lider, 'atv-suspensao-dianteira'),
		{
			editar: true,
			arquivar: true,
		},
	)
	const elisa = responsaveisDe(
		backlog.opcoesEdicao(lider, 'atv-suspensao-dianteira'),
		'elisa',
	)
	assert.ok(elisa)
	assert.equal(elisa.ativo, false)

	const editada = backlog.editar(lider, 'atv-suspensao-dianteira', {
		estimativa: 13,
	})
	assert.equal(editada.estimativa, 13)
	assert.deepEqual(
		editada.responsaveis.map((item) => item.id),
		['diego', 'elisa'],
	)

	const limpa = backlog.editar(lider, 'atv-suspensao-dianteira', {
		responsavelIds: ['diego'],
	})
	assert.deepEqual(
		limpa.responsaveis.map((item) => item.id),
		['diego'],
	)
})

test('responsável que saiu da equipe permanece removível com rótulo de reserva', () => {
	const { backlog, equipe: equipeDemo } = comEquipe()
	equipeDemo.removerPessoa('diego')

	const obtida = backlog.obter(capitao, 'atv-suspensao-dianteira')
	assert.deepEqual(
		obtida.responsaveis.map((item) => [item.id, item.nome, item.ativo]),
		[
			['diego', 'diego', false],
			['elisa', 'Elisa Costa', true],
		],
		'quem não está mais na fonte entra sinalizado como inativo',
	)

	const opcoes = backlog.opcoesEdicao(capitao, 'atv-suspensao-dianteira')
	const diego = responsaveisDe(opcoes, 'diego')
	assert.ok(diego, 'a pessoa fora da equipe continua nas opções de edição')
	assert.equal(diego.ativo, false)
	assert.equal(diego.subsistemaId, null)

	const mantendo = backlog.editar(capitao, 'atv-suspensao-dianteira', {
		titulo: 'Revisar suspensão',
	})
	assert.deepEqual(
		mantendo.responsaveis.map((item) => item.id),
		['diego', 'elisa'],
	)

	const removendo = backlog.editar(capitao, 'atv-suspensao-dianteira', {
		responsavelIds: ['elisa'],
	})
	assert.deepEqual(
		removendo.responsaveis.map((item) => item.id),
		['elisa'],
	)
})

test('Membro mantém o próprio nome no escopo de edição mesmo desativado', () => {
	const { backlog, equipe: equipeDemo } = comEquipe()
	equipeDemo.desativarPessoa('elisa')

	const opcoes = backlog.opcoesEdicao(membro, 'atv-suspensao-dianteira')
	assert.deepEqual(opcoes.subsistemas, [{ id: 'chassi', nome: 'Chassi' }])
	assert.deepEqual(
		opcoes.responsaveis.map((item) => [item.id, item.ativo]),
		[
			['diego', true],
			['elisa', false],
		],
	)
})

test('subsistema desativado da atividade segue opção de edição, mas não de criação', () => {
	const { backlog, equipe: equipeDemo } = comEquipe()
	equipeDemo.desativarSubsistema('eletrica')

	const opcoes = backlog.opcoesEdicao(capitao, 'atv-chicote-externo')
	assert.deepEqual(opcoes.subsistemas.map((item) => item.id).sort(), [
		'chassi',
		'eletrica',
		'projeto',
	])
	assert.ok(
		opcoes.subsistemas.some((item) => item.id === 'eletrica'),
		'o subsistema desativado precisa continuar visível para ser removido',
	)
	assert.deepEqual(
		backlog.opcoes(capitao).criacao!.subsistemas.map((item) => item.id),
		['chassi', 'projeto'],
	)

	const editada = backlog.editar(capitao, 'atv-chicote-externo', {
		titulo: 'Validar chicote do protótipo',
	})
	assert.deepEqual(editada.subsistemaIds, ['eletrica'])
	assert.equal(editada.titulo, 'Validar chicote do protótipo')

	const semEletrica = backlog.editar(capitao, 'atv-chicote-externo', {
		subsistemaIds: ['chassi'],
	})
	assert.deepEqual(semEletrica.subsistemaIds, ['chassi'])
})

test('criação nova continua recusando responsável desativado', () => {
	const { backlog, equipe: equipeDemo } = comEquipe()
	equipeDemo.desativarPessoa('elisa')

	assert.throws(
		() =>
			backlog.criar(capitao, {
				titulo: 'Atividade com pessoa desativada',
				subsistemaIds: ['chassi'],
				responsavelIds: ['elisa'],
			}),
		(error: unknown) => {
			assert.ok(error instanceof ErroValidacao)
			assert.equal(
				error.campos.responsavelIds,
				'Selecione apenas responsáveis disponíveis.',
			)
			return true
		},
	)

	const apenasAtiva = backlog.criar(capitao, {
		titulo: 'Atividade válida',
		subsistemaIds: ['chassi'],
		responsavelIds: ['diego'],
	})
	assert.deepEqual(
		apenasAtiva.responsaveis.map((item) => item.id),
		['diego'],
	)
})
