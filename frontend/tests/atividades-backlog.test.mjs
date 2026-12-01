import assert from 'node:assert/strict'
import test from 'node:test'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { createServer } from 'vite'

async function renderComponent(path, exportName, props) {
	const server = await createServer({
		configFile: false,
		server: { middlewareMode: true, hmr: false },
	})
	try {
		const module = await server.ssrLoadModule(path)
		return renderToStaticMarkup(
			React.createElement(module[exportName], props),
		)
	} finally {
		await server.close()
	}
}

const opcoes = {
	capacidades: {
		consultar: true,
		criar: false,
		editar: false,
		arquivar: false,
	},
	consulta: {
		subsistemas: [
			{ id: 'chassi', nome: 'Chassi' },
			{ id: 'eletrica', nome: 'Elétrica' },
		],
		responsaveis: [
			{ id: 'elisa', nome: 'Elisa Costa', subsistemaId: 'chassi', ativo: true },
			{
				id: 'isabela',
				nome: 'Isabela Ferreira',
				subsistemaId: 'projeto',
				ativo: true,
			},
		],
	},
	criacao: null,
}

const atividade = {
	id: 'atv-1',
	titulo: 'Integrar carenagem aerodinâmica',
	descricao: 'Revisão conjunta entre Chassi e Elétrica.',
	subsistemaIds: ['chassi', 'eletrica'],
	responsaveis: [
		{ id: 'elisa', nome: 'Elisa Costa', subsistemaId: 'chassi', ativo: true },
		{
			id: 'isabela',
			nome: 'Isabela Ferreira',
			subsistemaId: 'projeto',
			ativo: true,
		},
	],
	prazo: null,
	prioridade: 'URGENTE',
	estimativa: null,
	arquivada: false,
	arquivamento: null,
	criadaEm: '2026-11-10T12:00:00.000Z',
	atualizadaEm: '2026-11-11T12:00:00.000Z',
}

test('estado de carregamento do backlog é anunciado', async () => {
	const html = await renderComponent(
		'/src/components/pages/atividades/BacklogEstados.tsx',
		'BacklogCarregando',
		{},
	)
	assert.match(html, /role="status"/)
	assert.match(html, /Carregando backlog/)
})

test('estado vazio diferencia ausência de filtros e de resultados', async () => {
	const semFiltros = await renderComponent(
		'/src/components/pages/atividades/BacklogEstados.tsx',
		'BacklogVazio',
		{ comFiltros: false },
	)
	assert.match(semFiltros, /Nenhuma atividade no backlog/)
	const comFiltros = await renderComponent(
		'/src/components/pages/atividades/BacklogEstados.tsx',
		'BacklogVazio',
		{ comFiltros: true, onLimparFiltros: () => {} },
	)
	assert.match(comFiltros, /Nenhuma atividade encontrada/)
	assert.match(comFiltros, /Limpar filtros/)
})

test('estado de erro oferece nova tentativa', async () => {
	const html = await renderComponent(
		'/src/components/pages/atividades/BacklogEstados.tsx',
		'BacklogErro',
		{
			mensagem: 'Não foi possível carregar o backlog demonstrativo.',
			onTentarNovamente: () => {},
		},
	)
	assert.match(html, /role="alert"/)
	assert.match(html, /Falha ao carregar o backlog/)
	assert.match(html, /Não foi possível carregar o backlog demonstrativo/)
	assert.match(html, /Tentar novamente/)
})

test('detalhe em modo consulta exibe dados e oculta ações de edição', async () => {
	const html = await renderComponent(
		'/src/components/pages/atividades/DetalheAtividade.tsx',
		'DetalheAtividade',
		{
			atividade,
			opcoes,
			capacidades: { editar: false, arquivar: false },
			onClose: () => {},
		},
	)
	assert.match(html, /Integrar carenagem aerodinâmica/)
	assert.match(html, /Compartilhada/)
	assert.match(html, /Chassi/)
	assert.match(html, /Elétrica/)
	assert.match(html, /Elisa Costa/)
	assert.match(html, /Isabela Ferreira/)
	assert.match(html, /outro subsistema/)
	assert.match(html, /Sem estimativa/)
	assert.match(html, /Seu perfil pode consultar esta atividade/)
	assert.doesNotMatch(html, /Editar/)
	assert.doesNotMatch(html, /Arquivar/)
	assert.match(html, />Fechar</)
})

test('lista do backlog renderiza tabela, estado compartilhado e ações', async () => {
	const html = await renderComponent(
		'/src/components/pages/atividades/BacklogLista.tsx',
		'BacklogLista',
		{
			atividades: [atividade],
			opcoes,
			onAbrir: () => {},
		},
	)
	assert.match(html, /Atividades do backlog/)
	assert.match(html, />Atividade</)
	assert.match(html, /Prioridade/)
	assert.match(html, /Urgente/)
	assert.match(html, /Compartilhada/)
	assert.match(html, /Elisa Costa/)
	assert.match(html, /1 pontos|—/)
	assert.match(html, /Detalhes/)
	assert.match(html, /Ver detalhes/)
})

test('formulário de atividade oferece prioridades do contrato', async () => {
	const html = await renderComponent(
		'/src/components/pages/atividades/FormularioAtividade.tsx',
		'FormularioAtividade',
		{
			opcoes: {
				capacidades: {
					consultar: true,
					criar: true,
					editar: true,
					arquivar: true,
				},
				consulta: opcoes.consulta,
				criacao: opcoes.consulta,
			},
			onClose: () => {},
			onSalvo: () => {},
		},
	)
	assert.match(html, /Prioridade/)
	assert.match(html, /<option value="MEDIA" selected="">Média<\/option>/)
	assert.match(html, /<option value="URGENTE">Urgente<\/option>/)
})

test('filtros apresentam rótulos, opções e contagem', async () => {
	const html = await renderComponent(
		'/src/components/pages/atividades/BacklogFiltros.tsx',
		'BacklogFiltros',
		{
			filtros: {},
			subsistemas: [
				{ id: 'gestao', nome: 'Gestão' },
				{ id: 'freios', nome: 'Freios' },
			],
			responsaveis: [
				{ id: 'ana', nome: 'Ana Ribeiro', subsistemaId: null },
			],
			total: 1,
			onChange: () => {},
		},
	)
	assert.match(html, /Buscar atividade/)
	assert.match(html, /<option value="freios">Freios<\/option>/)
	assert.match(html, /Ana Ribeiro/)
	assert.match(html, /1 atividade listada/)
	assert.match(html, /Incluir atividades arquivadas/)
})
