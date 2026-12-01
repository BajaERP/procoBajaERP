import assert from 'node:assert/strict'
import test, { after } from 'node:test'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { createServer } from 'vite'

/**
 * Fumaça da lane M02-11: o caminho feliz do store de indicações (contagem,
 * ordenação, filtros, escopo por perfil e os limites de data aprovados) e a
 * renderização SSR dos componentes que apresentam esses sinais. A suíte
 * completa fica para a #169, quando o contrato real chegar.
 */

const server = await createServer({
	configFile: false,
	server: { middlewareMode: true, hmr: false },
})
after(async () => {
	await server.close()
})

const loadModule = (path) => server.ssrLoadModule(path)

async function renderComponent(path, exportName, props) {
	const module = await loadModule(path)
	return renderToStaticMarkup(React.createElement(module[exportName], props))
}

const { criarBacklogStore } = await loadModule(
	'/src/mocks/atividades/backlogStore.ts',
)
const { createDemoStore } = await loadModule('/src/mocks/equipeStore.ts')
const { ErroPermissao } = await loadModule('/src/services/atividades/erros.ts')
const { ROTULOS_TIPO_INDICACAO } = await loadModule(
	'/src/services/atividades/tipos.ts',
)
const { calcularIndicacoes } = await loadModule(
	'/src/services/atividades/indicacoesRegras.ts',
)
const { destinoDaIndicacao } = await loadModule(
	'/src/components/pages/atividades/indicacoes/utils.ts',
)

function storage() {
	const values = new Map()
	return {
		getItem: (key) => values.get(key) ?? null,
		setItem: (key, value) => {
			values.set(key, value)
		},
		removeItem: (key) => {
			values.delete(key)
		},
	}
}

function fonte() {
	const dados = createDemoStore(storage()).data()
	return { subsistemas: dados.subsistemas, integrantes: dados.integrantes }
}

/** Store demonstrativo com "hoje" fixo em America/Sao_Paulo. */
function storeEm(iso) {
	return criarBacklogStore({
		fonteEquipe: fonte,
		agora: () => new Date(iso),
	})
}

const bruno = { id: 'bruno', perfil: 'gestor', subsistemaId: 'financeiro' }
const diego = { id: 'diego', perfil: 'lider', subsistemaId: 'chassi' }
const elisa = { id: 'elisa', perfil: 'membro', subsistemaId: 'chassi' }
const carla = { id: 'carla', perfil: 'membro', subsistemaId: 'inativo' }

const tipos = (lista) => [...new Set(lista.map((item) => item.tipo))].sort()
const doTipo = (lista, tipo) => lista.filter((item) => item.tipo === tipo)

// Sprint 2026.2: 16/11 a 01/12 → metade no dia 24/11; carenagem vence em 30/11.
const ANTES_DA_METADE = '2026-11-23T12:00:00.000Z'
const PRIMEIRO_DIA_DA_METADE = '2026-11-24T12:00:00.000Z'
const NO_PRAZO = '2026-11-30T12:00:00.000Z'
const DEPOIS_DO_PRAZO_E_DA_DATA_FINAL = '2026-12-01T12:00:00.000Z'

test('o caminho feliz entrega as cinco indicações nos limites de data', () => {
	const store = storeEm(DEPOIS_DO_PRAZO_E_DA_DATA_FINAL)
	const opcoes = store.opcoesIndicacoes(bruno)
	const lista = store.listarIndicacoes(bruno, {})

	assert.deepEqual(tipos(lista), [
		'atraso',
		'data-final',
		'pouco-progresso',
		'sem-responsavel',
		'transferida',
	])
	assert.equal(opcoes.total, lista.length)
	assert.deepEqual(opcoes.porTipo, {
		'pouco-progresso': 4,
		atraso: 1,
		'data-final': 1,
		transferida: 1,
		'sem-responsavel': 1,
	})
	assert.equal(
		Object.values(opcoes.porTipo).reduce((soma, valor) => soma + valor, 0),
		opcoes.total,
	)
})

test('a ordenação vai da gravidade ao prazo e mantém o id estável', () => {
	const lista = storeEm(DEPOIS_DO_PRAZO_E_DA_DATA_FINAL).listarIndicacoes(
		bruno,
		{},
	)

	assert.equal(lista[0].tipo, 'atraso')
	assert.equal(lista.at(-1).tipo, 'transferida')
	// Dentro de "atenção", o prazo mais próximo vem antes.
	const atencao = lista.filter((item) => item.gravidade === 'atencao')
	const prazos = atencao.map((item) => item.prazo)
	assert.deepEqual(prazos, [...prazos].sort())
	// O id deriva do assunto: a mesma consulta reconcilia sem perder posição.
	assert.equal(lista[0].id, 'ind-atraso-atv-quadro-carenagem')
	assert.equal(new Set(lista.map((item) => item.id)).size, lista.length)
})

test('sinais simultâneos aparecem juntos para a mesma atividade', () => {
	const lista = storeEm(DEPOIS_DO_PRAZO_E_DA_DATA_FINAL).listarIndicacoes(
		bruno,
		{},
	)
	const telemetria = lista.filter(
		(item) => item.atividadeId === 'atv-quadro-telemetria',
	)

	assert.deepEqual(tipos(telemetria), ['pouco-progresso', 'sem-responsavel'])
	assert.ok(
		telemetria.every((item) => item.mensagem.includes('telemetria')),
		'a mensagem do contrato cita a atividade',
	)
})

test('os limites de data ligam cada sinal no dia certo', () => {
	const antes = storeEm(ANTES_DA_METADE).listarIndicacoes(bruno, {})
	const metade = storeEm(PRIMEIRO_DIA_DA_METADE).listarIndicacoes(bruno, {})
	const vencimento = storeEm(NO_PRAZO).listarIndicacoes(bruno, {})
	const depois = storeEm(DEPOIS_DO_PRAZO_E_DA_DATA_FINAL).listarIndicacoes(
		bruno,
		{},
	)

	// Primeiro dia da segunda metade: o alerta começa no dia 24/11.
	assert.equal(doTipo(antes, 'pouco-progresso').length, 0)
	assert.equal(doTipo(metade, 'pouco-progresso').length, 4)
	// A data final avisa quando o prazo da Sprint chega, não antes.
	assert.equal(doTipo(metade, 'data-final').length, 0)
	assert.equal(doTipo(depois, 'data-final').length, 1)
	// Atraso só a partir do dia seguinte ao prazo.
	assert.equal(doTipo(vencimento, 'atraso').length, 0)
	assert.equal(doTipo(depois, 'atraso').length, 1)
	// A transferência não depende de data: está presente desde o início.
	assert.equal(doTipo(antes, 'transferida').length, 1)
})

test('o filtro por tipo e o escopo do perfil chegam pelo contrato', () => {
	const store = storeEm(DEPOIS_DO_PRAZO_E_DA_DATA_FINAL)
	const atrasadas = store.listarIndicacoes(bruno, { tipo: 'atraso' })

	assert.equal(atrasadas.length, 1)
	assert.equal(atrasadas[0].tipo, 'atraso')
	assert.match(atrasadas[0].mensagem, /venceu em 30\/11\/2026/)

	// Membro vê menos que o Gestor e nunca vê sinal de atividade fora do escopo.
	const daBruno = store.listarIndicacoes(bruno, {})
	const daElisa = store.listarIndicacoes(elisa, {})
	const idsBruno = new Set(daBruno.map((item) => item.id))

	assert.ok(daElisa.length < daBruno.length)
	assert.ok(
		daElisa.every((item) => idsBruno.has(item.id)),
		'o escopo só reduz a lista',
	)
	assert.deepEqual(tipos(daElisa), [
		'atraso',
		'data-final',
		'pouco-progresso',
	])

	// Líder consulta outros Subsistemas; sem atividade visível, não há metadado de Sprint.
	assert.equal(store.listarIndicacoes(diego, {}).length, daBruno.length)
	assert.deepEqual(store.listarIndicacoes(carla, {}), [])
})

test('transferência no encerramento da Sprint persiste no histórico da Atividade', () => {
	const atividade = {
		id: 'atv-1',
		titulo: 'Revisar suspensão',
		estado: 'nao-iniciada',
		prazo: null,
		arquivada: false,
		responsaveis: [],
		historico: [],
		alocacao: null,
		sprint: null,
	}
	const sprints = [
		{
			id: 'spr-a',
			nome: 'Sprint A',
			situacao: 'encerrada',
			inicioPlanejado: '2026-10-01',
			fimPlanejado: '2026-10-14',
		},
		{
			id: 'spr-b',
			nome: 'Sprint B',
			situacao: 'planejada',
			inicioPlanejado: '2026-10-15',
			fimPlanejado: '2026-10-28',
		},
	]
	const indicacoes = calcularIndicacoes({
		atividades: [atividade],
		sprints,
		alocacoes: [
			{
				id: 'aloc-a',
				atividadeId: atividade.id,
				sprintId: 'spr-a',
				fechamento: {
					contexto: 'encerramento-sprint',
					destino: { tipo: 'sprint', sprintId: 'spr-b' },
					em: '2026-10-14T18:00:00.000Z',
				},
			},
		],
		hoje: '2026-12-01',
	})

	assert.equal(indicacoes.length, 1)
	assert.equal(indicacoes[0].tipo, 'transferida')
	assert.match(indicacoes[0].mensagem, /Sprint A para a Sprint B/)
})

test('sem identidade a consulta é recusada e a falha simulada chega à tela', () => {
	const store = storeEm(DEPOIS_DO_PRAZO_E_DA_DATA_FINAL)

	assert.throws(() => store.opcoesIndicacoes(null), ErroPermissao)
	assert.throws(() => store.listarIndicacoes(null, {}), ErroPermissao)

	store.simularFalhaNaProximaConsulta()
	assert.throws(() => store.listarIndicacoes(bruno, {}), /indicações/)
	// O sinalizador é de uso único: a consulta seguinte volta a funcionar.
	assert.equal(store.listarIndicacoes(bruno, {}).length, 8)
})

const badge = (overrides) => ({
	id: 'ind-atraso-1',
	tipo: 'atraso',
	gravidade: 'atraso',
	contexto: 'atividade',
	mensagem:
		'O prazo da atividade "Fixar carenagem" venceu em 30/11/2026 e ela continua em andamento.',
	titulo: 'Fixar carenagem',
	atividadeId: 'atv-2',
	sprintId: 'spr-2',
	prazo: '2026-11-30',
	...overrides,
})

test('a retirada para o Backlog leva o sinal da atividade junto', () => {
	const store = storeEm(DEPOIS_DO_PRAZO_E_DA_DATA_FINAL)
	const antes = store.listarIndicacoes(bruno, {})
	const depoisDaRetirada = (() => {
		store.retirarAtividade(bruno, 'spr-2026-2', 'atv-quadro-carenagem', {
			motivo: 'Retirada para revisar o escopo antes de retomar.',
			destino: { tipo: 'backlog' },
		})
		return store.listarIndicacoes(bruno, {})
	})()

	// O estado de trabalho sobrevive à retirada, então o atraso continua.
	const atraso = doTipo(depoisDaRetirada, 'atraso')
	assert.equal(atraso.length, 1)
	assert.equal(atraso[0].atividadeId, 'atv-quadro-carenagem')
	// Sem Alocação vigente, o sinal deixa de apontar para a Sprint.
	assert.equal(atraso[0].sprintId, undefined)
	assert.equal(doTipo(antes, 'atraso')[0].sprintId, 'spr-2026-2')
	// Os demais sinais da Sprint em andamento permanecem.
	assert.equal(doTipo(depoisDaRetirada, 'pouco-progresso').length, 4)
})

const BADGE = '/src/components/pages/atividades/indicacoes/IndicacaoBadge.tsx'
const SINAIS = '/src/components/pages/atividades/indicacoes/IndicacaoSinais.tsx'
const ASSUNTO =
	'/src/components/pages/atividades/indicacoes/IndicacoesDoAssunto.tsx'
const COLUNAS = '/src/components/pages/atividades/quadro/QuadroColunas.tsx'
const CARTAO_SPRINT =
	'/src/components/pages/atividades/sprints/SprintCartao.tsx'

test('o selo traz o rótulo do contrato e nunca depende só de cor', async () => {
	const html = await renderComponent(BADGE, 'IndicacaoBadge', {
		indicacao: badge(),
	})

	assert.ok(html.includes(ROTULOS_TIPO_INDICACAO.atraso))
	assert.match(html, /data-tipo="atraso"/)
	assert.match(html, /data-gravidade="atraso"/)
	assert.match(html, /title="[^"]*venceu em 30\/11\/2026/)
	assert.ok(!/#[0-9a-f]{3,6}/i.test(html), 'nenhuma cor literal no selo')
})

test('a fileira de selos limita os cartões e anuncia o que ficou de fora', async () => {
	const tres = [
		badge(),
		badge({ id: 'ind-2', tipo: 'pouco-progresso', gravidade: 'atencao' }),
		badge({ id: 'ind-3', tipo: 'transferida', gravidade: 'informativa' }),
	]
	const html = await renderComponent(SINAIS, 'IndicacaoSinais', {
		indicacoes: tres,
	})
	const vazio = await renderComponent(SINAIS, 'IndicacaoSinais', {
		indicacoes: [],
	})

	assert.equal(
		[...html.matchAll(/data-tipo=/g)].length,
		2,
		'dois selos no cartão',
	)
	assert.match(html, /aria-hidden="true">\+1</)
	assert.match(html, /class="sr-only">mais 1 indica/)
	assert.equal(vazio, '', 'sem indicação, sem bloco')
})

test('o detalhe do assunto explica a indicação com o texto do contrato', async () => {
	const html = await renderComponent(ASSUNTO, 'IndicacoesDoAssunto', {
		indicacoes: [badge()],
		tituloId: 'detalhe-quadro-indicacoes',
	})
	const vazio = await renderComponent(ASSUNTO, 'IndicacoesDoAssunto', {
		indicacoes: [],
		tituloId: 'detalhe-quadro-indicacoes',
	})

	assert.match(html, /aria-labelledby="detalhe-quadro-indicacoes"/)
	assert.match(
		html,
		/Indicações de andamento e prazo/,
		'o título é o mesmo nos dois painéis',
	)
	assert.match(html, /Prazo: 30\/11\/2026/)
	assert.match(html, /Fixar carenagem/)
	assert.equal(vazio, '')
})

function atividadeNoQuadro(overrides) {
	return {
		id: 'atv-2',
		titulo: 'Fixar carenagem aerodinâmica',
		descricao: 'Atividade compartilhada entre Chassi e Projeto.',
		subsistemaIds: ['chassi'],
		responsaveis: [
			{
				id: 'diego',
				nome: 'Diego Moraes',
				subsistemaId: 'chassi',
				ativo: true,
			},
		],
		prazo: '2026-11-30',
		estimativa: 13,
		arquivada: false,
		arquivamento: null,
		estado: 'em-andamento',
		historico: [],
		alocacao: { id: 'aloc-2', atividadeId: 'atv-2', sprintId: 'spr-2' },
		sprint: {
			id: 'spr-2',
			nome: 'Sprint 2026.2',
			situacao: 'em-andamento',
			inicioPlanejado: '2026-11-16',
			fimPlanejado: '2026-12-01',
			inicioEfetivo: '2026-11-16T12:00:00.000Z',
			fimEfetivo: null,
		},
		criadaEm: '2026-11-14T11:05:00.000Z',
		atualizadaEm: '2026-11-18T13:00:00.000Z',
		capacidades: {
			editar: true,
			arquivar: true,
			atualizarAndamento: true,
			reabrir: true,
		},
		...overrides,
	}
}

test('o cartão do quadro mostra o selo só da própria atividade', async () => {
	const html = await renderComponent(COLUNAS, 'QuadroColunas', {
		atividades: [
			atividadeNoQuadro({ id: 'atv-2', titulo: 'Fixar carenagem' }),
			atividadeNoQuadro({
				id: 'atv-9',
				titulo: 'Instalar telemetria',
				estado: 'nao-iniciada',
			}),
		],
		subsistemas: [{ id: 'chassi', nome: 'Chassi' }],
		indicacoes: [badge()],
		onAbrir: () => {},
	})
	const semSinais = await renderComponent(COLUNAS, 'QuadroColunas', {
		atividades: [
			atividadeNoQuadro({ id: 'atv-9', titulo: 'Instalar telemetria' }),
		],
		subsistemas: [{ id: 'chassi', nome: 'Chassi' }],
		onAbrir: () => {},
	})

	assert.equal([...html.matchAll(/data-tipo="atraso"/g)].length, 1)
	assert.ok(
		html.indexOf('data-tipo="atraso"') > html.indexOf('Fixar carenagem'),
	)
	assert.match(semSinais, /Colunas do quadro de atividades/)
	assert.ok(!semSinais.includes('data-tipo='), 'sem indicação, sem selo')
})

test('o painel resolve cada indicação no contexto onde ela se ajusta', () => {
	assert.deepEqual(destinoDaIndicacao(badge()), {
		to: '/app/atividades/quadro',
		rotulo: 'Ver atividade',
	})
	assert.deepEqual(destinoDaIndicacao(badge({ sprintId: undefined })), {
		to: '/app/atividades/backlog',
		rotulo: 'Ver atividade',
	})
	assert.deepEqual(
		destinoDaIndicacao(
			badge({
				id: 'ind-data-final-spr-2',
				tipo: 'data-final',
				contexto: 'sprint',
				atividadeId: undefined,
			}),
		),
		{ to: '/app/atividades/sprints', rotulo: 'Ver sprint' },
	)
})

test('o cartão da Sprint sinaliza o que é da Sprint, não das atividades', async () => {
	const sprint = {
		id: 'spr-2',
		nome: 'Sprint 2026.2',
		situacao: 'em-andamento',
		inicioPlanejado: '2026-11-16',
		fimPlanejado: '2026-12-01',
		inicioEfetivo: '2026-11-16T12:00:00.000Z',
		fimEfetivo: null,
		totalAtividades: 6,
	}
	const html = await renderComponent(CARTAO_SPRINT, 'SprintCartao', {
		sprint,
		indicacoes: [
			badge(),
			badge({
				id: 'ind-data-final-spr-2',
				tipo: 'data-final',
				gravidade: 'atencao',
				contexto: 'sprint',
				mensagem: 'A Sprint 2026.2 chegou à data final em 01/12/2026.',
				titulo: 'Sprint 2026.2',
				atividadeId: undefined,
				sprintId: 'spr-2',
				prazo: '2026-12-01',
			}),
		],
		onAbrir: () => {},
	})

	assert.equal([...html.matchAll(/data-tipo=/g)].length, 1)
	assert.match(html, /data-tipo="data-final"/)
	assert.ok(html.includes(ROTULOS_TIPO_INDICACAO['data-final']))
	assert.ok(!html.includes('Atraso'))
})
