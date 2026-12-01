import assert from 'node:assert/strict'
import test from 'node:test'
import { ApiError } from '../apiClient.ts'
import { ErroConflito, ErroPermissao, ErroValidacao } from './erros.ts'

/**
 * O Quadro é a única tela que muda o estado de trabalho de uma Atividade, então o
 * adaptador REST precisa entregar o domínio já resolvido — histórico com autoria,
 * Alocação vigente e a Sprint da Alocação — e traduzir toda recusa do servidor nos
 * erros tipados do módulo. A camada HTTP é stubada no ponto mais estreito
 * possível: o `fetch` global capturado por `createApiClient`.
 */

interface Chamada {
	path: string
	method: string
	body: unknown
	headers: Headers
	credentials: string | undefined
}

let chamadas: Chamada[] = []
let eventos: string[] = []
const COOKIE = 'XSRF-TOKEN=csrf-token'
let cookie = COOKIE
let handler: (path: string) => Response = () =>
	Response.json({}, { status: 200 })

Object.defineProperty(globalThis, 'window', {
	configurable: true,
	value: {
		dispatchEvent: (evento: Event) => {
			eventos.push(evento.type)
			return true
		},
	},
})
Object.defineProperty(globalThis, 'document', {
	configurable: true,
	value: {
		get cookie() {
			return cookie
		},
	},
})

globalThis.fetch = (async (input: RequestInfo | URL, init?: RequestInit) => {
	const path = String(input)
	chamadas.push({
		path,
		method: (init?.method ?? 'GET').toUpperCase(),
		body:
			typeof init?.body === 'string'
				? (JSON.parse(init.body) as unknown)
				: undefined,
		headers: new Headers(init?.headers),
		credentials: init?.credentials as string | undefined,
	})
	if (path === '/api/auth/csrf') {
		cookie = COOKIE
		return new Response(null, { status: 204 })
	}
	return handler(path)
}) as typeof fetch

const { apiQuadroService } = await import('./apiQuadro.ts')
const { AUTH_SESSION_EXPIRED } = await import('../authApi.ts')

function preparar(
	novoHandler: (path: string) => Response,
	opcoes: { csrf?: boolean } = {},
) {
	chamadas = []
	eventos = []
	cookie = opcoes.csrf === false ? '' : COOKIE
	handler = novoHandler
}

function chamadaDe(path: string): Chamada | undefined {
	return chamadas.find((chamada) => chamada.path === path)
}

const sprint = {
	id: 3,
	nome: 'Sprint 7',
	situacao: 'em-andamento',
	inicioPlanejado: '2026-11-30',
	fimPlanejado: '2026-12-14',
	inicioEfetivo: '2026-11-30T12:00:00.000Z',
	fimEfetivo: null,
}

const payloadQuadro = {
	id: 7,
	titulo: 'Validar chicote elétrico do protótipo',
	descricao: 'Elisa, do Chassi, acompanha a validação.',
	subsistemas: [
		{ id: 12, nome: 'Elétrica' },
		{ id: 34, nome: 'Chassi' },
	],
	responsaveis: [
		{ id: 3, nome: 'Elisa Costa', subsistemaId: 34, ativo: false },
		{ id: 5, nome: 'Helena Martins', subsistemaId: 12, ativo: true },
	],
	prazo: '2026-12-10',
	estimativa: 13,
	arquivada: false,
	arquivamento: null,
	estado: 'em-andamento',
	historico: [
		{
			id: 101,
			de: null,
			para: 'nao-iniciada',
			motivo: null,
			autor: null,
			em: '2026-11-28T09:00:00.000Z',
			contexto: 'quadro',
			resultado: null,
		},
		{
			id: 102,
			de: 'nao-iniciada',
			para: 'em-andamento',
			motivo: 'Início da validação no protótipo.',
			autor: { id: 3, nome: 'Elisa Costa' },
			em: '2026-11-29T09:00:00.000Z',
			contexto: 'quadro',
			resultado: null,
		},
		{
			id: 103,
			de: 'em-andamento',
			para: 'em-andamento',
			autor: { id: 1, nome: 'Ana Ribeiro' },
			em: '2026-12-01T09:00:00.000Z',
			contexto: 'encerramento-sprint',
			resultado: 'nao-concluida',
		},
	],
	alocacao: {
		id: 55,
		atividadeId: 7,
		sprintId: 3,
		resultado: null,
		sprint,
	},
	criadaEm: '2026-11-18T09:30:00.000Z',
	atualizadaEm: '2026-11-27T14:15:00.000Z',
	capacidades: {
		editar: true,
		arquivar: false,
		atualizarAndamento: true,
		reabrir: true,
	},
}

test('obterQuadro traz estado, capacidades e consulta o endpoint do quadro', async () => {
	preparar(() => Response.json(payloadQuadro))

	const atividade = await apiQuadroService.obterQuadro('7')

	assert.equal(atividade.id, '7')
	assert.equal(atividade.estado, 'em-andamento')
	assert.deepEqual(atividade.capacidades, {
		editar: true,
		arquivar: false,
		atualizarAndamento: true,
		reabrir: true,
	})
	assert.deepEqual(
		chamadas.map((chamada) => [chamada.path, chamada.method]),
		[['/api/atividades/7/quadro', 'GET']],
		'consulta do quadro não deve exigir token CSRF',
	)
})

test('histórico é mapeado registro a registro, omitindo motivo e resultado vazios', async () => {
	preparar(() => Response.json(payloadQuadro))

	const atividade = await apiQuadroService.obterQuadro('7')

	assert.deepEqual(atividade.historico, [
		{
			id: '101',
			de: null,
			para: 'nao-iniciada',
			autorId: '',
			autorNome: '',
			em: '2026-11-28T09:00:00.000Z',
			contexto: 'quadro',
		},
		{
			id: '102',
			de: 'nao-iniciada',
			para: 'em-andamento',
			motivo: 'Início da validação no protótipo.',
			autorId: '3',
			autorNome: 'Elisa Costa',
			em: '2026-11-29T09:00:00.000Z',
			contexto: 'quadro',
		},
		{
			id: '103',
			de: 'em-andamento',
			para: 'em-andamento',
			autorId: '1',
			autorNome: 'Ana Ribeiro',
			em: '2026-12-01T09:00:00.000Z',
			contexto: 'encerramento-sprint',
			resultado: 'nao-concluida',
		},
	])
	assert.equal('motivo' in atividade.historico[0]!, false)
	assert.equal('resultado' in atividade.historico[0]!, false)
	assert.equal('motivo' in atividade.historico[2]!, false)
})

test('alocação e sprint vêm da Alocação vigente e o resultado nulo é omitido', async () => {
	preparar(() => Response.json(payloadQuadro))

	const atividade = await apiQuadroService.obterQuadro('7')

	assert.deepEqual(atividade.alocacao, {
		id: '55',
		atividadeId: '7',
		sprintId: '3',
	})
	assert.equal('resultado' in (atividade.alocacao ?? {}), false)
	assert.deepEqual(atividade.sprint, {
		id: '3',
		nome: 'Sprint 7',
		situacao: 'em-andamento',
		inicioPlanejado: '2026-11-30',
		fimPlanejado: '2026-12-14',
		inicioEfetivo: '2026-11-30T12:00:00.000Z',
		fimEfetivo: null,
	})
})

test('sprint planejada sem início efetivo e alocação concluída preservam o domínio', async () => {
	preparar(() =>
		Response.json({
			...payloadQuadro,
			estado: 'concluida',
			alocacao: {
				id: 56,
				atividadeId: 7,
				sprintId: 4,
				resultado: 'concluida',
				sprint: { ...sprint, id: 4, inicioEfetivo: null },
			},
		}),
	)

	const atividade = await apiQuadroService.obterQuadro('7')

	assert.equal(atividade.estado, 'concluida')
	assert.deepEqual(atividade.alocacao, {
		id: '56',
		atividadeId: '7',
		sprintId: '4',
		resultado: 'concluida',
	})
	assert.equal(atividade.sprint?.id, '4')
	assert.equal(atividade.sprint?.inicioEfetivo, null)
})

test('atividade sem Alocação vigente não tem sprint', async () => {
	preparar(() =>
		Response.json({
			...payloadQuadro,
			historico: [],
			alocacao: null,
		}),
	)

	const atividade = await apiQuadroService.obterQuadro('7')

	assert.equal(atividade.alocacao, null)
	assert.equal(atividade.sprint, null)
	assert.deepEqual(atividade.historico, [])
	assert.equal(atividade.estado, 'em-andamento')
})

test('payload sem estado e sem histórico cai no padrão do domínio', async () => {
	preparar(() =>
		Response.json({
			...payloadQuadro,
			estado: undefined,
			historico: undefined,
			alocacao: undefined,
		}),
	)

	const atividade = await apiQuadroService.obterQuadro('7')

	assert.equal(atividade.estado, 'nao-iniciada')
	assert.deepEqual(atividade.historico, [])
	assert.equal(atividade.alocacao, null)
	assert.equal(atividade.sprint, null)
})

test('capacidades ausentes viram todas falsas', async () => {
	preparar(() =>
		Response.json({
			...payloadQuadro,
			capacidades: undefined,
		}),
	)

	const atividade = await apiQuadroService.obterQuadro('7')

	assert.deepEqual(atividade.capacidades, {
		editar: false,
		arquivar: false,
		atualizarAndamento: false,
		reabrir: false,
	})
})

test('capacidades parciais não deixam buraco no domínio', async () => {
	preparar(() =>
		Response.json({
			...payloadQuadro,
			capacidades: { atualizarAndamento: true },
		}),
	)

	const atividade = await apiQuadroService.obterQuadro('7')

	assert.deepEqual(atividade.capacidades, {
		editar: false,
		arquivar: false,
		atualizarAndamento: true,
		reabrir: false,
	})
})

test('opções do quadro trazem capacidades, escopo resolvido e sprint', async () => {
	preparar(() =>
		Response.json({
			capacidades: {
				consultar: true,
				atualizarAndamento: true,
				reabrir: false,
			},
			consulta: {
				subsistemas: [
					{ id: 12, nome: 'Elétrica' },
					{ id: 34, nome: 'Chassi' },
				],
				responsaveis: payloadQuadro.responsaveis,
			},
			sprint,
		}),
	)

	const opcoes = await apiQuadroService.opcoesQuadro()

	assert.deepEqual(opcoes.capacidades, {
		consultar: true,
		atualizarAndamento: true,
		reabrir: false,
	})
	assert.deepEqual(opcoes.consulta.subsistemas, [
		{ id: '12', nome: 'Elétrica' },
		{ id: '34', nome: 'Chassi' },
	])
	assert.deepEqual(opcoes.consulta.responsaveis, [
		{ id: '3', nome: 'Elisa Costa', subsistemaId: '34', ativo: false },
		{ id: '5', nome: 'Helena Martins', subsistemaId: '12', ativo: true },
	])
	assert.deepEqual(opcoes.sprint, {
		id: '3',
		nome: 'Sprint 7',
		situacao: 'em-andamento',
		inicioPlanejado: '2026-11-30',
		fimPlanejado: '2026-12-14',
		inicioEfetivo: '2026-11-30T12:00:00.000Z',
		fimEfetivo: null,
	})
	assert.deepEqual(
		chamadas.map((chamada) => chamada.path),
		['/api/atividades/quadro/opcoes'],
	)
})

test('opções do quadro sem sprint em andamento devolvem nulo', async () => {
	preparar(() =>
		Response.json({
			capacidades: {
				consultar: true,
				atualizarAndamento: false,
				reabrir: false,
			},
			consulta: { subsistemas: [], responsaveis: [] },
			sprint: null,
		}),
	)

	const opcoes = await apiQuadroService.opcoesQuadro()

	assert.equal(opcoes.sprint, null)
	assert.deepEqual(opcoes.consulta, { subsistemas: [], responsaveis: [] })
	assert.equal(opcoes.capacidades.atualizarAndamento, false)
})

test('lista do quadro converte filtros em query e mapeia cada atividade', async () => {
	preparar(() =>
		Response.json([
			payloadQuadro,
			{
				...payloadQuadro,
				id: 8,
				estado: 'pausada',
				capacidades: { editar: false, arquivar: false },
			},
		]),
	)

	const atividades = await apiQuadroService.listarQuadro({
		subsistemaId: '12',
		responsavelId: '3',
	})

	const [, query] = chamadas[0]!.path.split('?')
	const parametros = new URLSearchParams(query)
	assert.equal(parametros.get('subsistemaId'), '12')
	assert.equal(parametros.get('responsavelId'), '3')
	assert.ok(chamadas[0]!.path.startsWith('/api/atividades/quadro?'))
	assert.deepEqual(
		atividades.map((item) => [item.id, item.estado]),
		[
			['7', 'em-andamento'],
			['8', 'pausada'],
		],
	)
	assert.deepEqual(atividades[1]!.capacidades, {
		editar: false,
		arquivar: false,
		atualizarAndamento: false,
		reabrir: false,
	})
	assert.equal(atividades[0]!.responsaveis[0]?.nome, 'Elisa Costa')
})

test('lista do quadro envia apenas o filtro informado', async () => {
	preparar(() => Response.json([]))

	await apiQuadroService.listarQuadro({ responsavelId: '5' })

	assert.equal(
		chamadas[0]?.path,
		'/api/atividades/quadro?responsavelId=5',
		'o filtro ausente não deve aparecer na query',
	)
})

test('lista do quadro sem filtros não envia query string', async () => {
	preparar(() => Response.json([]))

	const atividades = await apiQuadroService.listarQuadro({})

	assert.equal(chamadas[0]?.path, '/api/atividades/quadro')
	assert.deepEqual(atividades, [])
})

test('transição sem motivo envia apenas o destino e o token CSRF', async () => {
	preparar(() => Response.json(payloadQuadro), { csrf: false })

	const atividade = await apiQuadroService.transicionar('7', 'pausada')

	assert.equal(chamadas[0]?.path, '/api/auth/csrf')
	const transicao = chamadaDe('/api/atividades/7/andamento')
	assert.ok(transicao, 'o adaptador deve chamar o endpoint de andamento')
	assert.equal(transicao.method, 'POST')
	assert.deepEqual(transicao.body, { para: 'pausada' })
	assert.equal('motivo' in (transicao.body as object), false)
	assert.equal(transicao.headers.get('X-XSRF-TOKEN'), 'csrf-token')
	assert.equal(transicao.headers.get('Content-Type'), 'application/json')
	assert.equal(transicao.credentials, 'same-origin')
	assert.equal(atividade.id, '7')
	assert.equal(
		atividade.estado,
		'em-andamento',
		'o adaptador devolve o estado respondido pelo servidor',
	)
})

test('reabertura envia o motivo junto com o destino', async () => {
	preparar(() => Response.json(payloadQuadro))

	await apiQuadroService.transicionar(
		'7',
		'em-andamento',
		'Peça chegou: atividade reaberta.',
	)

	const transicao = chamadaDe('/api/atividades/7/andamento')
	assert.deepEqual(transicao?.body, {
		para: 'em-andamento',
		motivo: 'Peça chegou: atividade reaberta.',
	})
	assert.equal(
		chamadas.some((chamada) => chamada.path === '/api/auth/csrf'),
		false,
		'com o token CSRF disponível não se rebusca o token',
	)
})

test('motivo em branco ainda é enviado como campo', async () => {
	preparar(() => Response.json(payloadQuadro))

	await apiQuadroService.transicionar('7', 'concluida', '   ')

	assert.deepEqual(chamadaDe('/api/atividades/7/andamento')?.body, {
		para: 'concluida',
		motivo: '   ',
	})
})

test('proibição do servidor vira ErroPermissao', async () => {
	preparar(() =>
		Response.json(
			{ detail: 'Atividade compartilhada é do Capitão.' },
			{ status: 403 },
		),
	)

	await assert.rejects(
		apiQuadroService.transicionar('7', 'em-andamento', 'Tentativa'),
		(error: unknown) => {
			assert.ok(error instanceof ErroPermissao)
			assert.ok(!(error instanceof ApiError))
			assert.equal(error.message, 'Atividade compartilhada é do Capitão.')
			return true
		},
	)
})

test('conflito e ausência viram ErroConflito', async () => {
	for (const status of [409, 404]) {
		preparar(() =>
			Response.json(
				{ detail: 'A atividade não foi encontrada.' },
				{ status },
			),
		)
		await assert.rejects(
			apiQuadroService.obterQuadro('7'),
			(error: unknown) => {
				assert.ok(error instanceof ErroConflito)
				assert.ok(!(error instanceof ErroPermissao))
				assert.equal(error.message, 'A atividade não foi encontrada.')
				return true
			},
		)
	}
})

test('transição recusada pelo domínio também é conflito', async () => {
	preparar(() =>
		Response.json(
			{ detail: 'Não é possível concluir uma atividade pausada.' },
			{ status: 409 },
		),
	)

	await assert.rejects(
		apiQuadroService.transicionar('7', 'concluida'),
		(error: unknown) => error instanceof ErroConflito,
	)
})

test('recusa de validação preserva os erros por campo', async () => {
	for (const status of [400, 422]) {
		preparar(() =>
			Response.json(
				{
					detail: 'Confira os campos indicados.',
					erros: { motivo: 'Informe o motivo da reabertura.' },
				},
				{ status },
			),
		)
		await assert.rejects(
			apiQuadroService.transicionar('7', 'em-andamento', ''),
			(error: unknown) => {
				assert.ok(error instanceof ErroValidacao)
				assert.ok(!(error instanceof ErroConflito))
				assert.equal(error.message, 'Confira os campos indicados.')
				assert.deepEqual(error.campos, {
					motivo: 'Informe o motivo da reabertura.',
				})
				return true
			},
			`status ${status} deveria virar ErroValidacao`,
		)
	}
})

test('consultar o quadro proibido também é traduzido', async () => {
	preparar(() => Response.json({ detail: 'Sem permissão.' }, { status: 403 }))

	await assert.rejects(
		apiQuadroService.opcoesQuadro(),
		(error: unknown) => error instanceof ErroPermissao,
	)
	await assert.rejects(
		apiQuadroService.listarQuadro({}),
		(error: unknown) => error instanceof ErroPermissao,
	)
	await assert.rejects(
		apiQuadroService.obterQuadro('7'),
		(error: unknown) => error instanceof ErroPermissao,
	)
})

test('sessão expirada é anunciada uma vez e não mascarada como erro de domínio', async () => {
	preparar(() =>
		Response.json({ detail: 'Sua sessão expirou.' }, { status: 401 }),
	)

	await assert.rejects(
		apiQuadroService.obterQuadro('7'),
		(error: unknown) => {
			assert.ok(error instanceof ApiError)
			assert.ok(!(error instanceof ErroPermissao))
			assert.ok(!(error instanceof ErroConflito))
			assert.ok(!(error instanceof ErroValidacao))
			assert.equal(error.status, 401)
			return true
		},
	)
	assert.deepEqual(eventos, [AUTH_SESSION_EXPIRED])
})

test('restaurar dados demo é sem efeito no adaptador real', async () => {
	preparar(() => Response.json([]))

	await apiQuadroService.restaurarDadosDemo?.()

	assert.deepEqual(chamadas, [])
})
