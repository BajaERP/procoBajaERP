import assert from 'node:assert/strict'
import test from 'node:test'
import { ApiError } from '../apiClient.ts'
import { ErroConflito, ErroPermissao, ErroValidacao } from './erros.ts'

/**
 * O adaptador REST é a única fonte de dados quando `VITE_DEMO_MODE=false`. Ele
 * precisa entregar o domínio já resolvido (nomes de responsável, de subsistema
 * e do autor do arquivamento) para que a UI nunca traduza id cru, e precisa
 * converter recusas do servidor nos erros tipados do módulo. A camada HTTP é
 * stubada no ponto mais estreito possível: o `fetch` global capturado por
 * `createApiClient`.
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

const { apiBacklogService } = await import('./apiBacklog.ts')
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

const payloadAtividade = {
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
		{ id: 9, nome: 'Ana Ribeiro', subsistemaId: null, ativo: true },
	],
	prazo: '2026-12-10',
	prioridade: 'ALTA',
	estimativa: 13,
	arquivada: true,
	arquivamento: {
		motivo: 'Peça descontinuada pelo fornecedor.',
		autor: { id: 1, nome: 'Ana Ribeiro' },
		em: '2026-11-22T14:05:00.000Z',
	},
	criadaEm: '2026-11-18T09:30:00.000Z',
	atualizadaEm: '2026-11-27T14:15:00.000Z',
}

test('adaptador resolve nomes de responsáveis e do autor do arquivamento', async () => {
	preparar(() => Response.json(payloadAtividade))

	const atividade = await apiBacklogService.obter('7')

	assert.equal(atividade.id, '7')
	assert.equal(typeof atividade.id, 'string')
	assert.deepEqual(atividade.subsistemaIds, ['12', '34'])
	assert.deepEqual(atividade.responsaveis, [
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
		{ id: '9', nome: 'Ana Ribeiro', subsistemaId: null, ativo: true },
	])
	assert.deepEqual(atividade.arquivamento, {
		motivo: 'Peça descontinuada pelo fornecedor.',
		autorId: '1',
		autorNome: 'Ana Ribeiro',
		em: '2026-11-22T14:05:00.000Z',
	})
	assert.equal(atividade.estimativa, 13)
	assert.equal(atividade.prioridade, 'ALTA')
	assert.equal(atividade.prazo, '2026-12-10')
	assert.equal(atividade.criadaEm, payloadAtividade.criadaEm)
	assert.equal(chamadaDe('/api/atividades/7')?.method, 'GET')
})

test('atividade ativa sem arquivamento e sem descrição mapeia para o domínio', async () => {
	preparar(() =>
		Response.json({
			...payloadAtividade,
			descricao: null,
			prazo: null,
			prioridade: 'MEDIA',
			estimativa: null,
			arquivada: false,
			arquivamento: null,
		}),
	)

	const atividade = await apiBacklogService.obter('7')

	assert.equal(atividade.arquivada, false)
	assert.equal(atividade.arquivamento, null)
	assert.equal(atividade.descricao, undefined)
	assert.equal(atividade.prazo, null)
	assert.equal(atividade.estimativa, null)
	assert.equal(atividade.prioridade, 'MEDIA')
})

test('arquivamento sem autor não estoura e devolve autor vazio', async () => {
	preparar(() =>
		Response.json({
			...payloadAtividade,
			arquivamento: {
				motivo: 'Registrado pelo sistema.',
				autor: null,
				em: '2026-11-22T14:05:00.000Z',
			},
		}),
	)

	const atividade = await apiBacklogService.obter('7')

	assert.equal(atividade.arquivamento?.motivo, 'Registrado pelo sistema.')
	assert.equal(atividade.arquivamento?.autorId, '')
	assert.equal(atividade.arquivamento?.autorNome, '')
})

test('opções chegam com rótulos de subsistema e de responsável', async () => {
	preparar(() =>
		Response.json({
			capacidades: {
				consultar: true,
				criar: true,
				editar: true,
				arquivar: true,
			},
			consulta: {
				subsistemas: [
					{ id: 12, nome: 'Elétrica' },
					{ id: 34, nome: 'Chassi' },
				],
				responsaveis: payloadAtividade.responsaveis,
			},
			criacao: {
				subsistemas: [{ id: 34, nome: 'Chassi' }],
				responsaveis: payloadAtividade.responsaveis.slice(0, 1),
			},
		}),
	)

	const opcoes = await apiBacklogService.opcoes()

	assert.deepEqual(opcoes.capacidades, {
		consultar: true,
		criar: true,
		editar: true,
		arquivar: true,
	})
	assert.deepEqual(opcoes.consulta.subsistemas, [
		{ id: '12', nome: 'Elétrica' },
		{ id: '34', nome: 'Chassi' },
	])
	assert.equal(opcoes.consulta.responsaveis[0]?.nome, 'Elisa Costa')
	assert.deepEqual(opcoes.criacao?.subsistemas, [
		{ id: '34', nome: 'Chassi' },
	])
	assert.deepEqual(
		opcoes.criacao?.responsaveis.map((item) => [item.id, item.ativo]),
		[['3', false]],
	)
	assert.deepEqual(
		chamadas.map((chamada) => [chamada.path, chamada.method]),
		[['/api/atividades/backlog/opcoes', 'GET']],
		'consulta não deve exigir token CSRF',
	)
})

test('opções sem escopo de criação permanecem nulas', async () => {
	preparar(() =>
		Response.json({
			capacidades: {
				consultar: true,
				criar: false,
				editar: false,
				arquivar: false,
			},
			consulta: { subsistemas: [], responsaveis: [] },
			criacao: null,
		}),
	)

	const opcoes = await apiBacklogService.opcoes()

	assert.equal(opcoes.criacao, null)
	assert.deepEqual(opcoes.consulta, { subsistemas: [], responsaveis: [] })
	assert.equal(opcoes.capacidades.criar, false)
})

test('opções de edição preservam o responsável desativado já atribuído', async () => {
	preparar(() =>
		Response.json({
			subsistemas: payloadAtividade.subsistemas,
			responsaveis: payloadAtividade.responsaveis,
		}),
	)

	const escopo = await apiBacklogService.opcoesEdicao('7')

	assert.deepEqual(escopo.subsistemas, [
		{ id: '12', nome: 'Elétrica' },
		{ id: '34', nome: 'Chassi' },
	])
	assert.deepEqual(
		escopo.responsaveis.map((item) => [item.nome, item.ativo]),
		[
			['Elisa Costa', false],
			['Helena Martins', true],
			['Ana Ribeiro', true],
		],
	)
	assert.deepEqual(
		chamadas.map((chamada) => chamada.path),
		['/api/atividades/7/opcoes-edicao'],
	)
})

test('lista converte filtros em query e mapeia cada atividade', async () => {
	preparar(() =>
		Response.json([
			payloadAtividade,
			{
				...payloadAtividade,
				id: 8,
				arquivada: false,
				arquivamento: null,
			},
		]),
	)

	const atividades = await apiBacklogService.listar({
		busca: 'chicote',
		subsistemaId: '12',
		responsavelId: '3',
		incluirArquivadas: true,
	})

	const [, query] = chamadas[0]!.path.split('?')
	const parametros = new URLSearchParams(query)
	assert.equal(parametros.get('busca'), 'chicote')
	assert.equal(parametros.get('subsistemaId'), '12')
	assert.equal(parametros.get('responsavelId'), '3')
	assert.equal(parametros.get('incluirArquivadas'), 'true')
	assert.ok(chamadas[0]!.path.startsWith('/api/atividades/backlog?'))
	assert.equal(atividades.length, 2)
	assert.deepEqual(
		atividades.map((item) => item.id),
		['7', '8'],
	)
	assert.equal(atividades[0]?.responsaveis[0]?.nome, 'Elisa Costa')
	assert.equal(atividades[1]?.arquivamento, null)
})

test('lista sem filtros não envia query string', async () => {
	preparar(() => Response.json([]))

	await apiBacklogService.listar({})

	assert.equal(chamadas[0]?.path, '/api/atividades/backlog')
})

test('comando de arquivamento envia o motivo e o token CSRF', async () => {
	preparar(() => new Response(null, { status: 204 }), { csrf: false })

	await apiBacklogService.arquivar('7', 'Peça descontinuada pelo fornecedor.')

	assert.equal(chamadas[0]?.path, '/api/auth/csrf')
	const arquivamento = chamadaDe('/api/atividades/7/arquivamento')
	assert.ok(
		arquivamento,
		'o adaptador deve chamar o endpoint de arquivamento',
	)
	assert.equal(arquivamento.method, 'POST')
	assert.deepEqual(arquivamento.body, {
		motivo: 'Peça descontinuada pelo fornecedor.',
	})
	assert.equal(arquivamento.headers.get('X-XSRF-TOKEN'), 'csrf-token')
	assert.equal(arquivamento.headers.get('Content-Type'), 'application/json')
	assert.equal(arquivamento.credentials, 'same-origin')
})

test('edição envia apenas os campos alterados com ids numéricos', async () => {
	preparar(() => Response.json(payloadAtividade))

	const atividade = await apiBacklogService.editar('7', {
		titulo: 'Validar chicote',
		subsistemaIds: ['12', '34'],
		responsavelIds: ['3'],
		prazo: null,
		prioridade: 'URGENTE',
	})

	const edicao = chamadaDe('/api/atividades/7')
	assert.equal(edicao?.method, 'PUT')
	assert.deepEqual(edicao?.body, {
		titulo: 'Validar chicote',
		subsistemaIds: [12, 34],
		responsavelIds: [3],
		prazo: null,
		prioridade: 'URGENTE',
	})
	const corpo = (edicao?.body ?? {}) as Record<string, unknown>
	assert.deepEqual(Object.keys(corpo).sort(), [
		'prazo',
		'prioridade',
		'responsavelIds',
		'subsistemaIds',
		'titulo',
	])
	assert.equal(atividade.titulo, 'Validar chicote elétrico do protótipo')
})

test('criação converte ids e devolve a atividade mapeada', async () => {
	preparar(() => Response.json(payloadAtividade))

	const atividade = await apiBacklogService.criar({
		titulo: 'Calibrar sensores',
		descricao: null,
		subsistemaIds: ['12'],
		responsavelIds: ['5'],
		estimativa: 5,
		prioridade: 'URGENTE',
	})

	const criacao = chamadaDe('/api/atividades')
	assert.equal(criacao?.method, 'POST')
	assert.deepEqual(criacao?.body, {
		titulo: 'Calibrar sensores',
		descricao: null,
		subsistemaIds: [12],
		responsavelIds: [5],
		prazo: null,
		prioridade: 'URGENTE',
		estimativa: 5,
	})
	assert.equal(atividade.id, '7')
	assert.equal(atividade.responsaveis[0]?.nome, 'Elisa Costa')
})

test('proibição do servidor vira ErroPermissao', async () => {
	preparar(() =>
		Response.json(
			{ detail: 'Atividade compartilhada é do Capitão.' },
			{ status: 403 },
		),
	)

	await assert.rejects(
		apiBacklogService.editar('7', { titulo: 'Tentativa' }),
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
			apiBacklogService.arquivar('7', 'Motivo'),
			(error: unknown) => {
				assert.ok(error instanceof ErroConflito)
				assert.ok(!(error instanceof ErroPermissao))
				return true
			},
		)
	}
})

test('recusa de validação preserva os erros por campo', async () => {
	preparar(() =>
		Response.json(
			{
				detail: 'Confira os campos indicados.',
				erros: { titulo: 'Informe o título da atividade.' },
			},
			{ status: 400 },
		),
	)

	await assert.rejects(
		apiBacklogService.criar({ titulo: '', subsistemaIds: ['12'] }),
		(error: unknown) => {
			assert.ok(error instanceof ErroValidacao)
			assert.equal(error.message, 'Confira os campos indicados.')
			assert.deepEqual(error.campos, {
				titulo: 'Informe o título da atividade.',
			})
			return true
		},
	)
})

test('consultar atividade proibida também é traduzido', async () => {
	preparar(() => Response.json({ detail: 'Sem permissão.' }, { status: 403 }))

	await assert.rejects(
		apiBacklogService.capacidadesDaAtividade('7'),
		(error: unknown) => error instanceof ErroPermissao,
	)
	await assert.rejects(
		apiBacklogService.opcoesEdicao('7'),
		(error: unknown) => error instanceof ErroPermissao,
	)
	await assert.rejects(
		apiBacklogService.listar({}),
		(error: unknown) => error instanceof ErroPermissao,
	)
})

test('sessão expirada é anunciada e não mascarada como erro de domínio', async () => {
	preparar(() =>
		Response.json({ detail: 'Sua sessão expirou.' }, { status: 401 }),
	)

	await assert.rejects(apiBacklogService.obter('7'), (error: unknown) => {
		assert.ok(error instanceof ApiError)
		assert.ok(!(error instanceof ErroPermissao))
		assert.ok(!(error instanceof ErroConflito))
		return true
	})
	assert.deepEqual(eventos, [AUTH_SESSION_EXPIRED])
})
