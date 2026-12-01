import assert from 'node:assert/strict'
import test from 'node:test'
import { ApiError, ApiNetworkError } from '../apiClient.ts'
import { ErroConflito, ErroPermissao, ErroValidacao } from './erros.ts'

/**
 * Sprints planeja, inicia e aloca por HTTP, então o adaptador precisa entregar o
 * domínio já resolvido — Sprint com as Atividades alocadas e as capacidades de
 * cada uma — e traduzir toda recusa do servidor nos erros tipados do módulo. A
 * camada HTTP é stubada no ponto mais estreito possível: o `fetch` global
 * capturado por `createApiClient`.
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

const { apiSprintsService, mapOpcaoSprint, mapSprintDetalhe } =
	await import('./apiSprints.ts')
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

const atividadeAlocada = {
	id: 7,
	titulo: 'Validar chicote elétrico do protótipo',
	descricao: 'Elisa, do Chassi, acompanha a validação.',
	subsistemas: [{ id: 12, nome: 'Elétrica' }],
	responsaveis: [
		{ id: 3, nome: 'Elisa Costa', subsistemaId: 34, ativo: false },
		{ id: 5, nome: 'Helena Martins', subsistemaId: 12, ativo: true },
	],
	prazo: '2026-12-10',
	estimativa: 13,
	arquivada: false,
	arquivamento: null,
	estado: 'em-andamento',
	historico: [],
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

const payloadDetalhe = {
	...sprint,
	atividades: [atividadeAlocada],
}

const capacidadesSprints = {
	consultar: true,
	criar: true,
	editar: true,
	iniciar: true,
	alocar: true,
}

test('mapSprintDetalhe traz a Sprint e mapeia cada atividade alocada', () => {
	const detalhe = mapSprintDetalhe(payloadDetalhe)

	assert.deepEqual(detalhe, {
		id: '3',
		nome: 'Sprint 7',
		situacao: 'em-andamento',
		inicioPlanejado: '2026-11-30',
		fimPlanejado: '2026-12-14',
		inicioEfetivo: '2026-11-30T12:00:00.000Z',
		fimEfetivo: null,
		atividades: [
			{
				id: '7',
				titulo: 'Validar chicote elétrico do protótipo',
				descricao: 'Elisa, do Chassi, acompanha a validação.',
				subsistemaIds: ['12'],
				responsaveis: [
					{
						id: '3',
						nome: 'Elisa Costa',
						subsistemaId: '34',
						ativo: false,
					},
					{
						id: '5',
						nome: 'Helena Martins',
						subsistemaId: '12',
						ativo: true,
					},
				],
				prazo: '2026-12-10',
				prioridade: 'MEDIA',
				estimativa: 13,
				arquivada: false,
				arquivamento: null,
				estado: 'em-andamento',
				historico: [],
				alocacao: { id: '55', atividadeId: '7', sprintId: '3' },
				sprint: {
					id: '3',
					nome: 'Sprint 7',
					situacao: 'em-andamento',
					inicioPlanejado: '2026-11-30',
					fimPlanejado: '2026-12-14',
					inicioEfetivo: '2026-11-30T12:00:00.000Z',
					fimEfetivo: null,
				},
				criadaEm: '2026-11-18T09:30:00.000Z',
				atualizadaEm: '2026-11-27T14:15:00.000Z',
				capacidades: {
					editar: true,
					arquivar: false,
					atualizarAndamento: true,
					reabrir: true,
				},
			},
		],
	})
})

test('mapSprintDetalhe converte início e término efetivos ausentes em nulo', () => {
	const planejada = mapSprintDetalhe({
		id: 4,
		nome: 'Sprint 8',
		situacao: 'planejada',
		inicioPlanejado: '2026-12-15',
		fimPlanejado: '2026-12-29',
	})

	assert.equal(planejada.inicioEfetivo, null)
	assert.equal(planejada.fimEfetivo, null)
	assert.deepEqual(planejada.atividades, [])
})

test('mapSprintDetalhe mantém o domínio da atividade sem Alocação vigente', () => {
	const detalhe = mapSprintDetalhe({
		...sprint,
		situacao: 'planejada',
		atividades: [
			{
				...atividadeAlocada,
				id: 9,
				estado: undefined,
				alocacao: null,
				capacidades: undefined,
			},
		],
	})

	const atividade = detalhe.atividades[0]!
	assert.equal(atividade.id, '9')
	assert.equal(atividade.estado, 'nao-iniciada')
	assert.equal(atividade.alocacao, null)
	assert.equal(atividade.sprint, null)
	assert.deepEqual(atividade.capacidades, {
		editar: false,
		arquivar: false,
		atualizarAndamento: false,
		reabrir: false,
	})
})

test('mapOpcaoSprint resume a Sprint e traz a contagem de atividades', () => {
	assert.deepEqual(mapOpcaoSprint({ ...sprint, totalAtividades: 4 }), {
		id: '3',
		nome: 'Sprint 7',
		situacao: 'em-andamento',
		inicioPlanejado: '2026-11-30',
		fimPlanejado: '2026-12-14',
		inicioEfetivo: '2026-11-30T12:00:00.000Z',
		fimEfetivo: null,
		totalAtividades: 4,
	})
})

test('mapOpcaoSprint sem contagem devolve zero e não deixa buraco', () => {
	const opcao = mapOpcaoSprint({
		id: 4,
		nome: 'Sprint 8',
		situacao: 'planejada',
		inicioPlanejado: '2026-12-15',
		fimPlanejado: '2026-12-29',
	})

	assert.equal(opcao.totalAtividades, 0)
	assert.equal(opcao.inicioEfetivo, null)
	assert.equal(opcao.fimEfetivo, null)
})

test('opcoesSprints traz capacidades, todas as sprints e as disponíveis', async () => {
	preparar(() =>
		Response.json({
			capacidades: capacidadesSprints,
			sprints: [
				{ ...sprint, totalAtividades: 2 },
				{ ...sprint, id: 4, nome: 'Sprint 8', situacao: 'planejada' },
			],
			disponiveis: [{ ...sprint, totalAtividades: 2 }],
		}),
	)

	const opcoes = await apiSprintsService.opcoesSprints()

	assert.deepEqual(opcoes.capacidades, capacidadesSprints)
	assert.deepEqual(
		opcoes.sprints.map((item) => [
			item.id,
			item.situacao,
			item.totalAtividades,
		]),
		[
			['3', 'em-andamento', 2],
			['4', 'planejada', 0],
		],
	)
	assert.deepEqual(
		opcoes.disponiveis.map((item) => [item.id, item.totalAtividades]),
		[['3', 2]],
	)
	assert.deepEqual(
		chamadas.map((chamada) => [chamada.path, chamada.method]),
		[['/api/atividades/sprints/opcoes', 'GET']],
		'consultar opções não deve exigir token CSRF',
	)
})

test('opcoesSprints com listas vazias devolve o domínio intacto', async () => {
	preparar(() =>
		Response.json({
			capacidades: {
				consultar: true,
				criar: false,
				editar: false,
				iniciar: false,
				alocar: false,
			},
			sprints: [],
			disponiveis: [],
		}),
	)

	const opcoes = await apiSprintsService.opcoesSprints()

	assert.deepEqual(opcoes.sprints, [])
	assert.deepEqual(opcoes.disponiveis, [])
	assert.equal(opcoes.capacidades.criar, false)
})

test('obterSprint consulta o detalhe pelo identificador numérico', async () => {
	preparar(() => Response.json(payloadDetalhe))

	const detalhe = await apiSprintsService.obterSprint('7')

	assert.deepEqual(
		chamadas.map((chamada) => [chamada.path, chamada.method]),
		[['/api/atividades/sprints/7', 'GET']],
	)
	assert.equal(detalhe.id, '3')
	assert.equal(detalhe.atividades.length, 1)
	assert.equal(detalhe.atividades[0]?.id, '7')
})

test('listarSprints converte situação e busca em query', async () => {
	preparar(() => Response.json([{ ...sprint, totalAtividades: 3 }]))

	const sprints = await apiSprintsService.listarSprints({
		situacao: 'em-andamento',
		busca: 'Sprint',
	})

	const [, query] = chamadas[0]!.path.split('?')
	const parametros = new URLSearchParams(query)
	assert.equal(parametros.get('situacao'), 'em-andamento')
	assert.equal(parametros.get('busca'), 'Sprint')
	assert.ok(chamadas[0]!.path.startsWith('/api/atividades/sprints?'))
	assert.deepEqual(
		sprints.map((item) => [item.id, item.totalAtividades]),
		[['3', 3]],
	)
})

test('listarSprints envia apenas o filtro informado', async () => {
	preparar(() => Response.json([]))

	await apiSprintsService.listarSprints({ situacao: 'encerrada' })

	assert.equal(
		chamadas[0]?.path,
		'/api/atividades/sprints?situacao=encerrada',
		'o filtro ausente não deve aparecer na query',
	)
})

test('listarSprints sem filtros não envia query string', async () => {
	preparar(() => Response.json([]))

	const sprints = await apiSprintsService.listarSprints({})

	assert.equal(chamadas[0]?.path, '/api/atividades/sprints')
	assert.deepEqual(sprints, [])
})

test('listarSprints codifica a busca com caracteres reservados', async () => {
	preparar(() => Response.json([]))

	await apiSprintsService.listarSprints({ busca: 'chassi & aro 17' })

	const [, query] = chamadas[0]!.path.split('?')
	assert.equal(query, 'busca=chassi+%26+aro+17')
	assert.equal(new URLSearchParams(query).get('busca'), 'chassi & aro 17')
})

test('criarSprint envia o período planejado e o token CSRF', async () => {
	preparar(() => Response.json(payloadDetalhe), { csrf: false })

	const criada = await apiSprintsService.criarSprint({
		nome: 'Sprint 9',
		inicioPlanejado: '2027-01-04',
		fimPlanejado: '2027-01-18',
	})

	assert.equal(chamadas[0]?.path, '/api/auth/csrf')
	const post = chamadaDe('/api/atividades/sprints')
	assert.ok(post, 'o adaptador deve chamar o endpoint de criação')
	assert.equal(post.method, 'POST')
	assert.deepEqual(post.body, {
		nome: 'Sprint 9',
		inicioPlanejado: '2027-01-04',
		fimPlanejado: '2027-01-18',
	})
	assert.equal(post.headers.get('X-XSRF-TOKEN'), 'csrf-token')
	assert.equal(post.headers.get('Content-Type'), 'application/json')
	assert.equal(post.credentials, 'same-origin')
	assert.equal(criada.id, '3')
	assert.equal(criada.situacao, 'em-andamento')
})

test('editarSprint envia PUT apenas com os campos alterados', async () => {
	preparar(() => Response.json(payloadDetalhe))

	await apiSprintsService.editarSprint('3', { fimPlanejado: '2026-12-21' })

	const put = chamadaDe('/api/atividades/sprints/3')
	assert.ok(put, 'o adaptador deve chamar o endpoint da Sprint')
	assert.equal(put.method, 'PUT')
	assert.deepEqual(put.body, { fimPlanejado: '2026-12-21' })
	assert.equal('nome' in (put.body as object), false)
	assert.equal('inicioPlanejado' in (put.body as object), false)
	assert.equal(put.headers.get('X-XSRF-TOKEN'), 'csrf-token')
	assert.equal(put.credentials, 'same-origin')
	assert.equal(
		chamadas.some((chamada) => chamada.path === '/api/auth/csrf'),
		false,
		'com o token CSRF disponível não se rebusca o token',
	)
})

test('editarSprint sem alteração envia corpo vazio', async () => {
	preparar(() => Response.json(payloadDetalhe))

	await apiSprintsService.editarSprint('3', {})

	const put = chamadaDe('/api/atividades/sprints/3')
	assert.deepEqual(put?.body, {})
	assert.equal(put?.headers.get('Content-Type'), 'application/json')
})

test('iniciarSprint exige confirmação explícita no corpo', async () => {
	preparar(() => Response.json(payloadDetalhe))

	await apiSprintsService.iniciarSprint('3', { confirmado: true })

	const post = chamadaDe('/api/atividades/sprints/3/inicio')
	assert.ok(post)
	assert.equal(post.method, 'POST')
	assert.deepEqual(post.body, { confirmado: true })
	assert.equal(post.headers.get('X-XSRF-TOKEN'), 'csrf-token')
	assert.equal(post.credentials, 'same-origin')
})

test('iniciarSprint sem confirmação ainda é enviado ao servidor', async () => {
	preparar(() => Response.json(payloadDetalhe))

	await apiSprintsService.iniciarSprint('3', { confirmado: false })

	assert.deepEqual(chamadaDe('/api/atividades/sprints/3/inicio')?.body, {
		confirmado: false,
	})
})

test('alocarAtividade envia a atividade como número na Alocação', async () => {
	preparar(() => Response.json(payloadDetalhe))

	const atualizada = await apiSprintsService.alocarAtividade('3', '7')

	const post = chamadaDe('/api/atividades/sprints/3/alocacoes')
	assert.ok(post, 'o adaptador deve chamar o endpoint de Alocação')
	assert.equal(post.method, 'POST')
	assert.deepEqual(post.body, { atividadeId: 7 })
	assert.equal(post.headers.get('X-XSRF-TOKEN'), 'csrf-token')
	assert.equal(post.headers.get('Content-Type'), 'application/json')
	assert.equal(post.credentials, 'same-origin')
	assert.equal(atualizada.atividades[0]?.id, '7')
})

test('proibição do servidor vira ErroPermissao', async () => {
	preparar(() =>
		Response.json(
			{ detail: 'Planejar Sprint é do Capitão.' },
			{ status: 403 },
		),
	)

	await assert.rejects(
		apiSprintsService.opcoesSprints(),
		(error: unknown) => {
			assert.ok(error instanceof ErroPermissao)
			assert.ok(!(error instanceof ApiError))
			assert.equal(error.message, 'Planejar Sprint é do Capitão.')
			return true
		},
	)
	await assert.rejects(
		apiSprintsService.criarSprint({
			nome: 'Sprint 9',
			inicioPlanejado: '2027-01-04',
			fimPlanejado: '2027-01-18',
		}),
		(error: unknown) => error instanceof ErroPermissao,
	)
})

test('conflito e ausência viram ErroConflito', async () => {
	for (const status of [409, 404]) {
		preparar(() =>
			Response.json(
				{ detail: 'A sprint não foi encontrada.' },
				{ status },
			),
		)
		await assert.rejects(
			apiSprintsService.obterSprint('3'),
			(error: unknown) => {
				assert.ok(error instanceof ErroConflito)
				assert.ok(!(error instanceof ErroPermissao))
				assert.equal(error.message, 'A sprint não foi encontrada.')
				return true
			},
			`status ${status} deveria virar ErroConflito`,
		)
	}
})

test('iniciar Sprint já em andamento também é conflito', async () => {
	preparar(() =>
		Response.json(
			{ detail: 'Somente uma Sprint planejada pode ser iniciada.' },
			{ status: 409 },
		),
	)

	await assert.rejects(
		apiSprintsService.iniciarSprint('3', { confirmado: true }),
		(error: unknown) => error instanceof ErroConflito,
	)
})

test('Alocação recusada por requisito preserva os erros por campo', async () => {
	for (const status of [400, 422]) {
		preparar(() =>
			Response.json(
				{
					detail: 'Confira os campos indicados.',
					erros: {
						prazo: 'Informe o prazo antes de alocar a atividade.',
						estimativa:
							'Defina uma estimativa de 1, 2, 3, 5, 8, 13 ou 21 antes de alocar.',
					},
				},
				{ status },
			),
		)
		await assert.rejects(
			apiSprintsService.alocarAtividade('3', '7'),
			(error: unknown) => {
				assert.ok(error instanceof ErroValidacao)
				assert.ok(!(error instanceof ErroConflito))
				assert.equal(error.message, 'Confira os campos indicados.')
				assert.deepEqual(error.campos, {
					prazo: 'Informe o prazo antes de alocar a atividade.',
					estimativa:
						'Defina uma estimativa de 1, 2, 3, 5, 8, 13 ou 21 antes de alocar.',
				})
				return true
			},
			`status ${status} deveria virar ErroValidacao`,
		)
	}
})

test('validação sem erros por campo devolve mapa vazio', async () => {
	preparar(() => Response.json({ detail: 'Nome inválido.' }, { status: 422 }))

	await assert.rejects(
		apiSprintsService.criarSprint({
			nome: '',
			inicioPlanejado: '2027-01-04',
			fimPlanejado: '2027-01-18',
		}),
		(error: unknown) => {
			assert.ok(error instanceof ErroValidacao)
			assert.deepEqual(error.campos, {})
			return true
		},
	)
})

test('sessão expirada é anunciada uma vez e não mascarada como erro de domínio', async () => {
	preparar(() =>
		Response.json({ detail: 'Sua sessão expirou.' }, { status: 401 }),
	)

	await assert.rejects(
		apiSprintsService.listarSprints({}),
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

test('falha de rede atravessa o adaptador sem virar erro de domínio', async () => {
	preparar(() => {
		throw new TypeError('offline')
	})

	await assert.rejects(
		apiSprintsService.obterSprint('3'),
		(error: unknown) => {
			assert.ok(error instanceof ApiNetworkError)
			assert.ok(!(error instanceof ApiError))
			return true
		},
	)
	assert.deepEqual(eventos, [])
})

test('restaurar dados demo é sem efeito no adaptador real', async () => {
	preparar(() => Response.json([]))

	await apiSprintsService.restaurarDadosDemo?.()

	assert.deepEqual(chamadas, [])
})
