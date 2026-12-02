# Contrato da API · Competições e Eventos (Módulo 06)

Contrato compartilhado entre backend e frontend para o Módulo 06 (**Competições e Eventos**), referente à issue `#62` (`[M06-01]`) e às entregas dependentes (`#83`, `#113`, `#114`, `#115`, `#116`, `#117`), além das fronteiras explícitas com **Pessoas e Participação** (`#150` / Módulo 04), **Documentação** (`#124` / Módulo 05) e **Financeiro** (Módulo 03).

- **Referências:** [Guia do módulo](../modulos/competicoes-e-eventos.md) · [Guia de modelagem](../modelagem.md) · [Vocabulário do domínio](../../../CONTEXT.md) · [Arquitetura do backend](../../../backend/ARCHITECTURE.md)
- **Limite de escopo de banco:** o contrato usa integralmente o esquema vigente na `develop` (`DBML v6`, migrações Flyway `V1` a `V11`), sem criar nem alterar tabelas, colunas, índices ou restrições.
- **Decisão de autorização:** como as migrações `V1` a `V11` não semeiam códigos do Módulo 06 na tabela `permissoes`, a autorização das rotas e dos comandos valida o `Perfil` do `UsuarioAutenticado` e o escopo contextual diretamente no backend (Reunião exclusiva do Subsistema do Líder, delegação em `evento_responsaveis` para Participação e Logística, e recorte de `COMPETICAO` para Orientador). O `GESTOR` com `gestorFinanceiro: true` conserva exatamente as mesmas permissões do `GESTOR` neste módulo.

---

## 1. Sessão, CSRF, formatos e convenções

- **Autenticação e sessão:** sessão no servidor via cookie `JSESSIONID` (`HttpOnly`), enviada com `credentials: "same-origin"` ([ADR 0001](../../adr/0001-sessao-no-servidor.md)).
- **Proteção CSRF:** todas as requisições que alteram estado (`POST`, `PUT`, `DELETE`) exigem o token obtido em `GET /api/auth/csrf` (cookie `XSRF-TOKEN`) reenviado no cabeçalho `X-XSRF-TOKEN`.
- **Bloqueio por Senha provisória:** qualquer rota de `/api/eventos/**` retorna `403 Forbidden` (via `TrocaDeSenhaPendenteHandler`) enquanto `trocaDeSenhaPendente` for `true`.
- **Sessão ausente ou expirada:** retorna `401 Unauthorized`.
- **Identificadores e campos:** IDs numéricos (`number` / `Long`), propriedades JSON em `camelCase`, `Content-Type: application/json`.
- **Datas e fuso horário:**
  - Datas civis (`LocalDate`): formato ISO-8601 `AAAA-MM-DD` (`inscricaoInicio`, `inscricaoFim`, `dataInscricao`, filtros `inicio`/`fim` em consulta por período).
  - Instantes (`OffsetDateTime` / `timestamptz`): formato ISO-8601 com offset explícito (ex.: `"2026-11-20T19:00:00-03:00"` ou UTC `"2026-11-20T22:00:00Z"`).
  - Toda regra de calendário, filtro por intervalo de datas civis (`inicio` e `fim`), janela de inscrição em Competição e classificação temporal (`FUTURO`, `EM_ANDAMENTO`, `REALIZADO`) usa o fuso **`America/Sao_Paulo`** (relógio de servidor injetável `RelogioEventos` para testes determinísticos).
- **Referências curtas reutilizadas:**
  - `Resumo`: `{ "id": number, "nome": string }`
  - `UsuarioEventoResumo`: `{ "id": number, "nome": string, "ativo": boolean, "perfil": Perfil }`
  - `SubsistemaEventoResumo`: `{ "id": number, "nome": string, "ativo": boolean }`
  - `EventoResponsavelResumo`: `{ "usuario": UsuarioEventoResumo, "registraParticipacao": boolean, "gerenciaLogistica": boolean }`

---

## 2. Domínios e enums

| Tipo | Valores aceitos / expostos | Observações |
|---|---|---|
| `TipoEvento` | `REUNIAO`, `TESTE_CAMPO`, `WORKSHOP`, `COMPETICAO`, `OUTRO` | Mapeado em `eventos.tipo` (`tipo_evento`). Subtabelas `reunioes` (`tipo_evento = 'REUNIAO'`) e `competicoes` (`tipo_evento = 'COMPETICAO'`) possuem FK composta `(evento_id, tipo_evento) -> eventos(id, tipo)` e são imutáveis quanto ao `tipo` após criação (`422` se tentar trocar o tipo em edição). |
| `SituacaoEvento` | `FUTURO`, `EM_ANDAMENTO`, `REALIZADO`, `CANCELADO` | Derivada no servidor: `CANCELADO` se `canceladoEm != null`; caso contrário, compara `agora` com `[inicioEm, fimEm]` (`agora < inicioEm` → `FUTURO`; `fimEm != null && agora >= fimEm` ou `fimEm == null && agora >= inicioEm` → `REALIZADO`; entre `inicioEm` e `fimEm` → `EM_ANDAMENTO`). |
| `SituacaoChamadaEvento` | `NAO_INICIADA`, `PENDENTE`, `FINALIZADA` | Leitura desacoplada de `participacoes_eventos`: `NAO_INICIADA` quando não há registros; `PENDENTE` quando há registros sem validação final; `FINALIZADA` quando existe ao menos um registro com `validado_em IS NOT NULL`. |
| `TipoLogistica` | `TRANSPORTE`, `HOSPEDAGEM`, `ALIMENTACAO`, `EQUIPAMENTO`, `OUTRO` | Mapeado em `logistica_eventos.tipo` (`tipo_logistica`). |
| `StatusInscricaoCompeticao` | `PENDENTE`, `CONFIRMADA`, `CANCELADA` | Mapeado em `inscricoes_competicao.status` (`varchar(60)`). |

---

## 3. Visibilidade, permissões e capacidades (`capacidades`)

O servidor filtra os dados, rejeita operações não autorizadas e devolve objetos `capacidades` para orientar a interface sem duplicar regra de negócio no cliente.

### 3.1 Matriz de acesso por Perfil

| Ação / Consulta | `CAPITAO_ADMIN` | `GESTOR` (inclui Financeiro) | `LIDER` | `MEMBRO` | `ORIENTADOR` |
|---|---|---|---|---|---|
| **Ler agenda, detalhe, logística, inscrições, resultados e remarcações** | Todos os Eventos (inclusive cancelados) | Todos os Eventos (inclusive cancelados) | Todos os Eventos | Todos os Eventos | **Somente Eventos com `tipo == COMPETICAO`** (qualquer acesso direto a outro `tipo` retorna `404`) |
| **Criar Evento** | Qualquer `TipoEvento` | Qualquer `TipoEvento` | Apenas `REUNIAO` **exclusiva do próprio Subsistema** (`dosGestores == false` e `subsistemaIds == [subsistemaDoLider]`, Subsistema ativo) | Não (`403`) | Não (`403`) |
| **Editar Evento** (`PUT /api/eventos/{id}`) | Qualquer Evento não cancelado | Qualquer Evento não cancelado | Apenas `REUNIAO` não cancelada **exclusiva do próprio Subsistema** | Não (`403`) | Não (`403`) |
| **Designar Responsável por chamada e Logística** | Qualquer Evento não cancelado | Qualquer Evento não cancelado | Apenas `REUNIAO` não cancelada **exclusiva do próprio Subsistema** | Não (`403`) | Não (`403`) |
| **Remarcar Evento** (`POST /api/eventos/{id}/remarcacao`) | Qualquer Evento não cancelado | Qualquer Evento não cancelado | Apenas `REUNIAO` não cancelada **exclusiva do próprio Subsistema** | Não (`403`) | Não (`403`) |
| **Cancelar Evento** (`POST /api/eventos/{id}/cancelamento`) | Qualquer Evento não cancelado | Qualquer Evento não cancelado | Apenas `REUNIAO` não cancelada **exclusiva do próprio Subsistema** | Não (`403`) | Não (`403`) |
| **Auto-inscrição / cancelar própria inscrição em Competição** | Sim (própria) e administra de terceiros | Sim (própria) e administra de terceiros | Sim (própria, respeitando janela da Competição) | Sim (própria, respeitando janela da Competição) | Não (`403`) |
| **Administrar Inscrições de terceiros e confirmar/cancelar vagas** | Sim | Sim | Não (`403`) | Não (`403`) | Não (`403`) |
| **Gerenciar Logística do Evento** (criar, editar, remover itens) | Qualquer Evento não cancelado | Qualquer Evento não cancelado | Se designado em `evento_responsaveis` com `gerenciaLogistica == true` (qualquer Evento não cancelado) | Se designado em `evento_responsaveis` com `gerenciaLogistica == true` (qualquer Evento não cancelado) | Não (`403`) |
| **Registrar, editar e remover Resultados de Competição** | Qualquer `COMPETICAO` não cancelada | Qualquer `COMPETICAO` não cancelada | Não (`403`) | Não (`403`) | Não (`403`) |

**Regras adicionais de escopo e consistência:**
1. **Regra do Responsável pela chamada (`registraParticipacao`) vs. Logística (`gerenciaLogistica`):** são papéis independentes em `evento_responsaveis`. Quem tem apenas `registraParticipacao: true` não ganha acesso à Logística, e quem tem apenas `gerenciaLogistica: true` não recebe permissão automática de chamada.
2. **Evento cancelado:** continua visível na agenda (oculto por padrão quando `incluirCancelados=false` em `GET /api/eventos`, ou incluído via `incluirCancelados=true`) e acessível em `GET /api/eventos/{id}`, mantendo íntegros histórico de remarcações, inscrições, logística e resultados para auditoria. Qualquer comando de alteração sobre Evento já cancelado retorna **`422 Unprocessable Content`**.
3. **Cancelamento de Reunião pelo Líder:** se o Líder tentar cancelar uma `REUNIAO` com `dosGestores == true`, uma `REUNIAO` com mais de um Subsistema (compartilhada) ou um Evento de outro tipo (`TESTE_CAMPO`, `WORKSHOP`, `COMPETICAO`, `OUTRO`), a API responde **`403 Forbidden`**.

### 3.2 Objetos `capacidades`

- **`CapacidadesModuloEventos`** (retornado em `GET /api/eventos/opcoes` e `GET /api/eventos`):
  - `podeCriarQualquerEvento: boolean` (`true` para `CAPITAO_ADMIN` e `GESTOR`)
  - `podeCriarReuniaoProprioSubsistema: boolean` (`true` para `LIDER` com Subsistema ativo vinculado)
  - `tiposCriaveis: TipoEvento[]`
- **`CapacidadesEvento`** (retornado no resumo e no detalhe de cada Evento):
  - `podeEditar: boolean`
  - `podeDesignarResponsaveis: boolean`
  - `podeRemarcar: boolean`
  - `podeCancelar: boolean`
  - `podeGerenciarLogistica: boolean`
  - `podeGerenciarInscricoes: boolean` (`CAPITAO_ADMIN` / `GESTOR` em `COMPETICAO` não cancelada)
  - `podeAutoInscrever: boolean` (qualquer `Perfil != ORIENTADOR` em `COMPETICAO` não cancelada com janela aberta)
  - `podeRegistrarResultados: boolean` (`CAPITAO_ADMIN` / `GESTOR` em `COMPETICAO` não cancelada)

---

## 4. Endpoints do Módulo 06

### 4.1 Opções da tela (`GET /api/eventos/opcoes`) — `#83`

Retorna `capacidadesModulo`, `tipos` (`TipoEvento[]`), `tiposLogistica` (`TipoLogistica[]`), `subsistemasAtivos` (`SubsistemaEventoResumo[]`) e `membrosAtivos` (`UsuarioEventoResumo[]` para seleção de `responsavelPrincipal`, responsáveis de chamada e logística).

### 4.2 Agenda, filtros e busca (`GET /api/eventos`) — `#83`

Query parameters opcionais:
- `tipo`: `TipoEvento` (se `ORIENTADOR` passar tipo diferente de `COMPETICAO`, retorna lista vazia).
- `inicio`: `LocalDate` (`AAAA-MM-DD`, início inclusivo no fuso `America/Sao_Paulo`: eventos com `coalesce(fim_em, inicio_em) >= inicio 00:00:00-03:00`).
- `fim`: `LocalDate` (`AAAA-MM-DD`, fim inclusivo no fuso `America/Sao_Paulo`: eventos com `inicio_em < (fim + 1 dia) 00:00:00-03:00`).
- `subsistemaId`: `number` (filtra Reuniões associadas em `reunioes_subsistemas`).
- `incluirCancelados`: `boolean` (padrão `false`).
- `busca`: `string` (case-insensitive em `nome`, `descricao`, `local_nome`, `cidade`).

Ordenação padrão: `inicio_em ASC, id ASC`.

### 4.3 Cadastro e edição (`POST /api/eventos`, `GET /api/eventos/{id}`, `PUT /api/eventos/{id}`) — `#83`

Payload de criação (`POST`) e edição (`PUT`):

```json
{
  "tipo": "COMPETICAO",
  "nome": "Baja SAE Brasil Nacional 2026",
  "descricao": "Etapa nacional em São José dos Campos.",
  "inicioEm": "2026-11-19T08:00:00-03:00",
  "fimEm": "2026-11-22T18:00:00-03:00",
  "localNome": "Parque Tecnológico",
  "cidade": "São José dos Campos",
  "uf": "SP",
  "responsavelPrincipalUsuarioId": 4,
  "reuniao": null,
  "competicao": {
    "edicao": "2026",
    "desafioTecnico": "Redução de massa não suspensa",
    "modeloVeiculo": "PB-26",
    "inscricaoInicio": "2026-10-01",
    "inscricaoFim": "2026-11-05",
    "observacoes": "Levar documentação técnica do chassi."
  }
}
```

Quando `tipo == REUNIAO`:
```json
"reuniao": {
  "pauta": "Fechamento do pacote aerodinâmico",
  "resumo": null,
  "semanal": true,
  "dosGestores": false,
  "subsistemaIds": [2]
}
```

**Validações principais (`400` / `422`):**
- `inicioEm` obrigatório; quando `fimEm != null`, exige `fimEm >= inicioEm` (`chk_periodo_evento`).
- `uf`, quando informado, exige exatamente 2 letras maiúsculas (normalizado antes de validar).
- `responsavelPrincipalUsuarioId`, quando informado, exige Usuário existente e `ativo == true`.
- `tipo == REUNIAO`: `reuniao` obrigatório; se `dosGestores == false`, exige ao menos 1 Subsistema válido em `subsistemaIds`. Para `LIDER`, exige `dosGestores == false` e `subsistemaIds == [lider.subsistemaId]` (`403` caso contrário).
- `tipo == COMPETICAO`: `competicao` obrigatório; se `inscricaoInicio != null && inscricaoFim != null`, exige `inscricaoFim >= inscricaoInicio` (`chk_periodo_inscricao`).
- `PUT /api/eventos/{id}` não aceita alteração do campo `tipo` (`422`) nem edição de Evento cancelado (`422`).
- Ordem transacional de persistência: salvar e `flush()` de `eventos` antes de inserir em `reunioes` ou `competicoes`, satisfazendo a FK composta `(evento_id, tipo_evento)`.

### 4.4 Designação de responsáveis (`PUT /api/eventos/{id}/responsavel-chamada`) — `#113`

Payload:
```json
{
  "responsaveis": [
    {
      "usuarioId": 7,
      "registraParticipacao": true,
      "gerenciaLogistica": false
    }
  ]
}
```

- Atalho também aceito pelo mesmo endpoint ou via flags explícitas: se ambos `registraParticipacao` e `gerenciaLogistica` forem `false`, o vínculo é rejeitado (`422`).
- Exige usuários ativos (`422` para inativo; `404` para usuário inexistente). Não é permitido atribuir responsabilidade operacional a Usuário com perfil `ORIENTADOR` (`422`).
- A atualização substitui a lista de `evento_responsaveis` do Evento de forma idempotente (ou preserva o papel de logística quando `atualizarApenasChamada` — padrão explícito do endpoint `PUT /api/eventos/{id}/responsavel-chamada`: atualiza exatamente a lista completa de `evento_responsaveis` quando enviada com ambos os flags, garantindo consistência atômica, e reflete em `responsaveis[]` no detalhe do Evento).
- Em `PUT /api/eventos/{id}/logistica/responsaveis` (ou pelo próprio `PUT /api/eventos/{id}/responsavel-chamada`), `#116` pode atualizar especificamente delegações de logística sem sobrescrever quem apenas faz chamada, e vice-versa:
  - `PUT /api/eventos/{id}/responsavel-chamada`: recebe `{ "usuarioIds": number[] }` **ou** `{ "responsaveis": [...] }`. Quando recebe `usuarioIds`, marca `registraParticipacao = true` apenas para os IDs listados, **preservando** vínculos com `gerenciaLogistica = true` e removendo registros que ficarem com ambos os flags `false`.
  - `PUT /api/eventos/{id}/logistica/responsaveis` (`#116`): recebe `{ "usuarioIds": number[] }` e marca `gerenciaLogistica = true` apenas para os IDs listados, **preservando** vínculos com `registraParticipacao = true`.

### 4.5 Remarcação e cancelamento (`#114`)

- **`POST /api/eventos/{id}/remarcacao`**:
  ```json
  {
    "inicioEm": "2026-11-21T10:00:00-03:00",
    "fimEm": "2026-11-21T12:00:00-03:00",
    "motivo": "Transferida por conflito com prova da UTFPR."
  }
  ```
  - Exige `fimEm == null || !fimEm.isBefore(inicioEm)` (`422`).
  - Se a chamada final já foi registrada (`situacaoChamada == FINALIZADA`), `motivo` é **obrigatório** (não pode ser nulo/vazio → `422`). Antes da chamada final, `motivo` é opcional.
  - Grava registro em `historico_remarcacoes_eventos` com `inicio_anterior`, `fim_anterior`, `inicio_novo`, `fim_novo`, `motivo`, `alterado_por_usuario_id`, `alterado_em` e atualiza `eventos.inicio_em` / `eventos.fim_em`.
  - Se `inicioEm` e `fimEm` forem idênticos aos atuais, rejeita com `422`.

- **`GET /api/eventos/{id}/remarcacoes`**: lista o histórico em ordem decrescente (`alterado_em DESC, id DESC`), incluindo indicador `aposChamadaFinal: boolean` calculado pelo contexto atual ou snapshot de chamada se existente.

- **`POST /api/eventos/{id}/cancelamento`**:
  ```json
  {
    "motivo": "Chuva intensa inviabilizou a pista."
  }
  ```
  - `motivo` obrigatório (`@NotBlank`).
  - Grava `cancelado_em`, `cancelado_por_usuario_id`, `motivo_cancelamento`.
  - Se já estiver cancelado, retorna `422 Unprocessable Content`.
  - Preserva histórico de remarcações, inscrições, logística e resultados.

### 4.6 Inscrições em Competições (`#115`)

Disponível apenas para Eventos com `tipo == COMPETICAO` (outros tipos retornam `422`).
Janela de inscrição: se `inscricaoInicio != null && hoje < inscricaoInicio` ou `inscricaoFim != null && hoje > inscricaoFim` (fuso `America/Sao_Paulo`), auto-inscrição de `LIDER` / `MEMBRO` retorna `422`. (`CAPITAO_ADMIN` e `GESTOR` podem administrar inscrições inclusive para ajustes administrativos, mas criação em Evento cancelado sempre retorna `422`).

- **`GET /api/eventos/{id}/inscricoes`**: lista todas as inscrições da Competição (para `ORIENTADOR` ou qualquer Perfil autenticado com acesso ao Evento).
- **`POST /api/eventos/{id}/inscricoes`**:
  - Auto-inscrição (`usuarioId` omitido ou igual ao usuário autenticado): nasce com `status = "PENDENTE"`, `dataInscricao = hoje (America/Sao_Paulo)`. Se já existir inscrição ativa (`PENDENTE` ou `CONFIRMADA`), retorna **`409 Conflict`**. Se o usuário tinha inscrição `CANCELADA`, reabre para `PENDENTE` atualizando `dataInscricao` e `observacoes` (respeitando o índice único `(competicao_evento_id, usuario_id)`).
  - Administração por `CAPITAO_ADMIN`/`GESTOR` (`usuarioId` de terceiro): exige usuário ativo e diferente de `ORIENTADOR` (`422` se inativo ou `ORIENTADOR`); pode informar `status` inicial (`PENDENTE` ou `CONFIRMADA`).
  - Concorrência: índice único `(competicao_evento_id, usuario_id)` capturado no serviço/repositorio como `409 Conflict` amigável (`DataIntegrityViolationException`), evitando `500` em requisições simultâneas.
- **`PUT /api/eventos/{id}/inscricoes/{inscricaoId}`**:
  - Somente `CAPITAO_ADMIN` / `GESTOR` para confirmar (`CONFIRMADA`), retornar para `PENDENTE` ou cancelar (`CANCELADA`) a inscrição de qualquer integrante, com `observacoes`.
  - O próprio integrante (`!= ORIENTADOR`) pode cancelar sua própria inscrição (`DELETE /api/eventos/{id}/inscricoes/minha` ou `PUT` com `status = CANCELADA` na própria inscrição enquanto Evento não estiver cancelado).
- **`DELETE /api/eventos/{id}/inscricoes/minha`**: cancela (transiciona para `CANCELADA`) a própria inscrição do usuário autenticado na Competição; retorna `404` se não houver inscrição ativa/existente.

### 4.7 Logística de Eventos (`#116`)

Quem pode gerenciar: `CAPITAO_ADMIN`, `GESTOR`, ou usuário designado em `evento_responsaveis` com `gerencia_logistica == true` para o Evento em questão (qualquer outro Perfil → `403`).

- **`GET /api/eventos/{id}/logistica`**: lista todos os itens de `logistica_eventos` do Evento ordenados por `inicio_em ASC NULLS LAST, id ASC`.
- **`POST /api/eventos/{id}/logistica`**: cria item de logística:
  ```json
  {
    "tipo": "TRANSPORTE",
    "descricao": "Fretamento de van para equipe e protótipo.",
    "localReferencia": "Campus Cornélio Procópio -> SJC",
    "inicioEm": "2026-11-18T21:00:00-03:00",
    "fimEm": "2026-11-19T06:00:00-03:00",
    "transporteCompartilhado": true,
    "equipeParceira": "Baja UEL",
    "auxilioRecebido": true,
    "instituicaoAuxilio": "UTFPR",
    "descricaoAuxilio": "Diárias estudantis e combustível parcial.",
    "observacoes": "Confirmar nota fiscal antes da viagem."
  }
  ```
  - Validações alinhadas às constraints do banco:
    - `auxilioRecebido == true` exige `instituicaoAuxilio` não vazio (`chk_auxilio_coerente` → `422`).
    - `auxilioRecebido == false` proíbe `instituicaoAuxilio` e `descricaoAuxilio` preenchidos (`chk_auxilio_coerente` → `422`).
    - Quando `inicioEm != null && fimEm != null`, exige `fimEm >= inicioEm` (`chk_logistica_periodo` → `422`).
- **`PUT /api/eventos/{id}/logistica/{logisticaId}`**: atualiza item existente (404 se `logisticaId` não pertencer ao Evento).
- **`DELETE /api/eventos/{id}/logistica/{logisticaId}`**: remove item existente (`204 No Content`).
- **`PUT /api/eventos/{id}/logistica/responsaveis`**: delega ou revoga `gerenciaLogistica` para `{ "usuarioIds": number[] }` (`CAPITAO_ADMIN`, `GESTOR` ou `LIDER` em `REUNIAO` exclusiva do próprio Subsistema).

### 4.8 Resultados de Competições (`#117`)

Disponível apenas para Eventos com `tipo == COMPETICAO` (outros tipos retornam `422`). Leitura liberada para todos os Perfis (inclusive `ORIENTADOR`); escrita (`POST`/`PUT`/`DELETE`) exclusiva de `CAPITAO_ADMIN` e `GESTOR` em Competição não cancelada.

- **`GET /api/eventos/{id}/resultados`**: lista registros de `resultados_competicao` ordenados por `posicao ASC NULLS LAST, id ASC`.
- **`POST /api/eventos/{id}/resultados`**:
  ```json
  {
    "modalidade": "Enduro de Resistência",
    "posicao": 4,
    "pontuacao": 342.500,
    "descricao": "Completou 4 horas sem quebra estrutural."
  }
  ```
  - `modalidade` obrigatório (`@NotBlank`, até 140 chars).
  - Pelo menos um entre `posicao`, `pontuacao` ou `descricao` deve ser informado (`chk_resultado_informado` → `422`).
  - `posicao`, quando informada, deve ser `>= 1` (`422`).
  - `pontuacao`, quando informada, deve ser `>= 0` (`numeric(12,3)`).
- **`PUT /api/eventos/{id}/resultados/{resultadoId}`**: atualiza o resultado (`404` se não pertencer à Competição).
- **`DELETE /api/eventos/{id}/resultados/{resultadoId}`**: exclui o resultado (`204 No Content`).

---

## 5. Contratos com outros módulos e degradação graciosa

Este módulo mantém fronteiras explícitas e desacopladas com os demais módulos do ERP:

1. **Pessoas e Participação (Módulo 04 — issue `#150`):**
   - **O que `#150` consome de Competições e Eventos:** lê `eventos` e `evento_responsaveis.registra_participacao` para habilitar a chamada do evento apenas aos usuários designados (além de Capitão/Gestor).
   - **O que Competições e Eventos consome de Pessoas/Participação:** consulta apenas a tabela `participacoes_eventos` de forma resiliente para derivar `situacaoChamada` (`NAO_INICIADA` / `PENDENTE` / `FINALIZADA`) e exigir `motivo` na remarcação após chamada finalizada.
   - **Quando indisponível (antes do merge de `#78` / `#150` ou sem registros em `participacoes_eventos`):** todas as rotas de `/api/eventos/**` funcionam normalmente, devolvendo `situacaoChamada: "NAO_INICIADA"` e aceitando remarcação sem bloqueio de chamada final.

2. **Documentação (Módulo 05 — issue `#124`):**
   - **O que `#124` integra:** associa documentos externos (regulamento da competição, atas de reunião, listas de viagem) ao Evento via vínculos documentais definidos no Módulo 05.
   - **Quando indisponível:** o detalhe de `GET /api/eventos/{id}` entrega integralmente os metadados do Evento, subdetalhes de Reunião/Competição, responsáveis, histórico de remarcações, logística, inscrições e resultados sem campo dependente de Documento.

3. **Financeiro (Módulo 03):**
   - **Fronteira:** o campo `logistica_eventos.auxilio_recebido` / `instituicao_auxilio` / `descricao_auxilio` registra o contexto logístico/institucional da viagem ou evento sem lançar receita ou despesa contábil em `movimentacoes_financeiras`. Vínculos financeiros formais (`evento_id` em movimentações/reembolsos) permanecem geridos pelo Módulo 03.
   - **Quando indisponível:** cadastro, edição, consulta e remoção de `logistica_eventos` operam sem dependência de caixa, categorias financeiras ou reembolsos.

---

## 6. Padrão de erros (ProblemDetail RFC 9457)

Todas as respostas de erro seguem `TratadorDeErros` (`application/problem+json`):

| Status | Causa típica | Exemplo de `detail` |
|---|---|---|
| `400 Bad Request` | Bean Validation / parâmetro malformado | `"Confira os campos destacados."` |
| `401 Unauthorized` | Sessão ausente ou expirada | — |
| `403 Forbidden` | Perfil/escopo sem permissão (ex.: `MEMBRO` criando Evento, `LIDER` cancelando Reunião compartilhada, usuário sem `gerenciaLogistica` alterando Logística, ou `trocaDeSenhaPendente == true`) | `"Apenas Capitão, Gestor ou o Líder do único Subsistema participante pode cancelar esta reunião."` |
| `404 Not Found` | Evento, inscrição, logística ou resultado inexistente, de outro Evento, ou fora do escopo de `ORIENTADOR` | `"Evento não encontrado."` |
| `409 Conflict` | Usuário já possui inscrição ativa (`PENDENTE` ou `CONFIRMADA`) na Competição | `"Este integrante já possui uma inscrição ativa nesta competição."` |
| `422 Unprocessable Content` | Regra de negócio ou consistência temporal (`fimEm < inicioEm`, troca de `tipo`, operação em Evento cancelado, auxílio incoerente, remarcação sem motivo após chamada finalizada) | `"Informe o motivo da remarcação após a chamada final do evento."` |

---

## 7. Exemplos de referência para mocks e testes de integração

### 7.1 Detalhe de Competição (`GET /api/eventos/10`)

```json
{
  "id": 10,
  "tipo": "COMPETICAO",
  "situacao": "FUTURO",
  "situacaoChamada": "NAO_INICIADA",
  "nome": "Baja SAE Brasil Nacional 2026",
  "descricao": "Etapa nacional em São José dos Campos.",
  "inicioEm": "2026-11-19T08:00:00-03:00",
  "fimEm": "2026-11-22T18:00:00-03:00",
  "localNome": "Parque Tecnológico",
  "cidade": "São José dos Campos",
  "uf": "SP",
  "criadoPor": { "id": 1, "nome": "Diego Corte" },
  "responsavelPrincipal": { "id": 4, "nome": "Ana Paula", "ativo": true, "perfil": "LIDER" },
  "criadoEm": "2026-10-01T10:00:00-03:00",
  "cancelamento": null,
  "reuniao": null,
  "competicao": {
    "edicao": "2026",
    "desafioTecnico": "Redução de massa não suspensa",
    "modeloVeiculo": "PB-26",
    "inscricaoInicio": "2026-10-01",
    "inscricaoFim": "2026-11-05",
    "inscricoesAbertas": true,
    "observacoes": "Levar documentação técnica do chassi.",
    "totalInscricoesAtivas": 18,
    "totalInscricoesConfirmadas": 12
  },
  "responsaveis": [
    {
      "usuario": { "id": 4, "nome": "Ana Paula", "ativo": true, "perfil": "LIDER" },
      "registraParticipacao": true,
      "gerenciaLogistica": false
    },
    {
      "usuario": { "id": 9, "nome": "Lucas Ferreira", "ativo": true, "perfil": "MEMBRO" },
      "registraParticipacao": false,
      "gerenciaLogistica": true
    }
  ],
  "capacidades": {
    "podeEditar": true,
    "podeDesignarResponsaveis": true,
    "podeRemarcar": true,
    "podeCancelar": true,
    "podeGerenciarLogistica": true,
    "podeGerenciarInscricoes": true,
    "podeAutoInscrever": true,
    "podeRegistrarResultados": true
  }
}
```

### 7.2 Erro `422` em auxílio inconsistente (`POST /api/eventos/10/logistica`)

```json
{
  "type": "about:blank",
  "title": "Unprocessable Entity",
  "status": 422,
  "detail": "Informe a instituição concedente quando o item receber auxílio."
}
```
