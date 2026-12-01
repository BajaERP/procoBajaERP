import assert from 'node:assert/strict'
import test from 'node:test'
import {
	CAPACIDADES_QUADRO_NENHUMA,
	MOTIVO_MAXIMO,
	TRANSICOES_QUADRO,
	capacidadesCompletas,
	capacidadesDeAndamento,
	capacidadesQuadroPorPerfil,
	responsavelAtivo,
	rotuloTransicao,
	transicaoPermitida,
	transicoesDisponiveis,
} from './regras.ts'
import {
	ESTADOS_ATIVIDADE,
	type AtorBacklog,
	type EstadoAtividade,
	type OpcaoPessoa,
} from './tipos.ts'

/**
 * O Quadro é a única tela que muda o estado de trabalho de uma Atividade, então a
 * matriz de transições e as capacidades por perfil são contrato, não detalhe de
 * implementação. Aqui se fixa a superfície que a interface consulta; a recusa do
 * próprio store (autoridade no modo demonstrativo) está em `quadroStore.test.ts`.
 */

const pessoa = (
	id: string,
	nome: string,
	subsistemaId: string | null = 'chassi',
	ativo = true,
): OpcaoPessoa => ({ id, nome, subsistemaId, ativo })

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
const liderSemSubsistema: AtorBacklog = {
	id: 'rafael',
	perfil: 'lider',
	subsistemaId: null,
}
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
const visitante: AtorBacklog = {
	id: 'zeca',
	perfil: 'visitante' as never,
	subsistemaId: null,
}

interface Alvo {
	subsistemaIds: string[]
	arquivada: boolean
	responsaveis: OpcaoPessoa[]
	sprintEncerrada?: boolean
}

function alvo(overrides: Partial<Alvo> = {}): Alvo {
	return {
		subsistemaIds: ['chassi'],
		arquivada: false,
		responsaveis: [],
		...overrides,
	}
}

/** Transições descritas no domínio, por estado de origem. */
const MATRIZ: Record<EstadoAtividade, readonly EstadoAtividade[]> = {
	'nao-iniciada': ['em-andamento'],
	'em-andamento': ['pausada', 'concluida'],
	pausada: ['em-andamento'],
	concluida: ['em-andamento'],
}

const TUDO = { atualizarAndamento: true, reabrir: true }
const NADA = { atualizarAndamento: false, reabrir: false }

test('a matriz cobre os quatro estados e cada origem tem seu conjunto de transições', () => {
	assert.deepEqual(
		Object.keys(TRANSICOES_QUADRO).sort(),
		[...ESTADOS_ATIVIDADE].sort(),
	)
	assert.deepEqual(TRANSICOES_QUADRO['nao-iniciada'], [
		{ para: 'em-andamento', rotulo: 'Iniciar', exigeMotivo: false },
	])
	assert.deepEqual(TRANSICOES_QUADRO['em-andamento'], [
		{ para: 'pausada', rotulo: 'Pausar', exigeMotivo: false },
		{ para: 'concluida', rotulo: 'Concluir', exigeMotivo: false },
	])
	assert.deepEqual(TRANSICOES_QUADRO['pausada'], [
		{ para: 'em-andamento', rotulo: 'Retomar', exigeMotivo: false },
	])
	assert.deepEqual(TRANSICOES_QUADRO['concluida'], [
		{ para: 'em-andamento', rotulo: 'Reabrir', exigeMotivo: true },
	])

	for (const estado of ESTADOS_ATIVIDADE) {
		for (const transicao of TRANSICOES_QUADRO[estado]) {
			assert.ok(
				ESTADOS_ATIVIDADE.includes(transicao.para),
				`o destino de ${estado} precisa ser um estado válido`,
			)
			assert.notEqual(
				transicao.para,
				estado,
				'o domínio não registra transição para o próprio estado',
			)
			assert.equal(
				transicao.exigeMotivo,
				estado === 'concluida',
				`apenas a reabertura de uma Concluída exige motivo (${transicao.rotulo})`,
			)
		}
	}
})

test('Iniciar, Retomar e Reabrir convergem para Em andamento', () => {
	const rotulos = ESTADOS_ATIVIDADE.flatMap((estado) =>
		TRANSICOES_QUADRO[estado].map(
			(transicao) => `${transicao.rotulo}=${transicao.para}`,
		),
	)
	assert.deepEqual(rotulos, [
		'Iniciar=em-andamento',
		'Pausar=pausada',
		'Concluir=concluida',
		'Retomar=em-andamento',
		'Reabrir=em-andamento',
	])
	assert.equal(rotuloTransicao('nao-iniciada', 'em-andamento'), 'Iniciar')
	assert.equal(rotuloTransicao('pausada', 'em-andamento'), 'Retomar')
	assert.equal(rotuloTransicao('concluida', 'em-andamento'), 'Reabrir')
})

test('transicaoPermitida aceita apenas os pares da matriz', () => {
	for (const de of ESTADOS_ATIVIDADE) {
		for (const para of ESTADOS_ATIVIDADE) {
			assert.equal(
				transicaoPermitida(de, para),
				MATRIZ[de].includes(para),
				`${de} para ${para}`,
			)
		}
	}
	assert.equal(transicaoPermitida('nao-iniciada', 'concluida'), false)
	assert.equal(transicaoPermitida('nao-iniciada', 'pausada'), false)
	assert.equal(transicaoPermitida('pausada', 'concluida'), false)
	assert.equal(transicaoPermitida('concluida', 'pausada'), false)
	assert.equal(transicaoPermitida('concluida', 'nao-iniciada'), false)
	assert.equal(transicaoPermitida('em-andamento', 'em-andamento'), false)
})

test('transicoesDisponiveis filtra a matriz pelas capacidades do perfil', () => {
	for (const estado of ESTADOS_ATIVIDADE) {
		assert.deepEqual(
			transicoesDisponiveis(estado, NADA),
			[],
			`sem nenhuma capacidade ${estado} não oferece transição`,
		)
		assert.deepEqual(
			transicoesDisponiveis(estado, TUDO),
			TRANSICOES_QUADRO[estado],
			`com ambas as capacidades ${estado} oferece a matriz inteira`,
		)
	}

	assert.deepEqual(
		transicoesDisponiveis('concluida', {
			atualizarAndamento: true,
			reabrir: false,
		}),
		[],
		'reabrir uma Concluída só é oferecido quando a capacidade permite',
	)
	assert.deepEqual(
		transicoesDisponiveis('nao-iniciada', {
			atualizarAndamento: true,
			reabrir: false,
		}).map((transicao) => transicao.rotulo),
		['Iniciar'],
	)
	assert.deepEqual(
		transicoesDisponiveis('pausada', {
			atualizarAndamento: true,
			reabrir: false,
		}).map((transicao) => transicao.rotulo),
		['Retomar'],
	)
	assert.deepEqual(
		transicoesDisponiveis('em-andamento', {
			atualizarAndamento: true,
			reabrir: false,
		}).map((transicao) => transicao.rotulo),
		['Pausar', 'Concluir'],
	)

	assert.deepEqual(
		transicoesDisponiveis('concluida', {
			atualizarAndamento: false,
			reabrir: true,
		}),
		TRANSICOES_QUADRO['concluida'],
		'a reabertura é a única transição governada por `reabrir`',
	)
	for (const estado of ['nao-iniciada', 'em-andamento', 'pausada'] as const) {
		assert.deepEqual(
			transicoesDisponiveis(estado, {
				atualizarAndamento: false,
				reabrir: true,
			}),
			[],
			`${estado} depende de atualizarAndamento`,
		)
	}
})

test('rotuloTransicao cai no próprio estado quando o par não existe', () => {
	assert.equal(rotuloTransicao('nao-iniciada', 'pausada'), 'pausada')
	assert.equal(rotuloTransicao('concluida', 'concluida'), 'concluida')
	assert.equal(rotuloTransicao('em-andamento', 'concluida'), 'Concluir')
})

test('capacidadesQuadroPorPerfil descreve o perfil, não a atividade', () => {
	for (const perfil of ['capitao', 'gestor', 'lider'] as const) {
		assert.deepEqual(capacidadesQuadroPorPerfil(perfil), {
			consultar: true,
			atualizarAndamento: true,
			reabrir: true,
		})
	}
	assert.deepEqual(
		capacidadesQuadroPorPerfil('membro'),
		{
			consultar: true,
			atualizarAndamento: true,
			reabrir: false,
		},
		'Membro atualiza o andamento mas não reabre uma Concluída',
	)
	assert.deepEqual(capacidadesQuadroPorPerfil('orientador'), {
		consultar: true,
		atualizarAndamento: false,
		reabrir: false,
	})
	assert.deepEqual(
		capacidadesQuadroPorPerfil('visitante' as never),
		capacidadesQuadroPorPerfil('orientador'),
		'perfil desconhecido é somente leitura',
	)
	for (const perfil of [null, undefined]) {
		assert.deepEqual(capacidadesQuadroPorPerfil(perfil), {
			consultar: false,
			atualizarAndamento: false,
			reabrir: false,
		})
		assert.notStrictEqual(
			capacidadesQuadroPorPerfil(perfil),
			CAPACIDADES_QUADRO_NENHUMA,
			'o chamador não deve corromper a constante compartilhada',
		)
	}
})

test('Capitão e Gestor atualizam qualquer atividade e podem reabrir', () => {
	for (const ator of [capitao, gestor]) {
		for (const atividade of [
			alvo(),
			alvo({ subsistemaIds: ['chassi', 'projeto'] }),
			alvo({ subsistemaIds: ['eletrica'] }),
			alvo({
				subsistemaIds: ['eletrica'],
				responsaveis: [pessoa('helena', 'Helena Martins', 'eletrica')],
			}),
		]) {
			assert.deepEqual(
				capacidadesDeAndamento(ator, atividade),
				{ atualizarAndamento: true, reabrir: true },
				`${ator.perfil} deveria comandar ${atividade.subsistemaIds.join('+')}`,
			)
		}
	}
})

test('Líder atualiza o que envolve o próprio subsistema e reabre o exclusivo', () => {
	assert.deepEqual(
		capacidadesDeAndamento(lider, alvo({ subsistemaIds: ['chassi'] })),
		{ atualizarAndamento: true, reabrir: true },
		'atividade exclusiva do próprio subsistema é reaberta pelo Líder',
	)
	assert.deepEqual(
		capacidadesDeAndamento(
			lider,
			alvo({ subsistemaIds: ['chassi', 'projeto'] }),
		),
		{ atualizarAndamento: true, reabrir: false },
		'atividade compartilhada é movida pelo Líder mas reaberta pelo Capitão',
	)
	assert.deepEqual(
		capacidadesDeAndamento(lider, alvo({ subsistemaIds: ['eletrica'] })),
		{ atualizarAndamento: false, reabrir: false },
		'atividade de outro subsistema não é do Líder do Chassi',
	)
	assert.deepEqual(
		capacidadesDeAndamento(lider, alvo({ subsistemaIds: [] })),
		{ atualizarAndamento: false, reabrir: false },
	)
	assert.deepEqual(
		capacidadesDeAndamento(liderSemSubsistema, alvo()),
		{ atualizarAndamento: false, reabrir: false },
		'Líder sem subsistema não comanda atividade alguma',
	)
})

test('Membro só comanda a atividade da qual é Responsável ativo', () => {
	assert.deepEqual(
		capacidadesDeAndamento(
			membro,
			alvo({ responsaveis: [pessoa('elisa', 'Elisa Costa')] }),
		),
		{ atualizarAndamento: true, reabrir: false },
	)
	assert.deepEqual(
		capacidadesDeAndamento(
			membro,
			alvo({
				responsaveis: [
					pessoa('elisa', 'Elisa Costa', 'chassi', false),
					pessoa('diego', 'Diego Moraes'),
				],
			}),
		),
		{ atualizarAndamento: false, reabrir: false },
		'responsável desativado não mantém o comando',
	)
	assert.deepEqual(
		capacidadesDeAndamento(
			membro,
			alvo({
				subsistemaIds: ['chassi'],
				responsaveis: [pessoa('diego', 'Diego Moraes')],
			}),
		),
		{ atualizarAndamento: false, reabrir: false },
		'participar do subsistema não basta: precisa ser responsável',
	)
	assert.deepEqual(
		capacidadesDeAndamento(
			membro,
			alvo({
				subsistemaIds: ['eletrica'],
				responsaveis: [pessoa('elisa', 'Elisa Costa', 'chassi')],
			}),
		),
		{ atualizarAndamento: true, reabrir: false },
		'a responsabilidade vale mesmo fora do subsistema da atividade',
	)
	assert.deepEqual(
		capacidadesDeAndamento(membro, alvo({ responsaveis: [] })),
		{ atualizarAndamento: false, reabrir: false },
	)
})

test('Orientador e perfil desconhecido nunca recebem capacidade de andamento', () => {
	for (const ator of [orientador, visitante]) {
		for (const atividade of [
			alvo(),
			alvo({ responsaveis: [pessoa(ator.id, 'Eu')] }),
			alvo({ subsistemaIds: ['chassi', 'eletrica', 'projeto'] }),
		]) {
			assert.deepEqual(
				capacidadesDeAndamento(ator, atividade),
				NADA,
				`${ator.perfil} não deveria comandar ${atividade.subsistemaIds.join('+')}`,
			)
			assert.deepEqual(capacidadesCompletas(ator, atividade), {
				editar: false,
				arquivar: false,
				atualizarAndamento: false,
				reabrir: false,
			})
		}
	}
})

test('atividade arquivada ou presa a Sprint encerrada é somente leitura para todos', () => {
	for (const ator of [capitao, gestor, lider, membro]) {
		assert.deepEqual(
			capacidadesDeAndamento(ator, alvo({ arquivada: true })),
			NADA,
			`${ator.perfil} não muda o andamento de atividade arquivada`,
		)
		assert.deepEqual(
			capacidadesDeAndamento(ator, alvo({ sprintEncerrada: true })),
			NADA,
			`${ator.perfil} não reescreve o resultado do encerramento da Sprint`,
		)
		assert.deepEqual(
			capacidadesDeAndamento(
				ator,
				alvo({
					arquivada: true,
					sprintEncerrada: true,
					responsaveis: [pessoa(ator.id, 'Eu')],
				}),
			),
			NADA,
		)
	}
})

test('capacidadesCompletas une planejamento e andamento', () => {
	assert.deepEqual(
		capacidadesCompletas(lider, alvo({ subsistemaIds: ['chassi'] })),
		{
			editar: true,
			arquivar: true,
			atualizarAndamento: true,
			reabrir: true,
		},
	)
	assert.deepEqual(
		capacidadesCompletas(
			lider,
			alvo({ subsistemaIds: ['chassi', 'projeto'] }),
		),
		{
			editar: false,
			arquivar: false,
			atualizarAndamento: true,
			reabrir: false,
		},
		'o Líder move a atividade compartilhada no Quadro sem poder planejá-la',
	)
	assert.deepEqual(
		capacidadesCompletas(
			membro,
			alvo({ responsaveis: [pessoa('elisa', 'Elisa Costa')] }),
		),
		{
			editar: false,
			arquivar: false,
			atualizarAndamento: true,
			reabrir: false,
		},
	)
	assert.deepEqual(capacidadesCompletas(capitao, alvo({ arquivada: true })), {
		editar: false,
		arquivar: false,
		atualizarAndamento: false,
		reabrir: false,
	})
})

test('responsavelAtivo exige a pessoa e a situação ativa', () => {
	const responsaveis = [
		pessoa('elisa', 'Elisa Costa'),
		pessoa('diego', 'Diego Moraes', 'chassi', false),
	]
	assert.equal(responsavelAtivo(responsaveis, 'elisa'), true)
	assert.equal(responsavelAtivo(responsaveis, 'diego'), false)
	assert.equal(responsavelAtivo(responsaveis, 'helena'), false)
	assert.equal(responsavelAtivo([], 'elisa'), false)
})

test('o limite do motivo é o mesmo usado pelo diálogo de reabertura', () => {
	assert.equal(MOTIVO_MAXIMO, 1000)
	assert.ok(MOTIVO_MAXIMO > 0, 'o limite precisa ser um tamanho utilizável')
})
