import assert from 'node:assert/strict'
import test from 'node:test'
import { criarBacklogStore } from './backlogStore.ts'
import { createDemoStore } from '../equipeStore.ts'
import { ErroConflito, ErroPermissao } from '../../services/atividades/erros.ts'
import type { AtorBacklog } from '../../services/atividades/tipos.ts'
import type { FonteEquipeBacklog } from './seed.ts'

/**
 * Cobertura do contrato de escopo e capacidades de `opcoes()` e
 * `capacidadesDaAtividade()`, que é o que a página usa para decidir quais
 * controles oferece a cada perfil.
 */

const SUBSISTEMAS_ATIVOS = ['chassi', 'eletrica', 'projeto']
const SUBSISTEMAS_INATIVOS = ['financeiro', 'gestao', 'inativo']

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
	const dados = createDemoStore(storage()).data()
	return {
		subsistemas: dados.subsistemas,
		integrantes: dados.integrantes,
	}
}

function store() {
	return criarBacklogStore({
		fonteEquipe: fonte,
		agora: () => new Date('2026-12-01T12:00:00.000Z'),
	})
}

const capitao: AtorBacklog = {
	id: 'ana',
	perfil: 'capitao',
	subsistemaId: null,
}
const gestor: AtorBacklog = {
	id: 'bruno',
	perfil: 'gestor',
	subsistemaId: 'financeiro',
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
const membroDeSubsistemaInativo: AtorBacklog = {
	id: 'carla',
	perfil: 'membro',
	subsistemaId: 'inativo',
}
const orientador: AtorBacklog = {
	id: 'joao',
	perfil: 'orientador',
	subsistemaId: null,
}

function idsDe(itens: readonly { id: string }[]): string[] {
	return itens.map((item) => item.id).sort()
}

function pessoasAtivas(): string[] {
	return fonte()
		.integrantes.filter((item) => item.ativo)
		.map((item) => item.id)
		.sort()
}

function subsistemasInativos(escopo: {
	subsistemas: readonly { id: string }[]
}): string[] {
	return escopo.subsistemas
		.map((item) => item.id)
		.filter((id) => SUBSISTEMAS_INATIVOS.includes(id))
}

test('Capitão e Gestor consultam todos os subsistemas ativos e todas as pessoas ativas', () => {
	const backlog = store()

	for (const ator of [capitao, gestor]) {
		const opcoes = backlog.opcoes(ator)

		assert.deepEqual(opcoes.capacidades, {
			consultar: true,
			criar: true,
			editar: true,
			arquivar: true,
		})
		assert.deepEqual(idsDe(opcoes.consulta.subsistemas), SUBSISTEMAS_ATIVOS)
		assert.deepEqual(idsDe(opcoes.consulta.responsaveis), pessoasAtivas())
		assert.ok(
			opcoes.consulta.responsaveis.every((item) => item.ativo),
			`${ator.perfil} não deveria receber pessoas desativadas`,
		)
		assert.deepEqual(subsistemasInativos(opcoes.consulta), [])
		assert.deepEqual(subsistemasInativos(opcoes.criacao!), [])
	}

	const chassi = backlog
		.opcoes(capitao)
		.consulta.subsistemas.find((item) => item.id === 'chassi')
	assert.equal(chassi?.nome, 'Chassi', 'o rótulo chega resolvido da fonte')
})

test('Gestor vinculado a subsistema inativo mantém escopo de consulta irrestrito', () => {
	const backlog = store()
	const doGestor = backlog.opcoes(gestor)
	const doCapitao = backlog.opcoes(capitao)

	assert.deepEqual(
		doGestor.consulta.subsistemas,
		doCapitao.consulta.subsistemas,
	)
	assert.deepEqual(
		doGestor.criacao?.subsistemas,
		doCapitao.criacao?.subsistemas,
		'o vínculo do Gestor não deve restringir o subsistema de criação',
	)
	assert.ok(
		doGestor.consulta.responsaveis.some((item) => item.id === 'carla'),
		'pessoas de subsistemas inativos continuam visíveis para o Gestor',
	)
})

test('Líder consulta sem restrição mas cria apenas no próprio subsistema', () => {
	const backlog = store()
	const opcoes = backlog.opcoes(lider)

	assert.deepEqual(
		idsDe(opcoes.consulta.subsistemas),
		SUBSISTEMAS_ATIVOS,
		'a consulta do Líder não é restrita ao próprio subsistema',
	)
	assert.deepEqual(idsDe(opcoes.consulta.responsaveis), pessoasAtivas())

	assert.ok(opcoes.criacao, 'Líder tem escopo de criação')
	assert.deepEqual(opcoes.criacao.subsistemas, [
		{ id: 'chassi', nome: 'Chassi' },
	])
	assert.deepEqual(subsistemasInativos(opcoes.criacao), [])
})

test('Líder pode envolver pessoas de fora do próprio subsistema na criação', () => {
	const backlog = store()
	const criacao = backlog.opcoes(lider).criacao!

	// `escopo.ts` restringe apenas o subsistema; a responsabilidade pode cair
	// sobre qualquer pessoa ativa da equipe, inclusive de outros subsistemas.
	assert.deepEqual(idsDe(criacao.responsaveis), pessoasAtivas())
	assert.ok(
		criacao.responsaveis.some((item) => item.subsistemaId !== 'chassi'),
		'esperava pessoas de outros subsistemas como opções de responsável',
	)
	assert.ok(
		criacao.responsaveis.some((item) => item.id === 'helena'),
		'Membro da Elétrica deve ser elegível como responsável',
	)
	assert.ok(
		criacao.responsaveis.every((item) => item.ativo),
		'pessoa desativada não é opção de criação',
	)
})

test('Líder de subsistema desativado não recebe subsistema para criar', () => {
	const backlog = store()
	const opcoes = backlog.opcoes({
		id: 'carla',
		perfil: 'lider',
		subsistemaId: 'inativo',
	})

	assert.deepEqual(opcoes.criacao?.subsistemas, [])
	assert.deepEqual(idsDe(opcoes.consulta.subsistemas), SUBSISTEMAS_ATIVOS)
})

test('Membro consulta apenas o próprio subsistema e quem nele atua', () => {
	const backlog = store()
	const opcoes = backlog.opcoes(membro)

	assert.deepEqual(opcoes.capacidades, {
		consultar: true,
		criar: false,
		editar: false,
		arquivar: false,
	})
	assert.equal(opcoes.criacao, null)
	assert.deepEqual(opcoes.consulta.subsistemas, [
		{ id: 'chassi', nome: 'Chassi' },
	])
	assert.deepEqual(idsDe(opcoes.consulta.responsaveis), ['diego', 'elisa'])
	assert.ok(
		opcoes.consulta.responsaveis.some((item) => item.id === membro.id),
		'o próprio Membro precisa estar no escopo',
	)
	assert.ok(
		opcoes.consulta.responsaveis.every(
			(item) => item.subsistemaId === 'chassi',
		),
		'pessoas de outros subsistemas vazaram no escopo do Membro',
	)
	assert.equal(
		opcoes.consulta.responsaveis.some((item) => item.id === 'ana'),
		false,
	)
	assert.deepEqual(subsistemasInativos(opcoes.consulta), [])
})

test('Membro de subsistema desativado vê somente o próprio subsistema, ainda que inativo', () => {
	const backlog = store()
	const opcoes = backlog.opcoes(membroDeSubsistemaInativo)

	// Regra vigente em `escopo.ts`, alinhada a `services/equipePermissions.ts`
	// («Somente o próprio subsistema, inclusive inativo»). Subsistemas inativos
	// de terceiros nunca aparecem: nem 'financeiro' nem 'gestao'.
	assert.deepEqual(opcoes.consulta.subsistemas, [
		{ id: 'inativo', nome: 'Suspensão' },
	])
	assert.deepEqual(subsistemasInativos(opcoes.consulta), ['inativo'])
	assert.deepEqual(idsDe(opcoes.consulta.responsaveis), ['carla'])
	assert.equal(opcoes.criacao, null)
	assert.deepEqual(opcoes.capacidades, {
		consultar: true,
		criar: false,
		editar: false,
		arquivar: false,
	})
})

test('Orientador consulta apenas subsistemas ativos e pessoas ativas deles', () => {
	const backlog = store()
	const opcoes = backlog.opcoes(orientador)

	assert.deepEqual(opcoes.capacidades, {
		consultar: true,
		criar: false,
		editar: false,
		arquivar: false,
	})
	assert.equal(opcoes.criacao, null)
	assert.deepEqual(idsDe(opcoes.consulta.subsistemas), SUBSISTEMAS_ATIVOS)
	assert.deepEqual(subsistemasInativos(opcoes.consulta), [])
	assert.deepEqual(idsDe(opcoes.consulta.responsaveis), [
		'diego',
		'elisa',
		'gabriel',
		'helena',
		'isabela',
	])
	assert.ok(opcoes.consulta.responsaveis.every((item) => item.ativo))
	assert.ok(
		opcoes.consulta.responsaveis.every((item) =>
			SUBSISTEMAS_ATIVOS.includes(item.subsistemaId ?? ''),
		),
		'Orientador não pode receber pessoa fora dos subsistemas ativos',
	)
	for (const idAusente of ['ana', 'bruno', 'carla', 'joao']) {
		assert.equal(
			opcoes.consulta.responsaveis.some((item) => item.id === idAusente),
			false,
			`${idAusente} não deveria aparecer no escopo do Orientador`,
		)
	}
})

test('nenhum perfil sem sessão recebe escopo', () => {
	const backlog = store()
	assert.throws(
		() => backlog.opcoes(null),
		(error: unknown) =>
			error instanceof ErroPermissao &&
			/identidade atual/.test(error.message),
	)
})

test('perfil desconhecido recebe escopo vazio em vez de vazar a equipe', () => {
	const backlog = store()
	const opcoes = backlog.opcoes({
		id: 'visitante',
		perfil: 'visitante' as never,
		subsistemaId: null,
	})

	assert.deepEqual(opcoes.consulta, { subsistemas: [], responsaveis: [] })
	assert.equal(opcoes.criacao, null)
	assert.deepEqual(opcoes.capacidades, {
		consultar: true,
		criar: false,
		editar: false,
		arquivar: false,
	})
})

test('Capitão e Gestor podem editar e arquivar atividade ativa de qualquer subsistema', () => {
	const backlog = store()

	for (const ator of [capitao, gestor]) {
		for (const id of [
			'atv-suspensao-dianteira',
			'atv-carenagem-compartilhada',
			'atv-chicote-externo',
			'atv-documentacao-eletrica',
		]) {
			assert.deepEqual(
				backlog.capacidadesDaAtividade(ator, id),
				{ editar: true, arquivar: true },
				`${ator.perfil} deveria poder editar ${id}`,
			)
		}
	}
})

test('atividade arquivada não admite edição nem novo arquivamento', () => {
	const backlog = store()

	for (const ator of [capitao, gestor, lider]) {
		assert.deepEqual(
			backlog.capacidadesDaAtividade(ator, 'atv-bateria-antiga'),
			{ editar: false, arquivar: false },
			`${ator.perfil} não deveria editar atividade já arquivada`,
		)
	}

	backlog.arquivar(capitao, 'atv-freio-estacionamento', 'Entrega concluída')
	assert.deepEqual(
		backlog.capacidadesDaAtividade(capitao, 'atv-freio-estacionamento'),
		{ editar: false, arquivar: false },
	)
	assert.deepEqual(
		backlog.capacidadesDaAtividade(lider, 'atv-freio-estacionamento'),
		{ editar: false, arquivar: false },
	)
})

test('Líder só pode editar e arquivar atividade exclusiva do próprio subsistema', () => {
	const backlog = store()

	assert.deepEqual(
		backlog.capacidadesDaAtividade(lider, 'atv-freio-estacionamento'),
		{ editar: true, arquivar: true },
	)
	assert.deepEqual(
		backlog.capacidadesDaAtividade(lider, 'atv-carenagem-compartilhada'),
		{ editar: false, arquivar: false },
		'atividade compartilhada é do Capitão/Gestor',
	)
	assert.deepEqual(
		backlog.capacidadesDaAtividade(lider, 'atv-calibrar-sensores'),
		{ editar: false, arquivar: false },
		'atividade de outro subsistema não é do Líder do Chassi',
	)
	assert.deepEqual(
		backlog.capacidadesDaAtividade(lider, 'atv-documentacao-eletrica'),
		{ editar: false, arquivar: false },
	)

	assert.deepEqual(
		backlog.capacidadesDaAtividade(
			{ id: 'rafael', perfil: 'lider', subsistemaId: null },
			'atv-freio-estacionamento',
		),
		{ editar: false, arquivar: false },
		'Líder sem subsistema não administra atividades',
	)
})

test('Membro e Orientador nunca recebem capacidade sobre a atividade', () => {
	const backlog = store()

	for (const ator of [membro, orientador]) {
		const visiveis = backlog.listar(ator, { incluirArquivadas: true })
		assert.ok(
			visiveis.length > 0,
			`o escopo de ${ator.perfil} precisa ter atividades`,
		)
		for (const atividade of visiveis) {
			assert.deepEqual(
				backlog.capacidadesDaAtividade(ator, atividade.id),
				{ editar: false, arquivar: false },
				`${atividade.id} não deveria ser editável por ${ator.perfil}`,
			)
		}
	}

	assert.deepEqual(
		backlog.capacidadesDaAtividade(membro, 'atv-suspensao-dianteira'),
		{ editar: false, arquivar: false },
	)
	assert.deepEqual(
		backlog.capacidadesDaAtividade(orientador, 'atv-calibrar-sensores'),
		{ editar: false, arquivar: false },
	)
})

test('id de atividade desconhecido falha com erro tipado e não estoura cru', () => {
	const backlog = store()
	const chamadas: ((ator: AtorBacklog) => unknown)[] = [
		(ator) => backlog.capacidadesDaAtividade(ator, 'atv-que-nao-existe'),
		(ator) => backlog.opcoesEdicao(ator, 'atv-que-nao-existe'),
		(ator) => backlog.obter(ator, 'atv-que-nao-existe'),
		(ator) => backlog.editar(ator, 'atv-que-nao-existe', { titulo: 'X' }),
		(ator) => backlog.arquivar(ator, 'atv-que-nao-existe', 'X'),
	]

	for (const chamada of chamadas) {
		assert.throws(
			() => chamada(capitao),
			(error: unknown) => {
				assert.ok(
					error instanceof ErroConflito,
					`esperava ErroConflito, recebi ${(error as Error)?.name}`,
				)
				assert.ok(!(error instanceof TypeError))
				assert.ok(!(error instanceof ErroPermissao))
				return true
			},
		)
	}
})

test('atividade de outro subsistema é negada ao Membro com erro tipado', () => {
	const backlog = store()
	assert.throws(
		() => backlog.capacidadesDaAtividade(membro, 'atv-calibrar-sensores'),
		(error: unknown) =>
			error instanceof ErroPermissao &&
			/não está disponível/.test(error.message),
	)
})

test('restaurarDadosDemo devolve o backlog à semente após criar, editar e arquivar', () => {
	const backlog = store()
	const semente = backlog.listar(capitao, { incluirArquivadas: true })
	const idsDaSemente = idsDe(semente)
	const arquivadasDaSemente = semente
		.filter((item) => item.arquivada)
		.map((item) => item.id)
		.sort()
	assert.deepEqual(arquivadasDaSemente, [
		'atv-bateria-antiga',
		'atv-pintura-carenagem',
	])

	const criada = backlog.criar(capitao, {
		titulo: 'Atividade temporária',
		subsistemaIds: ['chassi'],
		responsavelIds: ['elisa'],
	})
	backlog.editar(capitao, 'atv-suspensao-dianteira', {
		titulo: 'Título alterado',
		estimativa: 21,
	})
	backlog.arquivar(capitao, 'atv-calibrar-sensores', 'Arquivo provisório')

	assert.equal(
		backlog.listar(capitao, { incluirArquivadas: true }).length,
		semente.length + 1,
	)
	assert.deepEqual(
		backlog
			.listar(capitao, { incluirArquivadas: true })
			.filter((item) => item.arquivada)
			.map((item) => item.id)
			.sort(),
		[...arquivadasDaSemente, 'atv-calibrar-sensores'].sort(),
	)

	backlog.restaurar()

	const restaurada = backlog.listar(capitao, { incluirArquivadas: true })
	assert.deepEqual(idsDe(restaurada), idsDaSemente)
	assert.deepEqual(
		restaurada
			.filter((item) => item.arquivada)
			.map((item) => item.id)
			.sort(),
		arquivadasDaSemente,
	)
	assert.equal(
		restaurada.some((item) => item.id === criada.id),
		false,
		'a atividade criada deve desaparecer',
	)
	const suspensao = backlog.obter(capitao, 'atv-suspensao-dianteira')
	assert.equal(suspensao.titulo, 'Revisar geometria da suspensão dianteira')
	assert.equal(suspensao.estimativa, 8)
	const sensores = backlog.obter(capitao, 'atv-calibrar-sensores')
	assert.equal(sensores.arquivada, false)
	assert.equal(sensores.arquivamento, null)

	backlog.restaurar()
	assert.deepEqual(
		idsDe(backlog.listar(capitao, { incluirArquivadas: true })),
		idsDaSemente,
		'restaurar precisa ser idempotente',
	)
})
