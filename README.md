<div align="center">

<img src="frontend/src/assets/procobaja-logo.svg" alt="Logo da equipe ProcoBaja" width="96">

# ProcoBaja ERP

**Gestão integrada da equipe Baja SAE da UTFPR — Câmpus Cornélio Procópio.**

Pessoas, subsistemas, atividades, finanças, documentos, competições e normas da equipe em um só lugar, com permissões por perfil e histórico preservado entre gestões.

[![React](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=white)](frontend/package.json)
[![TypeScript](https://img.shields.io/badge/TypeScript-7-3178C6?logo=typescript&logoColor=white)](frontend/package.json)
[![Vite](https://img.shields.io/badge/Vite-8-646CFF?logo=vite&logoColor=white)](frontend/package.json)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind_CSS-4-06B6D4?logo=tailwindcss&logoColor=white)](frontend/package.json)
[![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](backend/pom.xml)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-4-6DB33F?logo=springboot&logoColor=white)](backend/pom.xml)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)](compose.yaml)
[![Docker](https://img.shields.io/badge/Docker_Compose-2496ED?logo=docker&logoColor=white)](compose.yaml)
[![Licença MIT](https://img.shields.io/badge/licen%C3%A7a-MIT-850305)](LICENSE)

[Sobre](#sobre-o-projeto) · [Telas](#telas) · [Módulos](#módulos) · [Como executar](#como-executar) · [Documentação](#documentação) · [Quadro do projeto](https://github.com/orgs/BajaERP/projects/2)

</div>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/imagens/readme/equipe-integrantes-escuro.png">
  <img src="docs/imagens/readme/equipe-integrantes.png" alt="Tela de Equipe e Subsistemas do ProcoBaja ERP, com a lista de integrantes, seus perfis, subsistemas e situação">
</picture>

---

## Sobre o projeto

A **ProcoBaja** é a equipe de extensão da UTFPR de Cornélio Procópio que projeta e constrói um protótipo off-road para as competições **Baja SAE**. Fora da oficina, a equipe precisa organizar integrantes e subsistemas, planejar o trabalho em Sprints, controlar compras e caixa, registrar presença, guardar documentos, preparar eventos e publicar normas internas. Essas informações costumam ficar espalhadas em planilhas e conversas e se perdem a cada troca de gestão.

O **ProcoBaja ERP** reúne essa operação em um único sistema web. Cada pessoa entra com o próprio RA ou SIAPE e vê apenas o que o seu perfil permite. O servidor valida todas as regras, e as alterações ficam registradas para as próximas gestões. O sistema é desenvolvido por alunos como trabalho da disciplina **Oficina de Integração 1**.

**Destaques**

- **Cinco perfis de acesso:** Capitão, Gestor, Líder, Membro e Orientador. O Gestor Financeiro é o Gestor ativo do Subsistema Financeiro.
- **Permissões no servidor:** autenticação por RA ou SIAPE, sessão no servidor e autorização conforme perfil, subsistema e responsabilidade.
- **Histórico de auditoria:** cadastros, transferências, lideranças e sucessões ficam registrados com autor e data.
- **Sprints com indicadores:** Backlog, Quadro e Sprints com avisos de pouco progresso, atraso e atividades sem responsável.
- **Tema claro e escuro**, interface responsiva e um **modo demonstrativo** com dados fictícios para explorar o sistema sem backend.

## Telas

> As imagens usam o modo demonstrativo, com pessoas e dados fictícios.

<table>
  <tr>
    <td width="50%"><img src="docs/imagens/readme/login.png" alt="Tela de login com a marca da equipe à esquerda e o formulário de RA e senha à direita, no tema escuro"></td>
    <td width="50%"><img src="docs/imagens/readme/equipe-subsistemas.png" alt="Cartões dos subsistemas com descrição, Líder, número de integrantes e situação"></td>
  </tr>
  <tr>
    <td align="center"><b>Login</b> por RA ou SIAPE, com tema claro e escuro</td>
    <td align="center"><b>Subsistemas</b> com Líder, integrantes e situação</td>
  </tr>
  <tr>
    <td><img src="docs/imagens/readme/equipe-permissoes.png" alt="Painel lateral de Perfis e permissões listando o que o Capitão pode fazer"></td>
    <td><img src="docs/imagens/readme/equipe-historico.png" alt="Histórico de auditoria com registros de liderança, cadastro e transferência"></td>
  </tr>
  <tr>
    <td align="center"><b>Perfis e permissões</b> consultáveis por perfil</td>
    <td align="center"><b>Histórico de auditoria</b> das alterações da equipe</td>
  </tr>
  <tr>
    <td><img src="docs/imagens/readme/atividades-quadro.png" alt="Quadro da Sprint com colunas Não iniciada, Em andamento, Pausada e Concluída"></td>
    <td><img src="docs/imagens/readme/atividades-backlog.png" alt="Backlog com atividades, subsistemas, responsáveis, prazo, prioridade e estimativa"></td>
  </tr>
  <tr>
    <td align="center"><b>Quadro</b> da Sprint em andamento, com indicações</td>
    <td align="center"><b>Backlog</b> com filtros, prioridade e estimativa</td>
  </tr>
  <tr>
    <td><img src="docs/imagens/readme/atividades-sprints.png" alt="Lista de Sprints agrupadas em Em andamento, Planejada e Encerrada"></td>
    <td><img src="docs/imagens/readme/atividades-quadro-escuro.png" alt="Quadro da Sprint no tema escuro"></td>
  </tr>
  <tr>
    <td align="center"><b>Sprints</b> planejadas, em andamento e encerradas</td>
    <td align="center"><b>Tema escuro</b> em todas as telas</td>
  </tr>
</table>

## Módulos

| Módulo | Estado | O que cobre |
| --- | --- | --- |
| 01 · [Equipe e Subsistemas](docs/projeto/modulos/equipe-e-subsistemas.md) | Integrado à API | Sessão, contas, perfis, liderança, transferências, sucessão do Capitão, responsabilidade financeira e auditoria. |
| 02 · [Atividades e Sprints](docs/projeto/modulos/atividades-e-sprints.md) | Interface no modo demonstrativo | Backlog, Quadro, planejamento de Sprints, alocações, históricos e alertas. |
| 03 · [Gestão Financeira](docs/projeto/modulos/gestao-financeira.md) | Planejado | Solicitações, revisões, aprovações, pagamentos, caixa e previsões. |
| 04 · [Pessoas e Participação](docs/projeto/modulos/pessoas-e-participacao.md) | Planejado | Presença em turnos, frequência, carga horária, diários e participação. |
| 05 · [Documentação](docs/projeto/modulos/documentacao.md) | Planejado | Biblioteca com classificação de acesso, arquivos no Google Drive, versões e restauração. |
| 06 · [Competições e Eventos](docs/projeto/modulos/competicoes-e-eventos.md) | Planejado | Agenda, compromissos, inscrições, logística e resultados. |
| 07 · [Governança](docs/projeto/modulos/governanca.md) | Planejado | Rascunhos, publicação, vigência, ciência e aceite de normas. |
| 08 · [Dashboard e Indicadores](docs/projeto/modulos/dashboard-e-indicadores.md) | Planejado | Cartões e alertas no escopo de cada perfil, a partir dos módulos de origem. |

Os módulos 03 a 08 já têm escopo, issues e estrutura de banco na migração Flyway V11. O andamento de cada entrega está no [quadro do projeto](https://github.com/orgs/BajaERP/projects/2).

## Arquitetura

```mermaid
flowchart LR
    U([Navegador]) -->|HTTPS| F["Frontend<br/>React · TypeScript · Vite"]
    F -->|"/api na mesma origem"| B["Backend<br/>Spring Boot · Spring Security"]
    B -->|"JPA · Flyway"| D[(PostgreSQL 16)]
    B -.->|planejado| G[Google Drive]
```

| Área | Tecnologias |
| --- | --- |
| [Frontend](frontend/) | React 19, TypeScript, Vite, Tailwind CSS 4, React Router e ícones Lucide. Servido por nginx em produção. |
| [Backend](backend/) | Java 21, Spring Boot 4, Spring Security, Spring Data JPA e OpenAPI (Swagger). |
| Banco e infraestrutura | PostgreSQL 16, migrações Flyway, Docker Compose para desenvolvimento e produção, pgAdmin no ambiente local. |

```text
procoBajaERP/
├── frontend/        # Aplicação React (páginas, componentes, serviços e modo demonstrativo)
├── backend/         # API Spring Boot (equipe, atividades, auditoria e segurança)
│   └── src/main/resources/db/migration/   # Migrações Flyway V1 a V11
├── docs/            # Requisitos, módulos, ADRs, diagramas e guias de infraestrutura
├── scripts/         # Backup do PostgreSQL
├── compose*.yaml    # Ambientes Docker Compose (base, dev e prod)
└── CONTEXT.md       # Vocabulário do domínio
```

## Como executar

### Só a interface, em modo demonstrativo

Precisa apenas do Node 22.18 ou mais recente na série 22, ou do Node 24.

```bash
cd frontend
npm ci
npm run dev
```

Abra `http://localhost:5173` e entre com **qualquer RA numérico e qualquer senha**. Os dados são fictícios e ficam no navegador. O menu **Dev**, no topo da tela, troca o perfil da demonstração.

### Sistema completo com Docker

1. Crie o `.env` a partir do [arquivo de exemplo](.env.example) e preencha as variáveis do [guia de desenvolvimento](docs/infraestrutura/docker/docker-dev.md).
2. Na raiz do repositório, execute:

   ```bash
   docker compose -f compose.yaml -f compose.dev.yaml up --build
   ```

3. Abra o [frontend](http://localhost:5173). Para usar a sessão real, defina `VITE_DEMO_MODE=false` e configure o Capitão inicial conforme o guia.

| Serviço | Endereço local |
| --- | --- |
| Frontend | <http://localhost:5173> |
| Backend e Swagger | <http://localhost:8080/swagger-ui.html> |
| pgAdmin | <http://localhost:5050> |

Para publicar o ERP, siga o [guia de produção](docs/infraestrutura/docker/docker-prod.md), incluindo o encaminhamento de `/api` pela mesma origem HTTPS.

### Testes

```bash
# Frontend (a partir de frontend/)
npm run format:check
npm run build
node --experimental-strip-types --test

# Backend (a partir de backend/)
./mvnw test
```

## Documentação

- [Visão geral do projeto](docs/projeto/visao-geral.md) e [documento de projeto (PDF)](docs/projeto/documento-de-projeto.pdf).
- [Requisitos funcionais](docs/projeto/requisitos/funcionais.md), [não funcionais](docs/projeto/requisitos/nao-funcionais.md) e [módulos](docs/projeto/modulos/README.md).
- [Diagramas e modelo relacional](docs/diagramas/README.md) e [guia de modelagem](docs/projeto/modelagem.md).
- [Arquitetura do frontend](frontend/ARCHITECTURE.md), [guia de design](frontend/DESIGN.md) e [arquitetura do backend](backend/ARCHITECTURE.md).
- [Vocabulário do domínio](CONTEXT.md) e [decisões de arquitetura (ADRs)](docs/adr/).
- [Design system no Figma](https://www.figma.com/design/NhEuGEDcNqW2NNMnP614YV/PROCOBAJA-ERP-%C2%B7-UI-Kit---Design-System?node-id=0-1).
- [Issues](https://github.com/BajaERP/procoBajaERP/issues) e [quadro de acompanhamento](https://github.com/orgs/BajaERP/projects/2).

## Equipe

Projeto desenvolvido por alunos da disciplina Oficina de Integração 1:

- **Thales**
- **Diego**
- **João Pedro**
- **Ana Cecília**
- **Carlos**

## Licença

Distribuído sob a [licença MIT](LICENSE). Copyright (c) 2026 BajaERP.
