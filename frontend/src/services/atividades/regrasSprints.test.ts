import assert from 'node:assert/strict'
import test from 'node:test'
import {
	CAPACIDADES_SPRINTS_NENHUMA,
	DURACAO_SUGERIDA_DIAS,
	NOME_SPRINT_MAXIMO,
	capacidadesSprintsPorPerfil,
	fimSugerido,
	impedimentosAlocacao,
	ordenarSprints,
	somarDiasIso,
	situacaoSprintRotulo,
	validarPeriodoSprint,
} from './regras.ts'
import {
	ESTIMATIVAS,
	ROTULOS_SITUACAO_SPRINT,
	SITUACOES_SPRINT,
	type Atividade,
	type OpcaoPessoa,
	type SituacaoSprint,
} from './tipos.ts'

/**
 * Regras puras do planejamento de Sprints: duração sugerida, período,
 * capacidades por perfil, ordenação da listagem e impedimentos da Alocação.
 * Estas funções são o contrato que a tela de Sprints consulta; a recusa do
 * store (autoridade no modo demonstrativo) está em `sprintsStore.test.ts`.
 */

const pessoa = (id: string, ativo = true): OpcaoPessoa => ({
	id,
	nome: `Pessoa ${id}`,
	subsistemaId: 'chassi',
	ativo,
})

interface Alvo {
	prazo: string | null
	estimativa: Atividade['estimativa']
	responsaveis: OpcaoPessoa[]
}

function alvo(overrides: Partial<Alvo> = {}): Alvo {
	return {
		prazo: '2026-12-12',
		estimativa: 5,
		responsaveis: [pessoa('diego')],
		...overrides,
	}
}

interface SprintOrdem {
	nome: string
	situacao: SituacaoSprint
	inicioPlanejado: string
	fimPlanejado: string
	fimEfetivo?: string | null
}

function sprint(
	nome: string,
	situacao: SituacaoSprint,
	inicioPlanejado: string,
	fimPlanejado: string,
	fimEfetivo?: string | null,
): SprintOrdem {
	return {
		nome,
		situacao,
		inicioPlanejado,
		fimPlanejado,
		...(fimEfetivo !== undefined ? { fimEfetivo } : {}),
	}
}

/** Dias entre o início e o fim, sem contar a ponta inicial. */
function diasAteOMesmoIntervalo(inicio: string, fim: string): number {
	return Math.round(
		(Date.parse(`${fim}T00:00:00.000Z`) -
			Date.parse(`${inicio}T00:00:00.000Z`)) /
			86_400_000,
	)
}

test('a duração sugerida é de 15 dias inclusivos: fim = início + 14', () => {
	assert.equal(DURACAO_SUGERIDA_DIAS, 15)
	for (const inicio of [
		'2026-01-01',
		'2026-03-30',
		'2026-12-01',
		'2027-06-15',
		'2028-02-10',
	]) {
		const fim = fimSugerido(inicio)
		assert.equal(
			fim,
			somarDiasIso(inicio, DURACAO_SUGERIDA_DIAS - 1),
			'o fim sugerido soma dias - 1 ao início',
		)
		assert.equal(
			diasAteOMesmoIntervalo(inicio, fim),
			DURACAO_SUGERIDA_DIAS - 1,
			`${inicio} a ${fim} cobre ${DURACAO_SUGERIDA_DIAS} dias inclusivos`,
		)
	}

	assert.equal(fimSugerido('2026-12-01'), '2026-12-15')
	assert.equal(fimSugerido('2026-01-25'), '2026-02-08')
	assert.equal(fimSugerido('2026-12-25'), '2027-01-08')
})

test('fimSugerido atravessa virada de mês, de ano e o dia bissexto', () => {
	assert.equal(fimSugerido('2026-01-25'), '2026-02-08')
	assert.equal(fimSugerido('2026-04-20'), '2026-05-04')
	assert.equal(fimSugerido('2026-03-30'), '2026-04-13')
	// virada de ano
	assert.equal(fimSugerido('2026-12-20'), '2027-01-03')
	assert.equal(fimSugerido('2026-12-31'), '2027-01-14')
	// ano bissexto: cai exatamente no 29 de fevereiro e depois o atravessa
	assert.equal(fimSugerido('2028-02-15'), '2028-02-29')
	assert.equal(fimSugerido('2028-02-20'), '2028-03-05')
	// ano secular não bissexto: fevereiro tem 28 dias
	assert.equal(fimSugerido('2100-02-15'), '2100-03-01')
	// data ausente ou inexistente devolve string vazia, nunca "NaN-..."
	for (const invalida of [
		'',
		'   ',
		'2026-13-01',
		'2026-02-30',
		'01/12/2026',
	])
		assert.equal(fimSugerido(invalida), '', `fimSugerido(${invalida})`)
})

test('somarDiasIso soma em UTC e atravessa fronteiras de mês e ano', () => {
	assert.equal(somarDiasIso('2026-01-31', 1), '2026-02-01')
	assert.equal(somarDiasIso('2026-02-28', 1), '2026-03-01')
	assert.equal(somarDiasIso('2028-02-28', 1), '2028-02-29')
	assert.equal(somarDiasIso('2026-12-31', 1), '2027-01-01')
	assert.equal(somarDiasIso('2026-03-01', -1), '2026-02-28')
	assert.equal(somarDiasIso('2026-12-31', 400), '2028-02-04')
	assert.equal(somarDiasIso('2026-01-31', 400), '2027-03-07')
	// zero dias é identidade: nada deve ser reformatado nem deslocado
	for (const dia of ['2026-01-01', '2026-06-15', '2028-02-29'])
		assert.equal(somarDiasIso(dia, 0), dia)
	// o resultado é sempre aaaa-mm-dd, independente do fuso do processo
	for (const dia of ['2026-01-31', '2026-12-31', '2028-02-29'])
		assert.match(somarDiasIso(dia, 14), /^\d{4}-\d{2}-\d{2}$/)
})

test('somarDiasIso devolve vazio para data inválida, inclusive inexistente', () => {
	for (const invalida of [
		'',
		'   ',
		'2026-2-1',
		'2026-02-30',
		'2026-13-01',
		'2026-00-10',
		'01-12-2026',
		'26-12-01',
		'2026-12-01T00:00:00.000Z',
	]) {
		for (const dias of [0, 1, -1, 14])
			assert.equal(
				somarDiasIso(invalida, dias),
				'',
				`somarDiasIso(${JSON.stringify(invalida)}, ${dias})`,
			)
	}
})

test('validarPeriodoSprint aceita o período válido, inclusive de um dia', () => {
	assert.deepEqual(validarPeriodoSprint('2026-12-01', '2026-12-15'), {})
	assert.deepEqual(
		validarPeriodoSprint('2026-12-01', '2026-12-01'),
		{},
		'início igual ao fim é aceito: a duração é sugerida, não obrigatória',
	)
	assert.deepEqual(validarPeriodoSprint('2026-12-01', '2027-01-15'), {})
	assert.deepEqual(
		validarPeriodoSprint('2028-02-29', '2028-03-01'),
		{},
		'o dia bissexto é uma data válida',
	)
	// o recorte acontece antes da checagem, então espaços são tolerados
	assert.deepEqual(validarPeriodoSprint('  2026-12-01  ', ' 2026-12-02 '), {})
})

test('validarPeriodoSprint recusa data inválida e fim anterior ao início', () => {
	assert.deepEqual(validarPeriodoSprint('2026-12-10', '2026-12-01'), {
		fimPlanejado:
			'O término planejado não pode ser anterior ao início planejado.',
	})
	assert.deepEqual(validarPeriodoSprint('x', '2026-12-01'), {
		inicioPlanejado: 'Informe uma data de início válida.',
	})
	assert.deepEqual(validarPeriodoSprint('2026-12-01', 'x'), {
		fimPlanejado: 'Informe uma data de término válida.',
	})
	assert.deepEqual(
		validarPeriodoSprint('', ''),
		{
			inicioPlanejado: 'Informe uma data de início válida.',
			fimPlanejado: 'Informe uma data de término válida.',
		},
		'as duas pontas vazias apontam os dois campos',
	)
	// data inexistente é inválida, e sem início válido não há comparação
	assert.deepEqual(validarPeriodoSprint('2026-02-30', '2026-03-01'), {
		inicioPlanejado: 'Informe uma data de início válida.',
	})
	assert.deepEqual(validarPeriodoSprint('2026-12-10', '2026-02-30'), {
		fimPlanejado: 'Informe uma data de término válida.',
	})
})

test('validarPeriodoSprint devolve exatamente as chaves de campo do período', () => {
	const chaves = new Set<string>()
	for (const par of [
		['2026-12-01', '2026-12-15'],
		['2026-12-15', '2026-12-01'],
		['x', '2026-12-01'],
		['2026-12-01', 'x'],
		['', ''],
	])
		for (const chave of Object.keys(validarPeriodoSprint(par[0], par[1])))
			chaves.add(chave)
	assert.deepEqual(
		[...chaves].sort(),
		['fimPlanejado', 'inicioPlanejado'],
		'o período só aponta as duas datas planejadas',
	)
	// null/undefined são tratados como ausentes, nunca como data válida
	assert.deepEqual(Object.keys(validarPeriodoSprint(null as never, '')), [
		'inicioPlanejado',
		'fimPlanejado',
	])
	assert.deepEqual(
		validarPeriodoSprint(undefined as never, undefined as never),
		validarPeriodoSprint('', ''),
	)
})

test('capacidadesSprintsPorPerfil dá comando apenas a Capitão e Gestor', () => {
	for (const perfil of ['capitao', 'gestor'] as const) {
		assert.deepEqual(capacidadesSprintsPorPerfil(perfil), {
			consultar: true,
			criar: true,
			editar: true,
			iniciar: true,
			alocar: true,
			retirar: true,
			encerrar: true,
		})
	}
	for (const perfil of ['lider', 'membro', 'orientador'] as const) {
		assert.deepEqual(
			capacidadesSprintsPorPerfil(perfil),
			{
				consultar: true,
				criar: false,
				editar: false,
				iniciar: false,
				alocar: false,
				retirar: false,
				encerrar: false,
			},
			`${perfil} apenas consulta Sprints`,
		)
	}
	assert.deepEqual(
		capacidadesSprintsPorPerfil('visitante' as never),
		capacidadesSprintsPorPerfil('orientador'),
		'perfil desconhecido é somente leitura',
	)
})

test('capacidadesSprintsPorPerfil sem perfil não consulta nada', () => {
	for (const perfil of [null, undefined]) {
		const capacidades = capacidadesSprintsPorPerfil(perfil)
		assert.deepEqual(capacidades, {
			consultar: false,
			criar: false,
			editar: false,
			iniciar: false,
			alocar: false,
			retirar: false,
			encerrar: false,
		})
		assert.notStrictEqual(
			capacidades,
			CAPACIDADES_SPRINTS_NENHUMA,
			'o chamador não deve corromper a constante compartilhada',
		)
	}
})

test('só Capitão e Gestor podem criar, editar, iniciar e alocar', () => {
	const comandam = new Set(['capitao', 'gestor'])
	for (const perfil of [
		'capitao',
		'gestor',
		'lider',
		'membro',
		'orientador',
	] as const) {
		const capacidades = capacidadesSprintsPorPerfil(perfil)
		for (const acao of ['criar', 'editar', 'iniciar', 'alocar'] as const)
			assert.equal(
				capacidades[acao],
				comandam.has(perfil),
				`${perfil} em ${acao}`,
			)
		// consultar é o único privilégio dos demais perfis
		assert.equal(capacidades.consultar, true)
	}
	for (const perfil of [null, undefined]) {
		const capacidades = capacidadesSprintsPorPerfil(perfil)
		for (const acao of [
			'consultar',
			'criar',
			'editar',
			'iniciar',
			'alocar',
		] as const)
			assert.equal(
				capacidades[acao],
				false,
				`${String(perfil)} em ${acao}`,
			)
	}
})

test('as capacidades de Sprint expõem exatamente as sete chaves', () => {
	for (const perfil of [
		'capitao',
		'gestor',
		'lider',
		'membro',
		'orientador',
		null,
		undefined,
	] as const)
		assert.deepEqual(
			Object.keys(capacidadesSprintsPorPerfil(perfil)).sort(),
			[
				'alocar',
				'consultar',
				'criar',
				'editar',
				'encerrar',
				'iniciar',
				'retirar',
			],
		)
})

test('CAPACIDADES_SPRINTS_NENHUMA sobrevive a qualquer chamada', () => {
	const original = { ...CAPACIDADES_SPRINTS_NENHUMA }
	for (const perfil of [
		'capitao',
		'gestor',
		'lider',
		'membro',
		'orientador',
		'visitante' as never,
		null,
		undefined,
	] as const) {
		const recebido = capacidadesSprintsPorPerfil(perfil)
		assert.notStrictEqual(recebido, CAPACIDADES_SPRINTS_NENHUMA)
		recebido.consultar = !recebido.consultar
		recebido.criar = !recebido.criar
		recebido.editar = !recebido.editar
		recebido.iniciar = !recebido.iniciar
		recebido.alocar = !recebido.alocar
		recebido.retirar = !recebido.retirar
		recebido.encerrar = !recebido.encerrar
	}
	assert.deepEqual(
		CAPACIDADES_SPRINTS_NENHUMA,
		original,
		'nenhuma chamada pode escrever na constante compartilhada',
	)
	// e o objeto devolvido é novo a cada chamada: a mutação acima não pegou
	assert.deepEqual(capacidadesSprintsPorPerfil('capitao'), {
		consultar: true,
		criar: true,
		editar: true,
		iniciar: true,
		alocar: true,
		retirar: true,
		encerrar: true,
	})
	assert.deepEqual(capacidadesSprintsPorPerfil(null), original)
})

test('ordenarSprints põe em andamento, planejadas e encerradas nessa ordem', () => {
	const original = [
		sprint('Alfa', 'encerrada', '2026-10-19', '2026-11-02'),
		sprint('Delta', 'planejada', '2027-01-04', '2027-01-18'),
		sprint('Bravo', 'em-andamento', '2026-11-16', '2026-12-01'),
		sprint('Charlie', 'planejada', '2026-12-07', '2026-12-21'),
	]
	assert.deepEqual(
		ordenarSprints(original).map((item) => item.nome),
		['Bravo', 'Charlie', 'Delta', 'Alfa'],
	)
	assert.deepEqual(
		original.map((item) => item.nome),
		['Alfa', 'Delta', 'Bravo', 'Charlie'],
		'a ordenação devolve uma lista nova e não reordena a entrada',
	)
	assert.notStrictEqual(ordenarSprints(original), original)
	assert.deepEqual(ordenarSprints([]), [])
	assert.deepEqual(ordenarSprints([original[1]]), [original[1]])
})

test('planejadas ordenam pelo início crescente e encerradas pelo fim mais recente', () => {
	assert.deepEqual(
		ordenarSprints([
			sprint('Tarde', 'planejada', '2027-01-04', '2027-01-18'),
			sprint('Cedo', 'planejada', '2026-12-07', '2026-12-21'),
			sprint('Meio', 'planejada', '2026-12-20', '2027-01-03'),
		]).map((item) => item.nome),
		['Cedo', 'Meio', 'Tarde'],
		'o início planejado ordena as planejadas de forma crescente',
	)
	assert.deepEqual(
		ordenarSprints([
			sprint('Antiga', 'encerrada', '2026-08-01', '2026-08-15'),
			sprint('Recente', 'encerrada', '2026-10-19', '2026-11-02'),
			sprint('Intermediaria', 'encerrada', '2026-09-01', '2026-09-15'),
		]).map((item) => item.nome),
		['Recente', 'Intermediaria', 'Antiga'],
		'as encerradas vêm da mais nova para a mais antiga',
	)
	// o fim efetivo manda sobre o fim planejado quando existe
	assert.deepEqual(
		ordenarSprints([
			sprint('Planejada', 'encerrada', '2026-01-05', '2026-01-19', null),
			sprint(
				'Atrasada',
				'encerrada',
				'2026-01-01',
				'2026-01-15',
				'2026-02-20T21:00:00.000Z',
			),
		]).map((item) => item.nome),
		['Atrasada', 'Planejada'],
		'encerrar depois vale mais que o fim planejado',
	)
	// empate de datas desempata pelo nome
	assert.deepEqual(
		ordenarSprints([
			sprint('Bravo', 'planejada', '2026-12-07', '2026-12-21'),
			sprint('Alfa', 'planejada', '2026-12-07', '2026-12-21'),
		]).map((item) => item.nome),
		['Alfa', 'Bravo'],
	)
})

test('situacaoSprintRotulo nomeia as três situações', () => {
	assert.equal(situacaoSprintRotulo('planejada'), 'Planejada')
	assert.equal(situacaoSprintRotulo('em-andamento'), 'Em andamento')
	assert.equal(situacaoSprintRotulo('encerrada'), 'Encerrada')

	assert.deepEqual(
		SITUACOES_SPRINT.map(situacaoSprintRotulo),
		SITUACOES_SPRINT.map((situacao) => ROTULOS_SITUACAO_SPRINT[situacao]),
	)
	assert.equal(
		new Set(SITUACOES_SPRINT.map(situacaoSprintRotulo)).size,
		SITUACOES_SPRINT.length,
		'cada situação tem um rótulo próprio',
	)
	for (const situacao of SITUACOES_SPRINT)
		assert.ok(situacaoSprintRotulo(situacao).trim().length > 0)
})

test('impedimentosAlocacao aceita atividade completa e aponta o que falta', () => {
	assert.deepEqual(impedimentosAlocacao(alvo()), [])
	assert.deepEqual(impedimentosAlocacao(alvo({ prazo: null })), [
		{
			campo: 'prazo',
			mensagem: 'Informe o prazo antes de alocar a atividade.',
		},
	])
	assert.deepEqual(impedimentosAlocacao(alvo({ estimativa: null })), [
		{
			campo: 'estimativa',
			mensagem:
				'Defina uma estimativa de 1, 2, 3, 5, 8, 13 ou 21 antes de alocar.',
		},
	])
	// o impedimento é nomeado `responsavel`; `responsavelIds`, que aparece em
	// `ErroValidacao.campos`, é uma tradução feita pelo store, não por esta regra.
	assert.deepEqual(impedimentosAlocacao(alvo({ responsaveis: [] })), [
		{
			campo: 'responsavel',
			mensagem:
				'Selecione ao menos um responsável ativo antes de alocar.',
		},
	])
})

test('impedimentosAlocacao trata estimativa inválida e responsável inativo', () => {
	for (const estimativa of [null, undefined, 0, 4, 34, '5'] as never[]) {
		assert.deepEqual(
			impedimentosAlocacao(alvo({ estimativa })).map(
				(item) => item.campo,
			),
			['estimativa'],
			`estimativa ${JSON.stringify(estimativa)} não é da escala`,
		)
	}
	for (const estimativa of ESTIMATIVAS)
		assert.deepEqual(
			impedimentosAlocacao(alvo({ estimativa })),
			[],
			`${estimativa} é uma estimativa válida`,
		)

	assert.deepEqual(
		impedimentosAlocacao(
			alvo({
				responsaveis: [pessoa('diego', false), pessoa('elisa', false)],
			}),
		).map((item) => item.campo),
		['responsavel'],
		'todos inativos equivale a nenhum responsável',
	)
	assert.deepEqual(
		impedimentosAlocacao(
			alvo({ responsaveis: [pessoa('diego', false), pessoa('elisa')] }),
		),
		[],
		'um responsável ativo basta',
	)
	assert.deepEqual(
		impedimentosAlocacao(alvo({ prazo: '' } as never)).map((i) => i.campo),
		['prazo'],
		'prazo em branco é tratado como ausente',
	)
})

test('impedimentosAlocacao acumula tudo o que falta, em ordem estável', () => {
	const faltandoTudo = alvo({
		prazo: null,
		estimativa: null,
		responsaveis: [],
	})
	assert.deepEqual(
		impedimentosAlocacao(faltandoTudo).map((item) => item.campo),
		['prazo', 'estimativa', 'responsavel'],
		'a ordem é sempre prazo, estimativa e responsável',
	)
	for (const impedimento of impedimentosAlocacao(faltandoTudo)) {
		assert.ok(
			['prazo', 'estimativa', 'responsavel'].includes(impedimento.campo),
			`campo inesperado ${impedimento.campo}`,
		)
		assert.ok(impedimento.mensagem.trim().length > 0)
	}
})

test('NOME_SPRINT_MAXIMO é o limite anunciado ao formulário', () => {
	assert.equal(NOME_SPRINT_MAXIMO, 80)
	assert.ok(
		NOME_SPRINT_MAXIMO > 0,
		'o limite precisa ser um tamanho utilizável',
	)
})
