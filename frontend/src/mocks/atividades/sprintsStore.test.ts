import assert from 'node:assert/strict'
import test from 'node:test'
import { criarBacklogStore } from './backlogStore.ts'
import { criarSeedQuadro } from './seed.ts'
import { createDemoStore } from '../equipeStore.ts'
import {
	ErroConflito,
	ErroPermissao,
	ErroValidacao,
} from '../../services/atividades/erros.ts'
import {
	NOME_SPRINT_MAXIMO,
	impedimentosAlocacao,
} from '../../services/atividades/regras.ts'
import type { AtorBacklog } from '../../services/atividades/tipos.ts'
import type {
	FonteEquipeBacklog,
	QuadroArmazenado,
	SprintArmazenada,
} from './seed.ts'

/**
 * O store compartilhado é a autoridade do modo demonstrativo também para o
 * planejamento de Sprints: as Sprints, as Alocações e as Atividades vivem no
 * mesmo dado, então alocar aqui é o que tira a atividade do Backlog e a põe no
 * Quadro. Estas provas fixam o ciclo de vida (planejada, em andamento,
 * encerrada), a confirmação explícita do início, os impedimentos da Alocação e
 * o fato de que a lista de Sprints não é recortada por perfil — só a contagem e
 * o detalhe das Atividades são.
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

function fonte(): FonteEquipeBacklog {
	const store = createDemoStore(storage())
	const dados = store.data()
	return {
		subsistemas: dados.subsistemas,
		integrantes: dados.integrantes,
	}
}

const AGORA = '2026-12-01T12:00:00.000Z'

const ana: AtorBacklog = { id: 'ana', perfil: 'capitao', subsistemaId: null }
const bruno: AtorBacklog = {
	id: 'bruno',
	perfil: 'gestor',
	subsistemaId: 'financeiro',
}
const diego: AtorBacklog = {
	id: 'diego',
	perfil: 'lider',
	subsistemaId: 'chassi',
}
const gabriel: AtorBacklog = {
	id: 'gabriel',
	perfil: 'lider',
	subsistemaId: 'eletrica',
}
const elisa: AtorBacklog = {
	id: 'elisa',
	perfil: 'membro',
	subsistemaId: 'chassi',
}
const helena: AtorBacklog = {
	id: 'helena',
	perfil: 'membro',
	subsistemaId: 'eletrica',
}
const joao: AtorBacklog = {
	id: 'joao',
	perfil: 'orientador',
	subsistemaId: null,
}

/** Todos os perfis que não podem comandar o planejamento de Sprints. */
const semComando: AtorBacklog[] = [diego, gabriel, elisa, helena, joao]
const comComando: AtorBacklog[] = [ana, bruno]

function store() {
	return criarBacklogStore({
		fonteEquipe: fonte,
		agora: () => new Date(AGORA),
	})
}

function storeComFonte(equipe: FonteEquipeBacklog) {
	return criarBacklogStore({
		fonteEquipe: () => equipe,
		agora: () => new Date(AGORA),
	})
}

/**
 * A semente demonstrativa traz a Sprint 2026.2 em andamento, então o caminho de
 * sucesso de `iniciarSprint` precisa de uma semente sem Sprint em andamento.
 */
function semSprintAndando(): () => QuadroArmazenado {
	return () => {
		const dados = criarSeedQuadro(fonte())
		return {
			...dados,
			sprints: dados.sprints.map((item): SprintArmazenada =>
				item.situacao === 'em-andamento'
					? { ...item, situacao: 'planejada', inicioEfetivo: null }
					: item,
			),
		}
	}
}

function storeSemSprintAndando() {
	return criarBacklogStore({
		fonteEquipe: fonte,
		agora: () => new Date(AGORA),
		seed: semSprintAndando(),
	})
}

const ids = <T extends { id: string }>(itens: T[]) =>
	itens.map((item) => item.id)

function recusa(
	erro: unknown,
	tipo: new (message: string) => Error,
	padroes: RegExp[] = [],
): boolean {
	assert.ok(
		erro instanceof tipo,
		`esperava ${tipo.name}, recebeu ${String(erro)}`,
	)
	for (const padrao of padroes) assert.match(erro.message, padrao)
	return true
}

function sprintDe(
	quadro: ReturnType<typeof store>,
	ator: AtorBacklog,
	id: string,
) {
	return quadro.listarSprints(ator, {}).find((item) => item.id === id)
}

test('criarSprint grava uma Sprint planejada sem datas efetivas', () => {
	const quadro = store()
	const criada = quadro.criarSprint(ana, {
		nome: 'Sprint 2027.1',
		inicioPlanejado: '2027-01-04',
		fimPlanejado: '2027-01-18',
	})

	assert.match(criada.id, /^spr-/)
	assert.equal(criada.nome, 'Sprint 2027.1')
	assert.equal(criada.situacao, 'planejada')
	assert.equal(criada.inicioPlanejado, '2027-01-04')
	assert.equal(criada.fimPlanejado, '2027-01-18')
	assert.equal(criada.inicioEfetivo, null)
	assert.equal(criada.fimEfetivo, null)
	assert.deepEqual(
		criada.atividades,
		[],
		'Sprint nova ainda não tem atividade',
	)

	assert.equal(sprintDe(quadro, ana, criada.id)?.nome, 'Sprint 2027.1')
	assert.equal(quadro.obterSprint(ana, criada.id).situacao, 'planejada')

	// o nome é aparado e cada criação gera um id próprio
	const segunda = quadro.criarSprint(bruno, {
		nome: '  Sprint 2027.2  ',
		inicioPlanejado: '2027-02-01',
		fimPlanejado: '2027-02-15',
	})
	assert.equal(segunda.nome, 'Sprint 2027.2')
	assert.notEqual(segunda.id, criada.id)
	assert.equal(quadro.listarSprints(ana, {}).length, 6)
})

test('criarSprint exige nome e respeita o limite de caracteres', () => {
	const quadro = store()
	for (const nome of ['', '   ', '\n\t ', undefined as never]) {
		assert.throws(
			() =>
				quadro.criarSprint(ana, {
					nome,
					inicioPlanejado: '2027-01-04',
					fimPlanejado: '2027-01-18',
				}),
			(error: unknown) => {
				assert.ok(error instanceof ErroValidacao)
				assert.equal(error.campos.nome, 'Informe o nome da Sprint.')
				return true
			},
			`nome ${JSON.stringify(nome)} não pode criar Sprint`,
		)
	}

	const noLimite = 'S'.repeat(NOME_SPRINT_MAXIMO)
	assert.equal(
		quadro.criarSprint(ana, {
			nome: noLimite,
			inicioPlanejado: '2027-01-04',
			fimPlanejado: '2027-01-18',
		}).nome,
		noLimite,
		'o tamanho exato é aceito',
	)
	assert.throws(
		() =>
			quadro.criarSprint(ana, {
				nome: 'S'.repeat(NOME_SPRINT_MAXIMO + 1),
				inicioPlanejado: '2027-01-04',
				fimPlanejado: '2027-01-18',
			}),
		(error: unknown) => {
			assert.ok(error instanceof ErroValidacao)
			assert.match(error.campos.nome ?? '', /80 caracteres/)
			return true
		},
	)
})

test('criarSprint revalida o período e nada grava na recusa', () => {
	const quadro = store()
	const antes = ids(quadro.listarSprints(ana, {}))

	assert.throws(
		() =>
			quadro.criarSprint(ana, {
				nome: 'Período inválido',
				inicioPlanejado: '2027-13-01',
				fimPlanejado: '2027-01-18',
			}),
		(error: unknown) => {
			assert.ok(error instanceof ErroValidacao)
			assert.deepEqual(Object.keys(error.campos), ['inicioPlanejado'])
			return true
		},
	)
	assert.throws(
		() =>
			quadro.criarSprint(ana, {
				nome: 'Período inválido',
				inicioPlanejado: '2027-01-04',
				fimPlanejado: '',
			}),
		(error: unknown) => {
			assert.ok(error instanceof ErroValidacao)
			assert.deepEqual(Object.keys(error.campos), ['fimPlanejado'])
			return true
		},
	)
	assert.throws(
		() =>
			quadro.criarSprint(ana, {
				nome: 'Período invertido',
				inicioPlanejado: '2027-01-18',
				fimPlanejado: '2027-01-04',
			}),
		(error: unknown) => {
			assert.ok(error instanceof ErroValidacao)
			assert.match(error.campos.fimPlanejado ?? '', /anterior ao início/)
			return true
		},
	)
	assert.throws(
		() =>
			quadro.criarSprint(ana, {
				nome: '',
				inicioPlanejado: 'x',
				fimPlanejado: 'y',
			}),
		(error: unknown) => {
			assert.ok(error instanceof ErroValidacao)
			assert.deepEqual(Object.keys(error.campos).sort(), [
				'fimPlanejado',
				'inicioPlanejado',
				'nome',
			])
			return true
		},
	)

	assert.deepEqual(
		ids(quadro.listarSprints(ana, {})),
		antes,
		'nenhuma recusa criou Sprint',
	)
})

test('criarSprint é exclusivo de Capitão e Gestor', () => {
	const quadro = store()
	const entrada = {
		nome: 'Sprint sem permissão',
		inicioPlanejado: '2027-01-04',
		fimPlanejado: '2027-01-18',
	}
	for (const ator of semComando)
		assert.throws(
			() => quadro.criarSprint(ator, entrada),
			(error: unknown) => recusa(error, ErroPermissao, [/criar Sprints/]),
			`${ator.perfil} não cria Sprint`,
		)
	// sem identidade a recusa é de identidade, não de capacidade do perfil
	assert.throws(
		() => quadro.criarSprint(null, entrada),
		(error: unknown) => recusa(error, ErroPermissao, [/identidade atual/]),
	)
	// a validação do campo não atropela a recusa de permissão
	assert.throws(
		() => quadro.criarSprint(diego, { ...entrada, nome: '' }),
		(error: unknown) => recusa(error, ErroPermissao, [/criar Sprints/]),
	)
	assert.equal(quadro.listarSprints(ana, {}).length, 4)
})

test('editarSprint permite ajustar a Sprint planejada', () => {
	const quadro = store()
	const editada = quadro.editarSprint(ana, 'spr-2026-3', {
		nome: 'Sprint 2026.3 revisada',
		objetivo: 'Validar o conjunto motopropulsor.',
		inicioPlanejado: '2026-12-14',
		fimPlanejado: '2026-12-28',
	})
	assert.equal(editada.nome, 'Sprint 2026.3 revisada')
	assert.equal(editada.objetivo, 'Validar o conjunto motopropulsor.')
	assert.equal(editada.inicioPlanejado, '2026-12-14')
	assert.equal(editada.fimPlanejado, '2026-12-28')
	assert.equal(editada.situacao, 'planejada')
	assert.equal(editada.inicioEfetivo, null)
	assert.equal(editada.fimEfetivo, null)
	assert.equal(
		quadro.obterSprint(ana, 'spr-2026-3').nome,
		'Sprint 2026.3 revisada',
		'a edição fica gravada',
	)

	// edição parcial mantém o que não foi enviado
	const soNome = quadro.editarSprint(bruno, 'spr-2026-3', {
		nome: '  Só o nome  ',
	})
	assert.equal(soNome.nome, 'Só o nome')
	assert.equal(soNome.inicioPlanejado, '2026-12-14')
	assert.equal(soNome.fimPlanejado, '2026-12-28')
	assert.deepEqual(
		quadro.editarSprint(ana, 'spr-2026-3', {}).nome,
		'Só o nome',
		'sem alteração apenas revalida e devolve a Sprint',
	)
})

test('editarSprint permite ajustes limitados na Sprint em andamento', () => {
	const quadro = store()
	assert.throws(
		() => quadro.editarSprint(ana, 'spr-2026-1', { nome: 'Reescrita' }),
		(error: unknown) => recusa(error, ErroConflito, [/imutáveis/]),
	)
	const atualizada = quadro.editarSprint(ana, 'spr-2026-2', {
		nome: 'Sprint 2026.2 revisada',
		objetivo: 'Fechar os testes de campo.',
		fimPlanejado: '2026-12-03',
	})
	assert.equal(atualizada.nome, 'Sprint 2026.2 revisada')
	assert.equal(atualizada.objetivo, 'Fechar os testes de campo.')
	assert.equal(atualizada.inicioPlanejado, '2026-11-16')
	assert.equal(atualizada.fimPlanejado, '2026-12-03')
	assert.throws(
		() =>
			quadro.editarSprint(ana, 'spr-2026-2', {
				inicioPlanejado: '2026-11-17',
			}),
		(error: unknown) =>
			recusa(error, ErroValidacao, [
				/início planejado não pode ser alterado/,
			]),
	)
	assert.equal(quadro.obterSprint(ana, 'spr-2026-1').nome, 'Sprint 2026.1')
	assert.equal(
		quadro.obterSprint(ana, 'spr-2026-2').nome,
		'Sprint 2026.2 revisada',
	)

	// sem identidade ou sem permissão a recusa vem antes do conflito de situação
	assert.throws(
		() => quadro.editarSprint(null, 'spr-2026-1', { nome: 'X' }),
		(error: unknown) => recusa(error, ErroPermissao),
	)
	for (const ator of semComando)
		assert.throws(
			() => quadro.editarSprint(ator, 'spr-2026-1', { nome: 'X' }),
			(error: unknown) =>
				recusa(error, ErroPermissao, [/editar Sprints/]),
			`${ator.perfil} não edita Sprint encerrada`,
		)
	assert.throws(
		() => quadro.editarSprint(ana, 'spr-inexistente', { nome: 'X' }),
		(error: unknown) => recusa(error, ErroConflito, [/não foi encontrada/]),
	)
})

test('editarSprint revalida nome e período antes de gravar', () => {
	const quadro = store()
	const antes = quadro.obterSprint(ana, 'spr-2026-3')
	for (const alteracoes of [
		{ nome: '' },
		{ nome: '   ' },
		{ nome: 'N'.repeat(NOME_SPRINT_MAXIMO + 1) },
		{ inicioPlanejado: '2026-13-01' },
		{ fimPlanejado: 'data torta' },
		{ inicioPlanejado: '2026-12-28', fimPlanejado: '2026-12-14' },
	]) {
		assert.throws(
			() => quadro.editarSprint(ana, 'spr-2026-3', alteracoes),
			(error: unknown) => {
				assert.ok(error instanceof ErroValidacao)
				assert.ok(Object.keys(error.campos).length > 0)
				for (const campo of Object.keys(error.campos))
					assert.ok(
						['nome', 'inicioPlanejado', 'fimPlanejado'].includes(
							campo,
						),
						`campo inesperado ${campo}`,
					)
				return true
			},
			`${JSON.stringify(alteracoes)} não pode editar a Sprint`,
		)
	}
	const depois = quadro.obterSprint(ana, 'spr-2026-3')
	assert.equal(depois.nome, antes.nome)
	assert.equal(depois.inicioPlanejado, antes.inicioPlanejado)
	assert.equal(depois.fimPlanejado, antes.fimPlanejado)
})

test('iniciarSprint exige confirmação explícita antes do conflito', () => {
	const quadro = store()
	// a semente tem a Sprint 2026.2 em andamento: sem confirmação a recusa é de
	// validação, nunca o conflito de outra Sprint ativa
	for (const confirmacao of [
		{ confirmado: false },
		{},
		undefined as never,
		null as never,
		{ confirmado: 'sim' as never },
		{ confirmado: 1 as never },
	]) {
		assert.throws(
			() => quadro.iniciarSprint(ana, 'spr-2026-3', confirmacao),
			(error: unknown) => {
				assert.ok(error instanceof ErroValidacao)
				assert.deepEqual(error.campos, {
					confirmacao: 'Confirme o início da Sprint.',
				})
				return true
			},
			`${JSON.stringify(confirmacao)} não pode iniciar a Sprint`,
		)
	}
	assert.equal(quadro.obterSprint(ana, 'spr-2026-3').situacao, 'planejada')
	assert.equal(quadro.obterSprint(ana, 'spr-2026-3').inicioEfetivo, null)
})

test('iniciarSprint recusa situação imutável antes da confirmação', () => {
	const quadro = store()
	assert.throws(
		() => quadro.iniciarSprint(ana, 'spr-2026-2', { confirmado: false }),
		(error: unknown) =>
			recusa(error, ErroConflito, [/já está em andamento/]),
		'Sprint em andamento é conflito, não falta de confirmação',
	)
	assert.throws(
		() => quadro.iniciarSprint(ana, 'spr-2026-1', { confirmado: true }),
		(error: unknown) => recusa(error, ErroConflito, [/imutáveis/]),
	)
	assert.throws(
		() =>
			quadro.iniciarSprint(ana, 'spr-inexistente', { confirmado: true }),
		(error: unknown) => recusa(error, ErroConflito, [/não foi encontrada/]),
	)
	assert.equal(quadro.obterSprint(ana, 'spr-2026-1').situacao, 'encerrada')
	assert.equal(quadro.obterSprint(ana, 'spr-2026-2').situacao, 'em-andamento')
})

test('iniciarSprint conflita com a Sprint que já está em andamento', () => {
	const quadro = store()
	for (const ator of comComando)
		assert.throws(
			() =>
				quadro.iniciarSprint(ator, 'spr-2026-3', { confirmado: true }),
			(error: unknown) => {
				assert.ok(error instanceof ErroConflito)
				assert.match(error.message, /Sprint 2026\.2/)
				assert.match(error.message, /já está em andamento/)
				return true
			},
			`${ator.perfil} não inicia com outra ativa`,
		)
	assert.equal(quadro.obterSprint(ana, 'spr-2026-3').situacao, 'planejada')
	assert.equal(quadro.obterSprint(ana, 'spr-2026-2').situacao, 'em-andamento')
})

test('iniciarSprint sem outra ativa grava apenas o início efetivo', () => {
	const quadro = storeSemSprintAndando()
	const antes = quadro.obterSprint(ana, 'spr-2026-3')
	assert.equal(antes.situacao, 'planejada')
	assert.equal(quadro.opcoesQuadro(ana).sprint, null)

	const iniciada = quadro.iniciarSprint(ana, 'spr-2026-3', {
		confirmado: true,
	})
	assert.equal(iniciada.situacao, 'em-andamento')
	const inicio = iniciada.inicioEfetivo as string
	assert.equal(inicio, AGORA)
	assert.equal(iniciada.fimEfetivo, null)
	// é um instante ISO completo, não uma data aaaa-mm-dd
	assert.match(inicio, /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z$/)
	assert.equal(new Date(inicio).toISOString(), inicio)

	assert.equal(iniciada.nome, antes.nome)
	assert.equal(iniciada.inicioPlanejado, antes.inicioPlanejado)
	assert.equal(iniciada.fimPlanejado, antes.fimPlanejado)
	assert.deepEqual(
		iniciada.atividades,
		antes.atividades,
		'iniciar não cria nem remove Alocação',
	)
	// a Sprint em andamento passa a ser o contexto do Quadro
	assert.equal(quadro.opcoesQuadro(ana).sprint?.id, 'spr-2026-3')
	assert.equal(quadro.obterSprint(ana, 'spr-2026-3').inicioEfetivo, AGORA)
	// e a partir daqui iniciar outra é conflito
	assert.throws(
		() => quadro.iniciarSprint(bruno, 'spr-2026-4', { confirmado: true }),
		(error: unknown) =>
			recusa(error, ErroConflito, [/já está em andamento/]),
	)
})

test('iniciarSprint é exclusivo de Capitão e Gestor', () => {
	const quadro = storeSemSprintAndando()
	for (const ator of semComando)
		assert.throws(
			() =>
				quadro.iniciarSprint(ator, 'spr-2026-3', { confirmado: true }),
			(error: unknown) =>
				recusa(error, ErroPermissao, [/iniciar Sprints/]),
			`${ator.perfil} não inicia Sprint`,
		)
	assert.throws(
		() => quadro.iniciarSprint(null, 'spr-2026-3', { confirmado: true }),
		(error: unknown) => recusa(error, ErroPermissao, [/identidade atual/]),
		'sem identidade a recusa vem antes da confirmação',
	)
	// a permissão é checada antes da situação e da confirmação
	assert.throws(
		() => quadro.iniciarSprint(joao, 'spr-2026-1', { confirmado: false }),
		(error: unknown) => recusa(error, ErroPermissao, [/iniciar Sprints/]),
	)
	assert.equal(quadro.obterSprint(ana, 'spr-2026-3').situacao, 'planejada')
	assert.equal(quadro.obterSprint(ana, 'spr-2026-3').inicioEfetivo, null)
})

test('alocarAtividade tira do Backlog e põe na Sprint em um passo', () => {
	const quadro = store()
	assert.ok(
		quadro
			.listar(ana, {})
			.some((item) => item.id === 'atv-sprint-mapa-fixacoes'),
		'a candidata começa no Backlog',
	)
	assert.equal(sprintDe(quadro, ana, 'spr-2026-3')?.totalAtividades, 0)

	const detalhe = quadro.alocarAtividade(
		ana,
		'spr-2026-3',
		'atv-sprint-mapa-fixacoes',
	)
	assert.ok(
		detalhe.atividades.some(
			(item) => item.id === 'atv-sprint-mapa-fixacoes',
		),
		'o próprio retorno já traz a atividade alocada',
	)
	assert.equal(
		quadro
			.listar(ana, {})
			.some((item) => item.id === 'atv-sprint-mapa-fixacoes'),
		false,
		'alocar tira a atividade do Backlog',
	)
	assert.ok(
		quadro
			.listarQuadro(ana, {})
			.some((item) => item.id === 'atv-sprint-mapa-fixacoes'),
		'alocar põe a atividade no Quadro',
	)

	const alocada = quadro.obter(ana, 'atv-sprint-mapa-fixacoes')
	assert.equal(alocada.alocacao?.sprintId, 'spr-2026-3')
	assert.equal(alocada.sprint?.id, 'spr-2026-3')
	assert.equal(alocada.atualizadaEm, AGORA)
	assert.equal(alocada.estado, 'nao-iniciada', 'alocar não muda o estado')
	assert.equal(sprintDe(quadro, ana, 'spr-2026-3')?.totalAtividades, 1)

	assert.throws(
		() =>
			quadro.alocarAtividade(
				ana,
				'spr-2026-4',
				'atv-sprint-mapa-fixacoes',
			),
		(error: unknown) => recusa(error, ErroConflito, [/Alocação vigente/]),
		'uma atividade só tem uma Alocação vigente',
	)
})

test('alocarAtividade funciona na Sprint planejada e na em andamento', () => {
	const quadro = store()
	const planejada = quadro.alocarAtividade(
		ana,
		'spr-2026-3',
		'atv-sprint-cronograma-fabricacao',
	)
	assert.ok(
		planejada.atividades.some(
			(item) => item.id === 'atv-sprint-cronograma-fabricacao',
		),
	)

	const emAndamento = quadro.alocarAtividade(
		bruno,
		'spr-2026-2',
		'atv-sprint-homologar-sensores',
	)
	assert.ok(
		emAndamento.atividades.some(
			(item) => item.id === 'atv-sprint-homologar-sensores',
		),
		'a Sprint ativa aceita Alocação',
	)
	assert.equal(emAndamento.situacao, 'em-andamento')
	assert.equal(
		quadro.obterQuadro(ana, 'atv-sprint-homologar-sensores').sprint?.id,
		'spr-2026-2',
	)
})

test('alocarAtividade recusa Sprint encerrada, arquivada e já alocada', () => {
	const quadro = store()
	assert.throws(
		() =>
			quadro.alocarAtividade(
				ana,
				'spr-2026-1',
				'atv-sprint-mapa-fixacoes',
			),
		(error: unknown) =>
			recusa(error, ErroConflito, [/Sprints encerradas são imutáveis/]),
	)
	assert.throws(
		() => quadro.alocarAtividade(ana, 'spr-2026-3', 'atv-bateria-antiga'),
		(error: unknown) =>
			recusa(error, ErroConflito, [/arquivadas não podem ser alocadas/]),
	)
	assert.throws(
		() => quadro.alocarAtividade(ana, 'spr-2026-3', 'atv-quadro-suspensao'),
		(error: unknown) =>
			recusa(error, ErroConflito, [/já possui uma Alocação/]),
	)
	assert.throws(
		() =>
			quadro.alocarAtividade(
				ana,
				'spr-inexistente',
				'atv-sprint-mapa-fixacoes',
			),
		(error: unknown) =>
			recusa(error, ErroConflito, [/A Sprint não foi encontrada/]),
	)
	assert.throws(
		() => quadro.alocarAtividade(ana, 'spr-2026-3', 'atv-inexistente'),
		(error: unknown) =>
			recusa(error, ErroConflito, [/A atividade não foi encontrada/]),
	)
	assert.equal(sprintDe(quadro, ana, 'spr-2026-3')?.totalAtividades, 0)
})

test('retirada revalida prazo, Fibonacci e Responsável ativo antes da transferência', () => {
	for (const alteracoes of [{ prazo: null }, { estimativa: null }]) {
		const quadro = store()
		const id = 'atv-sprint-mapa-fixacoes'
		quadro.alocarAtividade(ana, 'spr-2026-2', id)
		quadro.editar(ana, id, alteracoes)
		const antes = quadro.obter(ana, id)
		assert.throws(
			() =>
				quadro.retirarAtividade(ana, 'spr-2026-2', id, {
					motivo: 'Transferir para a próxima Sprint.',
					destino: { tipo: 'sprint', sprintId: 'spr-2026-3' },
				}),
			(error: unknown) => error instanceof ErroValidacao,
		)
		assert.equal(quadro.obter(ana, id).alocacao?.sprintId, 'spr-2026-2')
		assert.equal(quadro.obter(ana, id).prazo, antes.prazo)
		assert.equal(quadro.obter(ana, id).estimativa, antes.estimativa)
	}

	const equipe = fonte()
	const quadro = storeComFonte(equipe)
	const id = 'atv-sprint-mapa-fixacoes'
	quadro.alocarAtividade(ana, 'spr-2026-2', id)
	equipe.integrantes.find((item) => item.id === 'diego')!.ativo = false
	assert.throws(
		() =>
			quadro.retirarAtividade(ana, 'spr-2026-2', id, {
				motivo: 'Transferir para a próxima Sprint.',
				destino: { tipo: 'sprint', sprintId: 'spr-2026-3' },
			}),
		(error: unknown) => error instanceof ErroValidacao,
	)
	assert.equal(quadro.obter(ana, id).alocacao?.sprintId, 'spr-2026-2')
	quadro.retirarAtividade(ana, 'spr-2026-2', id, {
		motivo: 'Voltar ao Backlog enquanto o responsável está indisponível.',
		destino: { tipo: 'backlog' },
	})
	assert.equal(quadro.obter(ana, id).alocacao, null)
})

test('retirada de atividade concluída e encerramento de Sprint planejada são recusados', () => {
	const quadro = store()
	assert.throws(
		() =>
			quadro.retirarAtividade(ana, 'spr-2026-2', 'atv-quadro-freio', {
				motivo: 'Não deve remover trabalho concluído.',
				destino: { tipo: 'backlog' },
			}),
		(error: unknown) => recusa(error, ErroConflito, [/concluídas/]),
	)
	assert.throws(
		() =>
			quadro.encerrarSprint(ana, 'spr-2026-3', {
				confirmado: true,
				destinos: {},
			}),
		(error: unknown) => recusa(error, ErroConflito, [/em andamento/]),
	)
	assert.equal(quadro.obterSprint(ana, 'spr-2026-3').situacao, 'planejada')
})

test('encerramento valida todas as transferências antes de gravar qualquer destino', () => {
	const quadro = store()
	const pendencias = quadro.listarPendencias(ana, 'spr-2026-2')
	const semPrazo = pendencias[0].atividade.id
	quadro.editar(ana, semPrazo, { prazo: null })
	const destinos: Record<
		string,
		{ tipo: 'backlog' } | { tipo: 'sprint'; sprintId: string }
	> = Object.fromEntries(
		pendencias.map(({ atividade }) => [atividade.id, { tipo: 'backlog' }]),
	)
	destinos[semPrazo] = { tipo: 'sprint', sprintId: 'spr-2026-3' }

	assert.throws(
		() =>
			quadro.encerrarSprint(ana, 'spr-2026-2', {
				confirmado: true,
				destinos,
			}),
		(error: unknown) => error instanceof ErroValidacao,
	)
	assert.equal(quadro.obterSprint(ana, 'spr-2026-2').situacao, 'em-andamento')
	for (const { atividade } of pendencias)
		assert.equal(
			quadro.obter(ana, atividade.id).alocacao?.sprintId,
			'spr-2026-2',
			'nenhuma alocação mudou antes de todas as validações passarem',
		)
})

test('alocarAtividade aponta nos campos o impedimento da Alocação', () => {
	const quadro = store()
	const casos: [string, string[]][] = [
		['atv-calibrar-sensores', ['prazo']],
		['atv-sprint-orcamento-rodas', ['estimativa']],
		['atv-sprint-embreagem', ['responsavelIds']],
		[
			'atv-fornecedores-parafusos',
			['prazo', 'estimativa', 'responsavelIds'],
		],
	]
	for (const [atividadeId, chaves] of casos) {
		assert.throws(
			() => quadro.alocarAtividade(ana, 'spr-2026-3', atividadeId),
			(error: unknown) => {
				assert.ok(error instanceof ErroValidacao)
				assert.match(
					error.message,
					/não atende aos requisitos de Alocação/,
				)
				assert.deepEqual(
					Object.keys(error.campos).sort(),
					[...chaves].sort(),
				)
				return true
			},
			`${atividadeId} não pode ser alocada`,
		)
		assert.equal(
			quadro
				.obterSprint(ana, 'spr-2026-3')
				.atividades.some((item) => item.id === atividadeId),
			false,
		)
		assert.ok(
			quadro.listar(ana, {}).some((item) => item.id === atividadeId),
			`${atividadeId} continua no Backlog`,
		)
	}
})

test('o impedimento de responsável é reportado como responsavelIds', () => {
	const quadro = store()
	const atividade = quadro.obter(ana, 'atv-sprint-embreagem')
	const impedimentos = impedimentosAlocacao(atividade)
	assert.deepEqual(
		impedimentos.map((item) => item.campo),
		['responsavel'],
		'a regra nomeia o impedimento como `responsavel`',
	)

	assert.throws(
		() => quadro.alocarAtividade(ana, 'spr-2026-3', 'atv-sprint-embreagem'),
		(error: unknown) => {
			assert.ok(error instanceof ErroValidacao)
			// o store traduz para o campo do formulário: não espelha o nome da regra
			assert.equal(error.campos.responsavelIds, impedimentos[0].mensagem)
			assert.equal(error.campos.responsavel, undefined)
			return true
		},
	)
})

test('alocarAtividade é exclusivo de Capitão e Gestor', () => {
	const quadro = store()
	for (const ator of semComando)
		assert.throws(
			() =>
				quadro.alocarAtividade(
					ator,
					'spr-2026-3',
					'atv-sprint-mapa-fixacoes',
				),
			(error: unknown) =>
				recusa(error, ErroPermissao, [/alocar atividades em Sprints/]),
			`${ator.perfil} não aloca`,
		)
	assert.throws(
		() =>
			quadro.alocarAtividade(
				null,
				'spr-2026-3',
				'atv-sprint-mapa-fixacoes',
			),
		(error: unknown) => recusa(error, ErroPermissao, [/identidade atual/]),
	)
	// a capacidade vem antes da situação da Sprint e da visibilidade da atividade
	assert.throws(
		() =>
			quadro.alocarAtividade(
				diego,
				'spr-2026-1',
				'atv-sprint-mapa-fixacoes',
			),
		(error: unknown) => recusa(error, ErroPermissao),
	)
	assert.equal(sprintDe(quadro, ana, 'spr-2026-3')?.totalAtividades, 0)
})

test('quem pode alocar enxerga toda atividade, de qualquer subsistema', () => {
	const quadro = store()
	// Capitão e Gestor são os únicos perfis com a capacidade de alocar e, para
	// eles, toda atividade é visível: a guarda de visibilidade não chega a
	// bloquear uma Alocação no modo demonstrativo.
	for (const ator of comComando) {
		const alocada = quadro.alocarAtividade(
			ator,
			'spr-2026-3',
			'atv-sprint-homologar-sensores',
		)
		assert.ok(
			alocada.atividades.some(
				(item) => item.id === 'atv-sprint-homologar-sensores',
			),
			`${ator.perfil} aloca atividade de outro subsistema`,
		)
		quadro.restaurar()
	}
})

test('listarSprints recorta a lista conforme as atividades visíveis ao perfil', () => {
	const quadro = store()
	assert.deepEqual(ids(quadro.listarSprints(ana, {})), [
		'spr-2026-2',
		'spr-2026-3',
		'spr-2026-4',
		'spr-2026-1',
	])
	for (const ator of comComando)
		assert.deepEqual(
			ids(quadro.listarSprints(ator, {})),
			['spr-2026-2', 'spr-2026-3', 'spr-2026-4', 'spr-2026-1'],
			`${ator.perfil} vê todas as Sprints`,
		)
	for (const ator of semComando) {
		const visiveis = quadro.listarSprints(ator, {})
		assert.ok(
			!visiveis.some((sprint) =>
				['spr-2026-3', 'spr-2026-4'].includes(sprint.id),
			),
			`${ator.perfil} não vê Sprints sem atividades visíveis`,
		)
		assert.ok(
			visiveis.every((sprint) => sprint.totalAtividades > 0),
			`${ator.perfil} recebe somente Sprints com atividades visíveis`,
		)
	}
	assert.throws(
		() => quadro.listarSprints(null, {}),
		(error: unknown) => recusa(error, ErroPermissao),
	)
})

test('a contagem de atividades da listagem segue a visibilidade do perfil', () => {
	const quadro = store()
	assert.deepEqual(
		quadro
			.listarSprints(ana, {})
			.map((item) => [item.id, item.totalAtividades] as const),
		[
			['spr-2026-2', 6],
			['spr-2026-3', 0],
			['spr-2026-4', 0],
			['spr-2026-1', 1],
		],
	)
	assert.deepEqual(
		quadro
			.listarSprints(elisa, {})
			.map((item) => [item.id, item.totalAtividades] as const),
		[['spr-2026-2', 4]],
		'o Membro conta só o que vê',
	)
	assert.equal(
		quadro.listarSprints(joao, {}).find((i) => i.id === 'spr-2026-2')
			?.totalAtividades,
		6,
		'o Orientador vê as atividades dos subsistemas ativos',
	)
})

test('listarSprints filtra por situação e por busca', () => {
	const quadro = store()
	assert.deepEqual(
		ids(quadro.listarSprints(ana, { situacao: 'planejada' })),
		['spr-2026-3', 'spr-2026-4'],
	)
	assert.deepEqual(
		ids(quadro.listarSprints(ana, { situacao: 'em-andamento' })),
		['spr-2026-2'],
	)
	assert.deepEqual(
		ids(quadro.listarSprints(ana, { situacao: 'encerrada' })),
		['spr-2026-1'],
	)
	assert.deepEqual(ids(quadro.listarSprints(ana, { busca: '2026.3' })), [
		'spr-2026-3',
	])
	assert.deepEqual(
		ids(quadro.listarSprints(ana, { busca: 'SPRINT 2026' })),
		['spr-2026-2', 'spr-2026-3', 'spr-2026-4', 'spr-2026-1'],
		'a busca ignora caixa e acentos',
	)
	assert.deepEqual(
		ids(quadro.listarSprints(ana, { busca: '   ' })),
		ids(quadro.listarSprints(ana, {})),
		'busca em branco equivale a nenhuma busca',
	)
	assert.deepEqual(
		ids(quadro.listarSprints(ana, { busca: 'inexistente' })),
		[],
	)
	assert.deepEqual(
		ids(
			quadro.listarSprints(ana, {
				situacao: 'planejada',
				busca: '2026.4',
			}),
		),
		['spr-2026-4'],
		'os dois filtros se somam',
	)
	assert.deepEqual(
		ids(
			quadro.listarSprints(ana, { situacao: 'planejada', busca: '2027' }),
		),
		[],
		'a busca vale sobre o nome, não sobre as datas planejadas',
	)
	assert.deepEqual(
		ids(
			quadro.listarSprints(ana, {
				situacao: 'encerrada',
				busca: '2026.2',
			}),
		),
		[],
		'filtros contraditórios devolvem lista vazia',
	)
})

test('obterSprint traz as atividades alocadas na ordem do Quadro', () => {
	const quadro = store()
	const detalhe = quadro.obterSprint(ana, 'spr-2026-2')
	assert.equal(detalhe.id, 'spr-2026-2')
	assert.equal(detalhe.situacao, 'em-andamento')
	assert.deepEqual(ids(detalhe.atividades), [
		'atv-quadro-suspensao',
		'atv-quadro-telemetria',
		'atv-quadro-carenagem',
		'atv-quadro-chicote',
		'atv-quadro-bancada',
		'atv-quadro-freio',
	])
	for (const atividade of detalhe.atividades) {
		assert.equal(atividade.sprint?.id, 'spr-2026-2')
		assert.equal(atividade.arquivada, false)
		assert.deepEqual(Object.keys(atividade.capacidades).sort(), [
			'arquivar',
			'atualizarAndamento',
			'editar',
			'reabrir',
		])
	}

	assert.deepEqual(
		ids(quadro.obterSprint(elisa, 'spr-2026-2').atividades),
		[
			'atv-quadro-suspensao',
			'atv-quadro-carenagem',
			'atv-quadro-chicote',
			'atv-quadro-freio',
		],
		'o detalhe é recortado pela visibilidade do perfil',
	)
	assert.deepEqual(quadro.obterSprint(ana, 'spr-2026-3').atividades, [])
	assert.equal(
		quadro.obterSprint(ana, 'spr-2026-1').atividades[0].sprint?.situacao,
		'encerrada',
	)
	assert.throws(
		() => quadro.obterSprint(ana, 'spr-inexistente'),
		(error: unknown) => recusa(error, ErroConflito, [/não foi encontrada/]),
	)
	assert.throws(
		() => quadro.obterSprint(null, 'spr-2026-2'),
		(error: unknown) => recusa(error, ErroPermissao),
	)
})

test('arquivar a atividade sai do detalhe da Sprint e da contagem', () => {
	const quadro = store()
	assert.equal(quadro.obterSprint(ana, 'spr-2026-2').atividades.length, 6)
	quadro.arquivar(
		ana,
		'atv-quadro-bancada',
		'Escopo absorvido pela bancada nova',
	)
	const detalhe = quadro.obterSprint(ana, 'spr-2026-2')
	assert.equal(
		detalhe.atividades.some((item) => item.id === 'atv-quadro-bancada'),
		false,
	)
	assert.equal(detalhe.atividades.length, 5)
	assert.equal(sprintDe(quadro, ana, 'spr-2026-2')?.totalAtividades, 5)
})

test('opcoesSprints restringe metadados por Sprints com atividade visível', () => {
	const quadro = store()
	const doCapitao = quadro.opcoesSprints(ana)
	assert.deepEqual(doCapitao.capacidades, {
		consultar: true,
		criar: true,
		editar: true,
		iniciar: true,
		alocar: true,
		retirar: true,
		encerrar: true,
	})
	assert.deepEqual(ids(doCapitao.sprints), [
		'spr-2026-2',
		'spr-2026-3',
		'spr-2026-4',
		'spr-2026-1',
	])
	assert.deepEqual(
		ids(doCapitao.disponiveis),
		['spr-2026-2', 'spr-2026-3', 'spr-2026-4'],
		'Sprint encerrada não aceita Alocação',
	)
	assert.deepEqual(quadro.opcoesSprints(joao).capacidades, {
		consultar: true,
		criar: false,
		editar: false,
		iniciar: false,
		alocar: false,
		retirar: false,
		encerrar: false,
	})
	assert.deepEqual(ids(quadro.opcoesSprints(elisa).sprints), ['spr-2026-2'])
	assert.deepEqual(ids(quadro.opcoesSprints(joao).sprints), [
		'spr-2026-2',
		'spr-2026-1',
	])
	assert.deepEqual(ids(quadro.listarSprints(elisa, {})), ['spr-2026-2'])
	assert.throws(
		() => quadro.obterSprint(elisa, 'spr-2026-1'),
		(error: unknown) => recusa(error, ErroPermissao),
		'Membro não pode consultar Sprint sem atividade visível',
	)
	assert.throws(
		() => quadro.obterSprint(joao, 'spr-2026-3'),
		(error: unknown) => recusa(error, ErroPermissao),
		'Orientador não pode consultar Sprint sem atividade visível',
	)
	assert.throws(
		() => quadro.obterResultado(elisa, 'spr-2026-1'),
		(error: unknown) => recusa(error, ErroPermissao),
		'Membro não pode consultar resultado de Sprint sem atividade visível',
	)
	assert.throws(
		() => quadro.opcoesSprints(null),
		(error: unknown) => recusa(error, ErroPermissao),
	)
})

test('resultado usa o destino e o prazo salvos na passagem', () => {
	const quadro = store()
	const atividadeId = 'atv-sprint-mapa-fixacoes'
	const prazoNaRetirada = quadro.obter(ana, atividadeId).prazo
	quadro.alocarAtividade(ana, 'spr-2026-2', atividadeId)
	quadro.retirarAtividade(ana, 'spr-2026-2', atividadeId, {
		motivo: 'Aguardar componente no Backlog.',
		destino: { tipo: 'backlog' },
	})
	quadro.editar(ana, atividadeId, { prazo: '2027-01-20' })
	quadro.alocarAtividade(ana, 'spr-2026-3', atividadeId)

	const item = quadro
		.obterResultado(ana, 'spr-2026-2')
		.itens.find((resultado) => resultado.atividadeId === atividadeId)!
	assert.deepEqual(item.passagens[0].destino, { tipo: 'backlog' })
	assert.equal(item.passagens[0].prazo, prazoNaRetirada)
	assert.equal(item.prazo, prazoNaRetirada)
	assert.deepEqual(item.destino, { tipo: 'backlog' })
})

test('falha simulada derruba apenas a próxima consulta de Sprints', () => {
	const quadro = store()
	quadro.simularFalhaNaProximaConsulta()
	assert.throws(
		() => quadro.listarSprints(ana, {}),
		/Não foi possível carregar as Sprints demonstrativas/,
	)
	assert.equal(quadro.listarSprints(ana, {}).length, 4)
	// o detalhe não é listagem: não gasta a bandeira
	quadro.simularFalhaNaProximaConsulta()
	assert.equal(quadro.obterSprint(ana, 'spr-2026-2').situacao, 'em-andamento')
	assert.throws(() => quadro.listarSprints(ana, {}), /Sprints demonstrativas/)
	assert.equal(quadro.listarSprints(ana, {}).length, 4)
})

test('a bandeira de falha é única e compartilhada entre as listagens', () => {
	let quadro = store()
	quadro.simularFalhaNaProximaConsulta()
	assert.throws(() => quadro.listar(ana, {}), /backlog demonstrativo/)
	assert.equal(
		quadro.listarSprints(ana, {}).length,
		4,
		'a bandeira já foi gasta',
	)

	quadro = store()
	quadro.simularFalhaNaProximaConsulta()
	assert.throws(() => quadro.listarQuadro(ana, {}), /quadro demonstrativo/)
	assert.equal(quadro.listarSprints(ana, {}).length, 4)

	quadro = store()
	quadro.simularFalhaNaProximaConsulta()
	assert.throws(() => quadro.listarSprints(ana, {}), /Sprints demonstrativas/)
	assert.ok(quadro.listar(ana, {}).length > 0)
	assert.ok(quadro.listarQuadro(ana, {}).length > 0)
})

test('restaurar devolve as Sprints e Alocações à semente', () => {
	const quadro = store()
	quadro.criarSprint(ana, {
		nome: 'Sprint temporária',
		inicioPlanejado: '2027-03-01',
		fimPlanejado: '2027-03-15',
	})
	quadro.alocarAtividade(ana, 'spr-2026-3', 'atv-sprint-mapa-fixacoes')
	quadro.editarSprint(ana, 'spr-2026-4', { nome: 'Renomeada' })
	quadro.restaurar()

	assert.deepEqual(ids(quadro.listarSprints(ana, {})), [
		'spr-2026-2',
		'spr-2026-3',
		'spr-2026-4',
		'spr-2026-1',
	])
	assert.equal(sprintDe(quadro, ana, 'spr-2026-3')?.totalAtividades, 0)
	assert.equal(quadro.obterSprint(ana, 'spr-2026-4').nome, 'Sprint 2026.4')
	assert.ok(
		quadro
			.listar(ana, {})
			.some((item) => item.id === 'atv-sprint-mapa-fixacoes'),
		'a Alocação criada volta para o Backlog',
	)
})
