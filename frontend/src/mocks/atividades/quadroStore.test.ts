import assert from 'node:assert/strict'
import test from 'node:test'
import { criarBacklogStore } from './backlogStore.ts'
import { createDemoStore } from '../equipeStore.ts'
import {
	ErroConflito,
	ErroPermissao,
	ErroValidacao,
} from '../../services/atividades/erros.ts'
import {
	MOTIVO_MAXIMO,
	transicaoPermitida,
} from '../../services/atividades/regras.ts'
import { ESTADOS_ATIVIDADE } from '../../services/atividades/tipos.ts'
import type {
	AtorBacklog,
	RegistroAndamento,
} from '../../services/atividades/tipos.ts'
import type { FonteEquipeBacklog } from './seed.ts'

/**
 * O store compartilhado é a autoridade do modo demonstrativo: Backlog e Quadro
 * enxergam o mesmo dado e a recusa acontece aqui, não na interface. Estas provas
 * fixam o contrato de que a tela de Quadro depende — motivo da reabertura, escopo
 * por perfil, imutabilidade do resultado de Sprint encerrada, integridade do
 * histórico e a fronteira entre as duas listas.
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
const isabela: AtorBacklog = {
	id: 'isabela',
	perfil: 'lider',
	subsistemaId: 'projeto',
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

function store() {
	return criarBacklogStore({
		fonteEquipe: fonte,
		agora: () => new Date(AGORA),
	})
}

const ids = (atividades: { id: string }[]) => atividades.map((item) => item.id)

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

/** Última entrada do histórico, já sabendo que o store a devolve aparada. */
function ultimo(atividade: { historico: RegistroAndamento[] }) {
	return atividade.historico.at(-1) as RegistroAndamento
}

test('reabrir sem motivo é recusado por validação e nada é gravado', () => {
	const quadro = store()
	const antes = quadro.obterQuadro(ana, 'atv-quadro-freio')
	assert.equal(antes.estado, 'concluida')

	for (const motivo of ['', '   ', '\n\t ']) {
		assert.throws(
			() =>
				quadro.transicionar(
					ana,
					'atv-quadro-freio',
					'em-andamento',
					motivo,
				),
			(error: unknown) => {
				assert.ok(error instanceof ErroValidacao)
				assert.equal(
					error.campos.motivo,
					'Informe o motivo da reabertura.',
				)
				return true
			},
			`motivo ${JSON.stringify(motivo)} não pode reabrir a atividade`,
		)
	}
	// o motivo só é exigido no caminho da reabertura: mover continua dispensando
	assert.equal(
		quadro.transicionar(ana, 'atv-quadro-suspensao', 'em-andamento').estado,
		'em-andamento',
	)

	const depois = quadro.obterQuadro(ana, 'atv-quadro-freio')
	assert.equal(depois.estado, 'concluida')
	assert.equal(depois.atualizadaEm, antes.atualizadaEm)
	assert.deepEqual(depois.historico, antes.historico)
})

test('motivo acima do limite é recusado e o limite exato é aceito aparado', () => {
	const quadro = store()
	assert.throws(
		() =>
			quadro.transicionar(
				ana,
				'atv-quadro-freio',
				'em-andamento',
				'a'.repeat(MOTIVO_MAXIMO + 1),
			),
		(error: unknown) => {
			assert.ok(error instanceof ErroValidacao)
			assert.match(error.campos.motivo ?? '', /1000 caracteres/)
			return true
		},
	)
	const recusada = quadro.obterQuadro(ana, 'atv-quadro-freio')
	assert.equal(recusada.estado, 'concluida')
	assert.equal(recusada.historico.length, 2)

	const reaberta = quadro.transicionar(
		ana,
		'atv-quadro-freio',
		'em-andamento',
		`   ${'a'.repeat(MOTIVO_MAXIMO)}   `,
	)
	assert.equal(reaberta.estado, 'em-andamento')
	assert.equal(ultimo(reaberta).motivo, 'a'.repeat(MOTIVO_MAXIMO))
	assert.equal(ultimo(reaberta).motivo?.length, MOTIVO_MAXIMO)
})

test('reabrir é exclusivo de Capitão, Gestor e do Líder do subsistema exclusivo', () => {
	const quadro = store()
	const motivo = 'Retrabalho apontado na inspeção.'

	for (const ator of [ana, bruno, diego]) {
		assert.equal(
			quadro.transicionar(
				ator,
				'atv-quadro-freio',
				'em-andamento',
				motivo,
			).estado,
			'em-andamento',
			`${ator.perfil} reabre a concluída`,
		)
		assert.equal(
			quadro.transicionar(ana, 'atv-quadro-freio', 'concluida').estado,
			'concluida',
		)
	}

	for (const ator of [isabela, gabriel, elisa, joao]) {
		assert.throws(
			() =>
				quadro.transicionar(
					ator,
					'atv-quadro-freio',
					'em-andamento',
					motivo,
				),
			(error: unknown) =>
				recusa(error, ErroPermissao, [
					/Reabrir uma atividade concluída/,
				]),
			`${ator.perfil} não reabre, mesmo com motivo válido`,
		)
	}
	assert.equal(
		quadro.obterQuadro(ana, 'atv-quadro-freio').estado,
		'concluida',
		'as recusas não reabriram a atividade',
	)
})

test('Capitão e Gestor movem qualquer atividade alocada', () => {
	const quadro = store()
	assert.equal(
		quadro.transicionar(ana, 'atv-quadro-suspensao', 'em-andamento').estado,
		'em-andamento',
	)
	assert.equal(
		quadro.transicionar(bruno, 'atv-quadro-carenagem', 'pausada').estado,
		'pausada',
		'o Gestor move até a atividade compartilhada',
	)
	assert.equal(
		quadro.transicionar(bruno, 'atv-quadro-chicote', 'em-andamento').estado,
		'em-andamento',
		'o Gestor retoma a pausada de outro subsistema',
	)
})

test('Líder move o que envolve o próprio subsistema e é recusado fora dele', () => {
	const quadro = store()
	assert.throws(
		() =>
			quadro.transicionar(diego, 'atv-quadro-telemetria', 'em-andamento'),
		(error: unknown) =>
			recusa(error, ErroPermissao, [/não pode atualizar o andamento/]),
		'o Líder do Chassi não move a atividade da Elétrica',
	)
	assert.equal(
		quadro.transicionar(gabriel, 'atv-quadro-telemetria', 'em-andamento')
			.estado,
		'em-andamento',
	)
	assert.throws(
		() => quadro.transicionar(diego, 'atv-quadro-telemetria', 'pausada'),
		(error: unknown) =>
			recusa(error, ErroPermissao, [/não pode atualizar o andamento/]),
		'a recusa independe do estado de destino',
	)
	assert.equal(
		quadro.transicionar(diego, 'atv-quadro-carenagem', 'pausada').estado,
		'pausada',
		'Líder envolvido na compartilhada pode movê-la',
	)
	assert.equal(
		quadro.obterQuadro(ana, 'atv-quadro-telemetria').estado,
		'em-andamento',
		'a recusa não desfaz o movimento do outro Líder',
	)
})

test('Membro move apenas a atividade da qual é responsável ativo', () => {
	const quadro = store()
	assert.equal(
		quadro.transicionar(elisa, 'atv-quadro-chicote', 'em-andamento').estado,
		'em-andamento',
		'a responsabilidade vale mesmo fora do subsistema do Membro',
	)
	assert.equal(
		quadro.transicionar(helena, 'atv-quadro-bancada', 'em-andamento')
			.estado,
		'em-andamento',
	)
	assert.throws(
		() => quadro.transicionar(elisa, 'atv-quadro-carenagem', 'pausada'),
		(error: unknown) =>
			recusa(error, ErroPermissao, [/não pode atualizar o andamento/]),
		'participar do subsistema sem ser responsável não basta',
	)
	assert.throws(
		() => quadro.transicionar(elisa, 'atv-quadro-bancada', 'concluida'),
		(error: unknown) =>
			recusa(error, ErroPermissao, [
				/não está disponível para o seu perfil/,
			]),
		'fora do escopo a recusa é de visibilidade, não de capacidade',
	)
})

test('Orientador consulta o quadro mas não move nada', () => {
	const quadro = store()
	const visiveis = quadro.listarQuadro(joao, {})
	assert.equal(visiveis.length, 7)
	assert.ok(
		visiveis.every(
			(atividade) =>
				!atividade.capacidades.atualizarAndamento &&
				!atividade.capacidades.reabrir,
		),
		'o Orientador recebe o quadro em modo consulta',
	)

	const estados = new Map(visiveis.map((item) => [item.id, item.estado]))
	for (const atividade of visiveis.filter(
		(item) => item.sprint?.situacao !== 'encerrada',
	)) {
		const destinos = ESTADOS_ATIVIDADE.filter((estado) =>
			transicaoPermitida(atividade.estado, estado),
		)
		assert.ok(destinos.length > 0)
		for (const estado of destinos) {
			assert.throws(
				() => quadro.transicionar(joao, atividade.id, estado, 'Motivo'),
				(error: unknown) => recusa(error, ErroPermissao),
				`Orientador não move ${atividade.id} para ${estado}`,
			)
		}
	}
	for (const [id, estado] of estados) {
		assert.equal(
			quadro.obterQuadro(ana, id).estado,
			estado,
			`nenhuma tentativa do Orientador mexeu em ${id}`,
		)
	}
	assert.equal(
		quadro.obterQuadro(ana, 'atv-quadro-chicote').estado,
		'pausada',
	)
})

test('sem identidade não há consulta nem comando no quadro', () => {
	const quadro = store()
	for (const tentativa of [
		() => quadro.opcoesQuadro(null),
		() => quadro.listarQuadro(null, {}),
		() => quadro.obterQuadro(null, 'atv-quadro-suspensao'),
		() => quadro.transicionar(null, 'atv-quadro-suspensao', 'em-andamento'),
	]) {
		assert.throws(tentativa, (error: unknown) =>
			recusa(error, ErroPermissao),
		)
	}
})

test('opções do quadro trazem capacidades, escopo e a Sprint em andamento', () => {
	const quadro = store()
	const doCapitao = quadro.opcoesQuadro(ana)
	assert.deepEqual(doCapitao.capacidades, {
		consultar: true,
		atualizarAndamento: true,
		reabrir: true,
	})
	assert.deepEqual(
		doCapitao.consulta.subsistemas.map((item) => item.id),
		['chassi', 'eletrica', 'projeto'],
		'somente subsistemas ativos alimentam os filtros',
	)
	assert.equal(doCapitao.consulta.responsaveis.length, 9)
	assert.equal(doCapitao.sprint?.id, 'spr-2026-2')
	assert.equal(doCapitao.sprint?.situacao, 'em-andamento')

	assert.deepEqual(quadro.opcoesQuadro(joao).capacidades, {
		consultar: true,
		atualizarAndamento: false,
		reabrir: false,
	})
	assert.deepEqual(
		quadro.opcoesQuadro(elisa).consulta.subsistemas.map((item) => item.id),
		['chassi'],
	)
	assert.deepEqual(
		quadro.opcoesQuadro(elisa).consulta.responsaveis.map((item) => item.id),
		['diego', 'elisa'],
	)
	assert.deepEqual(
		quadro.opcoesQuadro(joao).consulta.responsaveis.map((item) => item.id),
		['diego', 'elisa', 'gabriel', 'helena', 'isabela'],
		'o Orientador só vê pessoas de subsistemas ativos',
	)
})

test('a lista do quadro respeita o escopo do perfil e a ordem por estado', () => {
	const quadro = store()
	assert.deepEqual(ids(quadro.listarQuadro(ana, {})), [
		'atv-quadro-suspensao',
		'atv-quadro-telemetria',
		'atv-quadro-carenagem',
		'atv-quadro-bateria',
		'atv-quadro-chicote',
		'atv-quadro-bancada',
		'atv-quadro-freio',
	])
	assert.deepEqual(ids(quadro.listarQuadro(elisa, {})), [
		'atv-quadro-suspensao',
		'atv-quadro-carenagem',
		'atv-quadro-chicote',
		'atv-quadro-freio',
	])
	assert.deepEqual(ids(quadro.listarQuadro(helena, {})), [
		'atv-quadro-telemetria',
		'atv-quadro-bateria',
		'atv-quadro-chicote',
		'atv-quadro-bancada',
	])
	assert.equal(quadro.listarQuadro(gabriel, {}).length, 7)

	const itens = quadro.listarQuadro(ana, {})
	assert.ok(
		itens.every((atividade) => atividade.alocacao !== null),
		'o Quadro só lista atividade com Alocação vigente',
	)
	assert.equal(
		itens.some((atividade) => atividade.arquivada),
		false,
	)
	assert.ok(
		itens.every(
			(atividade) => Object.keys(atividade.capacidades).length === 4,
		),
		'cada item chega com as quatro capacidades resolvidas para o perfil',
	)
	assert.equal(
		quadro
			.listarQuadro(elisa, {})
			.every(
				(atividade) =>
					atividade.subsistemaIds.includes('chassi') ||
					atividade.responsaveis.some((p) => p.id === 'elisa'),
			),
		true,
	)
})

test('os filtros de subsistema e responsável valem sobre o quadro', () => {
	const quadro = store()
	assert.deepEqual(
		ids(quadro.listarQuadro(ana, { subsistemaId: 'eletrica' })),
		[
			'atv-quadro-telemetria',
			'atv-quadro-bateria',
			'atv-quadro-chicote',
			'atv-quadro-bancada',
		],
	)
	assert.deepEqual(
		ids(quadro.listarQuadro(ana, { responsavelId: 'isabela' })),
		['atv-quadro-carenagem', 'atv-quadro-bancada'],
	)
	assert.deepEqual(
		ids(
			quadro.listarQuadro(ana, {
				subsistemaId: 'eletrica',
				responsavelId: 'isabela',
			}),
		),
		['atv-quadro-bancada'],
	)
	assert.deepEqual(
		ids(quadro.listarQuadro(ana, { subsistemaId: 'financeiro' })),
		[],
		'filtro sem resultado devolve lista vazia',
	)
	assert.deepEqual(
		ids(quadro.listarQuadro(elisa, { subsistemaId: 'eletrica' })),
		['atv-quadro-chicote'],
		'o filtro não amplia o escopo do perfil',
	)
})

test('atividade da Sprint encerrada é somente leitura e preserva o resultado', () => {
	const quadro = store()
	const antes = quadro.obterQuadro(ana, 'atv-quadro-bateria')
	assert.equal(antes.sprint?.situacao, 'encerrada')
	assert.equal(antes.alocacao?.resultado, 'nao-concluida')
	assert.equal(antes.estado, 'pausada')

	for (const ator of [ana, bruno, gabriel, joao]) {
		for (const estado of ESTADOS_ATIVIDADE) {
			assert.throws(
				() =>
					quadro.transicionar(
						ator,
						'atv-quadro-bateria',
						estado,
						'Motivo',
					),
				(error: unknown) =>
					recusa(error, ErroConflito, [
						/resultado gravado no encerramento/,
					]),
				`${ator.perfil} não reescreve ${estado}`,
			)
		}
	}
	assert.throws(
		() => quadro.transicionar(elisa, 'atv-quadro-bateria', 'em-andamento'),
		(error: unknown) =>
			recusa(error, ErroPermissao, [
				/não está disponível para o seu perfil/,
			]),
		'fora do escopo a recusa vem antes da regra da Sprint',
	)

	const depois = quadro.obterQuadro(ana, 'atv-quadro-bateria')
	assert.equal(depois.alocacao?.resultado, 'nao-concluida')
	assert.equal(depois.estado, 'pausada')
	assert.equal(depois.atualizadaEm, antes.atualizadaEm)
	assert.deepEqual(depois.historico, antes.historico)
	const encerramento = depois.historico.find(
		(registro) => registro.contexto === 'encerramento-sprint',
	)
	assert.ok(encerramento, 'o registro do encerramento sobrevive')
	assert.equal(
		encerramento.para,
		'pausada',
		'o encerramento preserva o estado',
	)
	assert.equal(encerramento.resultado, 'nao-concluida')
	assert.equal(encerramento.autorNome, 'Bruno Lima')

	assert.deepEqual(
		quadro.obterQuadro(gabriel, 'atv-quadro-bateria').capacidades,
		{
			editar: true,
			arquivar: true,
			atualizarAndamento: false,
			reabrir: false,
		},
	)
})

test('transição aceita acrescenta exatamente um registro ao fim do histórico', () => {
	const quadro = store()
	const antes = quadro.obterQuadro(ana, 'atv-quadro-chicote')
	assert.deepEqual(ids(antes.historico), [
		'reg-chicote-inicio',
		'reg-chicote-pausa',
	])

	const atualizada = quadro.transicionar(
		elisa,
		'atv-quadro-chicote',
		'em-andamento',
	)
	assert.equal(atualizada.historico.length, antes.historico.length + 1)
	assert.deepEqual(
		atualizada.historico.slice(0, 2),
		antes.historico,
		'os registros anteriores mantêm ordem e conteúdo',
	)

	const registro = ultimo(atualizada)
	assert.equal(registro.de, 'pausada')
	assert.equal(registro.para, 'em-andamento')
	assert.equal(registro.autorId, 'elisa')
	assert.equal(registro.autorNome, 'Elisa Costa')
	assert.equal(registro.contexto, 'quadro')
	assert.equal(registro.em, AGORA)
	assert.equal(new Date(registro.em).toISOString(), registro.em)
	assert.equal(registro.motivo, undefined)
	assert.ok(registro.id)
	assert.equal(atualizada.estado, 'em-andamento')
	assert.equal(atualizada.atualizadaEm, AGORA)

	const segunda = quadro.transicionar(
		elisa,
		'atv-quadro-chicote',
		'concluida',
	)
	assert.equal(segunda.historico.length, 4)
	assert.notEqual(segunda.historico.at(-1)?.id, registro.id)
	assert.equal(segunda.historico.at(-1)?.de, 'em-andamento')
	assert.equal(segunda.historico.at(-1)?.para, 'concluida')
	assert.deepEqual(ids(segunda.historico).slice(0, 2), ids(antes.historico))
})

test('reabertura registrada conta o motivo e o autor no histórico', () => {
	const quadro = store()
	const reaberta = quadro.transicionar(
		ana,
		'atv-quadro-freio',
		'em-andamento',
		'Peça fora da tolerância medida na inspeção.',
	)
	const registro = ultimo(reaberta)
	assert.equal(registro.de, 'concluida')
	assert.equal(registro.para, 'em-andamento')
	assert.equal(registro.motivo, 'Peça fora da tolerância medida na inspeção.')
	assert.equal(registro.autorId, 'ana')
	assert.equal(registro.autorNome, 'Ana Ribeiro')
	assert.equal(reaberta.historico.length, 3)
	assert.equal(
		quadro.obter(ana, 'atv-quadro-freio').historico.length,
		3,
		'o Backlog lê o mesmo histórico',
	)
})

test('comando recusado não acrescenta histórico nem mexe em estado ou data', () => {
	const quadro = store()
	const antes = quadro.obterQuadro(ana, 'atv-quadro-carenagem')
	for (const tentativa of [
		() => quadro.transicionar(elisa, 'atv-quadro-carenagem', 'pausada'),
		() => quadro.transicionar(ana, 'atv-quadro-carenagem', 'nao-iniciada'),
		() => quadro.transicionar(ana, 'atv-quadro-carenagem', 'em-andamento'),
		() => quadro.transicionar(ana, 'atv-inexistente', 'em-andamento'),
		() =>
			quadro.transicionar(ana, 'atv-suspensao-dianteira', 'em-andamento'),
		() => quadro.transicionar(null, 'atv-quadro-carenagem', 'pausada'),
	]) {
		assert.throws(tentativa)
	}
	const depois = quadro.obterQuadro(ana, 'atv-quadro-carenagem')
	assert.equal(depois.estado, antes.estado)
	assert.equal(depois.atualizadaEm, antes.atualizadaEm)
	assert.deepEqual(depois.historico, antes.historico)
})

test('transição inválida e destino igual ao estado atual são conflito', () => {
	const quadro = store()
	assert.throws(
		() => quadro.transicionar(ana, 'atv-quadro-suspensao', 'concluida'),
		(error: unknown) => recusa(error, ErroConflito, [/Transição inválida/]),
	)
	assert.throws(
		() => quadro.transicionar(ana, 'atv-quadro-suspensao', 'pausada'),
		(error: unknown) => recusa(error, ErroConflito, [/Transição inválida/]),
	)
	assert.throws(
		() => quadro.transicionar(ana, 'atv-quadro-suspensao', 'nao-iniciada'),
		(error: unknown) =>
			recusa(error, ErroConflito, [/já está em Não iniciada/]),
	)
	assert.throws(
		() => quadro.transicionar(ana, 'atv-inexistente', 'em-andamento'),
		(error: unknown) => recusa(error, ErroConflito, [/não foi encontrada/]),
	)
	assert.throws(
		() => quadro.obterQuadro(ana, 'atv-inexistente'),
		(error: unknown) => recusa(error, ErroConflito, [/não foi encontrada/]),
	)
})

test('atividade sem Alocação vigente não está no Quadro', () => {
	const quadro = store()
	assert.throws(
		() => quadro.obterQuadro(ana, 'atv-suspensao-dianteira'),
		(error: unknown) => recusa(error, ErroConflito, [/Alocação vigente/]),
	)
	assert.equal(
		quadro
			.listarQuadro(ana, {})
			.some((item) => item.id === 'atv-suspensao-dianteira'),
		false,
	)
})

test('Backlog e Quadro são a mesma fonte: alocada some da lista de planejamento', () => {
	const quadro = store()
	const backlog = ids(quadro.listar(ana, { incluirArquivadas: true }))
	const board = ids(quadro.listarQuadro(ana, {}))

	assert.ok(board.includes('atv-quadro-suspensao'))
	assert.equal(backlog.includes('atv-quadro-suspensao'), false)
	assert.ok(backlog.includes('atv-suspensao-dianteira'))
	assert.equal(board.includes('atv-suspensao-dianteira'), false)
	assert.deepEqual(
		board.filter((id) => backlog.includes(id)),
		[],
		'as duas listas são disjuntas',
	)

	quadro.transicionar(ana, 'atv-quadro-suspensao', 'em-andamento')
	assert.equal(
		quadro.obter(ana, 'atv-quadro-suspensao').estado,
		'em-andamento',
		'o Backlog enxerga o estado escrito pelo Quadro',
	)
	assert.equal(
		quadro
			.listar(ana, { incluirArquivadas: true })
			.some((item) => item.id === 'atv-quadro-suspensao'),
		false,
		'mover no Quadro não devolve a atividade ao Backlog',
	)
})

test('arquivar no Backlog não ressuscita a atividade no Quadro', () => {
	const quadro = store()
	quadro.arquivar(ana, 'atv-calibrar-sensores', 'Fora do escopo da temporada')
	assert.equal(
		quadro
			.listarQuadro(ana, {})
			.some((item) => item.id === 'atv-calibrar-sensores'),
		false,
	)
	assert.equal(
		quadro
			.listar(ana, {})
			.some((item) => item.id === 'atv-calibrar-sensores'),
		false,
	)

	quadro.arquivar(
		ana,
		'atv-quadro-bancada',
		'Escopo absorvido pela bancada nova',
	)
	assert.equal(
		quadro
			.listarQuadro(ana, {})
			.some((item) => item.id === 'atv-quadro-bancada'),
		false,
		'arquivada sai do Quadro também para o Capitão',
	)
	assert.equal(
		quadro
			.listarQuadro(gabriel, {})
			.some((item) => item.id === 'atv-quadro-bancada'),
		false,
	)
	assert.equal(
		quadro
			.listar(ana, { incluirArquivadas: true })
			.some((item) => item.id === 'atv-quadro-bancada'),
		false,
		'arquivada com Alocação não volta para o Backlog',
	)
	assert.throws(
		() => quadro.transicionar(ana, 'atv-quadro-bancada', 'em-andamento'),
		(error: unknown) =>
			recusa(error, ErroConflito, [
				/arquivada e não faz parte do Quadro/,
			]),
		'arquivada é imutável no andamento',
	)
})

test('arquivada não se resolve pelo id no Quadro', () => {
	const quadro = store()
	quadro.arquivar(
		ana,
		'atv-quadro-bancada',
		'Escopo absorvido pela bancada nova',
	)
	const conflito = (error: unknown) =>
		recusa(error, ErroConflito, [/arquivada e não faz parte do Quadro/])

	assert.throws(
		() => quadro.obterQuadro(ana, 'atv-quadro-bancada'),
		conflito,
		'o id arquivado não é servido pelo detalhe do Quadro',
	)
	assert.throws(
		() => quadro.transicionar(ana, 'atv-quadro-bancada', 'em-andamento'),
		conflito,
		'o arquivamento vence a recusa por capacidade',
	)
})

test('falha simulada derruba apenas a próxima consulta do quadro', () => {
	const quadro = store()
	quadro.simularFalhaNaProximaConsulta()
	assert.throws(() => quadro.listarQuadro(ana, {}), /quadro demonstrativo/)
	assert.ok(quadro.listarQuadro(ana, {}).length > 0)
})

test('restaurar devolve o quadro ao estado da semente', () => {
	const quadro = store()
	quadro.transicionar(ana, 'atv-quadro-suspensao', 'em-andamento')
	quadro.transicionar(ana, 'atv-quadro-freio', 'em-andamento', 'Retrabalho')
	quadro.restaurar()

	const suspensao = quadro.obterQuadro(ana, 'atv-quadro-suspensao')
	assert.equal(suspensao.estado, 'nao-iniciada')
	assert.deepEqual(suspensao.historico, [])
	const freio = quadro.obterQuadro(ana, 'atv-quadro-freio')
	assert.equal(freio.estado, 'concluida')
	assert.equal(freio.historico.length, 2)
})
