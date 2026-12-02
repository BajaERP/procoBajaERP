# Contrato da API · Pessoas e Participação (Módulo 04)

Contrato compartilhado entre backend e frontend para o Módulo 04 (**Pessoas e Participação**), referente à issue `#60` (`[M04-01]`) e às entregas dependentes (`#74`, `#102`, `#75`, `#76`, `#77`, `#103`, `#78`, equivalentes de frontend e integração com `#150` em Eventos e `#154` no Dashboard).

- **Referências:** [Guia do módulo](../modulos/pessoas-e-participacao.md) · [Competições e Eventos](../modulos/competicoes-e-eventos.md) · [Dashboard e Indicadores](../modulos/dashboard-e-indicadores.md) · [Guia de modelagem](../modelagem.md) · [Vocabulário do domínio](../../../CONTEXT.md) · [Arquitetura do backend](../../../backend/ARCHITECTURE.md)
- **Limite de escopo de banco:** o contrato usa integralmente o esquema vigente na `develop` (`DBML v6`, migrações Flyway `V1` a `V11`), sem criar nem alterar tabelas, colunas, índices, enums ou triggers.
- **Decisão de autorização:** a autorização valida `Perfil`, pertencimento histórico/atual ao `Subsistema`, propriedade/autoria, destinatário formal, responsável pela chamada do Evento e confidencialidade diretamente no servidor. `GESTOR` com `gestorFinanceiro: true` possui exatamente as mesmas permissões de `GESTOR` neste módulo.

---

## 1. Sessão, CSRF, formatos e fuso horário

- **Autenticação e sessão:** sessão no servidor via cookie `JSESSIONID` (`HttpOnly`), enviada com `credentials: "same-origin"` ([ADR 0001](../../adr/0001-sessao-no-servidor.md)).
- **Proteção CSRF:** requisições mutáveis (`POST`, `PUT`, `DELETE`) exigem token obtido em `GET /api/auth/csrf` no cabeçalho `X-XSRF-TOKEN`.
- **Bloqueio por Senha provisória:** qualquer rota de `/api/pessoas/**` retorna `403 Forbidden` (via `TrocaDeSenhaPendenteHandler`) enquanto `trocaDeSenhaPendente == true`.
- **Sessão ausente ou expirada:** retorna `401 Unauthorized`.
- **Identificadores e datas:**
  - Datas civis (`LocalDate`): `AAAA-MM-DD`.
  - Horários de turno (`LocalTime`): `HH:mm` (ex.: `"18:00"`, `"22:00"`).
  - Instantes (`OffsetDateTime` / `timestamptz`): ISO-8601 com offset/UTC.
  - Fuso de referência: **`America/Sao_Paulo`** (`CalendarioConfig.FUSO_DA_EQUIPE`).
- **Sugestão padrão na chamada de turno:** `18:00` às `22:00` (apenas sugestão em `/opcoes`; o cliente pode editar individualmente, remover horários quando `PRESENTE` sem horário real, ou informar `dataSaida` para turno que cruza a meia-noite).

---

## 2. Domínios, tabelas (`V4`/`V11`) e enums

| Tipo | Valores aceitos / expostos | Origem no banco |
|---|---|---|
| `SituacaoPresenca` | `PRESENTE`, `AUSENTE`, `JUSTIFICADA` | Enum `situacao_presenca` em `registros_presenca` |
| `SituacaoParticipacao` | `PREVISTA`, `PRESENTE`, `AUSENTE`, `JUSTIFICADA` | Enum `situacao_participacao` em `participacoes_eventos` |
| `StatusDiario` | `RASCUNHO`, `AGUARDANDO_VALIDACAO`, `DEVOLVIDO`, `VALIDADO`, `REABERTO` | Enum `status_diario` (`V11`) em `diarios_atividades` |
| `TipoRegistroPessoas` | `OBSERVACAO`, `OCORRENCIA`, `ADVERTENCIA` | Enum `tipo_registro_pessoas` em `registros_disciplinares` |
| `NivelRegistroPessoas` | `COTIDIANA`, `ADMIN_CONFIDENCIAL` | Enum `nivel_registro_pessoas` (`OBSERVACAO` → `COTIDIANA`; `OCORRENCIA`/`ADVERTENCIA` → `ADMIN_CONFIDENCIAL`) |
| `SituacaoAdvertencia` | `RASCUNHO_EMITIDA`, `COMUNICADA`, `CIENTE`, `REVOGADA` | Derivado em DTO de `comunicado_em`, `ciencia_em` e `revogado_em` |

### Separação entre Frequência e Carga horária (`#102`)
- **Elegibilidade:** somente registros **validados** (`validado_em != null`, sem `vinculo_em_revisao`) de Presença e Participações **finais validadas** (`PRESENTE`/`AUSENTE`/`JUSTIFICADA` em Eventos **não cancelados** — `PREVISTA` nunca entra, mesmo após o Evento).
- **Frequência:** $\frac{\text{Presentes validadas}}{\text{Presentes validadas} + \text{Ausentes validadas}} \times 100$.
  - `JUSTIFICADA` é contabilizada **em campo separado** (`justificadasValidadas`) e não compõe o denominador da Frequência.
  - Quando `presentesValidadas + ausentesValidadas == 0`: `possuiDadosElegiveis: false`, `frequenciaPercentual: null` e `mensagemFrequencia: "Sem dados para calcular"`.
- **Carga horária:** `totalMinutosValidados` soma exclusivamente `PRESENTE` validadas que possuem `horaInicio` e `horaFim` (`dataSaida + horaFim - (dataRegistro + horaInicio)`). A duração integral do turno que cruza a meia-noite pertence à `dataRegistro` (data inicial). `PRESENTE` validada sem horários conta em `presentesValidadas` e na Frequência, e soma `0` minutos na Carga horária (`presentesSemHorarioValidadas`).

---

## 3. Permissões, sigilo e divisão de responsabilidades

### 3.1 Matriz resumida por Perfil

| Funcionalidade | `CAPITAO_ADMIN` e `GESTOR` | `LIDER` ativo | `MEMBRO` ativo | `ORIENTADOR` |
|---|---|---|---|---|
| **Chamada de turno (`#74`)** | Todos (inclui Capitão sem Subsistema e confirmação de vínculo em revisão) | Apenas próprio Subsistema na data inicial (inclui quem foi transferido depois!) | Não (`403`) | Não (`403`) |
| **Correção pré-Validação** | Todos (`validadoEm == null`) | Apenas registros do próprio Subsistema (`validadoEm == null`) | Não (`403`) | Não (`403`) |
| **Validação / Correção pós-Validação (`#102`)** | Sim (inclusive próprio registro; correção volta à fila com motivo/histórico) | Não (`403`) | Não (`403`) | Não (`403`) |
| **Consulta de Presença / Indicadores (`#102`)** | Equipe completa + individuais | Próprio Subsistema + individuais do Subsistema | Apenas registros e indicadores próprios | **Apenas agregados** da equipe e Subsistemas ativos em `/indicadores` (`403` em `/presencas`) |
| **Diário de atividades (`#75`)** | Revisa versões enviadas, valida, devolve, reabre. **Não cria/edita texto de outros**; não vê `RASCUNHO` inicial | Cria/envia apenas o **próprio** Diário (`RASCUNHO` privado) | Cria/edita/envia apenas o **próprio** Diário; rascunho pós-devolução/reabertura privado | Não (`403`) |
| **Observações (`#76`)** | Publica, lê todas e corrige todas (com motivo/histórico) | Publica e lê apenas para integrantes do próprio Subsistema; corrige as próprias enquanto no Subsistema | Lê apenas as que citam a si | Não (`403`) |
| **Ocorrências (`#77`)** | Lê todas, analisa e encerra sem Advertência (histórico confidencial) | Apenas **encaminha** para integrante do próprio Subsistema (sem consulta posterior!) | Não (`403`) | Não (`403`) |
| **Advertências (`#103`)** | Emite, comunica, lê tudo (inclusive Ocorrência de origem e notas internas) e revoga | Apenas as **próprias** já comunicadas (sem notas/Ocorrência de origem) | Apenas as **próprias** já comunicadas (sem notas/Ocorrência de origem) | Não (`403`) |
| **Participação em Eventos (`#78`)** | Gerencia listas, chamada e **valida/corrige** finais | Lista/chamada conforme tipo do Evento e atribuição de chamada (`registraParticipacao`) | Consulta apenas **própria** Participação (sem lista de colegas) | Não (`403`) |

### 3.2 Regras críticas de privacidade e histórico
1. **Lote atômico sem vazamento (`#74` e `#102`):** qualquer item inválido em `POST /presencas/lote` ou `POST /presencas/validacao` cancela a transação inteira (`422` / `409`). Quando um `LIDER` envia no lote `usuarioId` fora do próprio Subsistema (ou inexistente), o erro em `itensInvalidos` indica `FORA_DO_ESCOPO` com o `usuarioId` enviado sem revelar nome, Perfil ou Subsistema daquele Usuário.
2. **Vínculo histórico de Subsistema (`#74`):** a reconstrução pela `logs_auditoria` determina o Subsistema vigente em `dataRegistro`. Quando `dataRegistro` for anterior à criação da conta e não houver vínculo comprovado, o registro nasce com `subsistema: null` e `vinculoEmRevisao: true` (bloqueado para Validação até Capitão ou Gestor confirmar o Subsistema da época com justificativa).
3. **Diário privado vs versão enviada (`#75`):** no `RASCUNHO` inicial, apenas o autor vê o Diário (`404` para Capitão/Gestor). Após o primeiro envio (`AGUARDANDO_VALIDACAO`), Capitão e Gestor sempre leem a **última versão enviada** registrada em `historico_diarios_atividades`. Quando devolvido (`DEVOLVIDO`) ou reaberto (`REABERTO`), as alterações salvas em `PUT /diarios/{id}` permanecem privadas ao autor até novo `POST /diarios/{id}/envio`.
4. **Ocorrências e notas internas (`#77`, `#103`):**
   - Trigger `trg_advertencia_comunicada_imutavel` (`V11`) impede alterar `textoFormal`, `usuarioId`, `tipo` e `comunicadoEm` após a comunicação.
   - Antes da comunicação (`comunicadoEm == null`), o destinatário não vê a Advertência (`404` / ausente). Depois da comunicação, o destinatário vê **exclusivamente** `id`, `motivoFormal` (`descricao`), `textoFormal`, `situacao`, `comunicadoEm`, `cienciaEm`, `revogadoEm` e `motivoRevogacao` — nunca vê `ocorrenciaOrigemId`, relato da Ocorrência ou `notasInternas`.
5. **Divisão com Módulo 06 (Competições e Eventos, `#78`):**
   - O Módulo 06 detém `eventos`, `reunioes`, `reunioes_subsistemas`, `evento_responsaveis`, `competicoes`, `inscricoes_competicao` e `logistica_eventos`.
   - O Módulo 04 lê essas tabelas somente para verificar: `evento.canceladoEm == null`, `evento.inicioEm`, `tipo == REUNIAO` (`semanal`, `dos_gestores`, `reunioes_subsistemas`) vs `EVENTO`/`COMPETICAO`, atribuição `evento_responsaveis.registra_participacao == true` (independente de `gerencia_logistica`) e sugestões de inscritos (`inscricoes_competicao` com `status = 'CONFIRMADA'`).
   - Participação `PREVISTA` permanece fora de filas de Validação e de indicadores mesmo após a data do Evento, até ser confirmada como `PRESENTE`, `AUSENTE` ou `JUSTIFICADA` (somente a partir de `inicioEm`).

---

## 4. Modelo de erros (`ProblemDetail` · RFC 9457)

| Status HTTP | Quando usar | Campos extras |
|---|---|---|
| `400 Bad Request` | JSON inválido ou `Bean Validation` (`@NotNull`, `@NotBlank`, `@Positive`, `@Size`). | `erros` |
| `401 Unauthorized` | Sessão ausente ou expirada. | — |
| `403 Forbidden` | Perfil/escopo sem permissão, `ORIENTADOR` acessando detalhe individual de presença, Capitão/Gestor tentando editar texto do Diário de terceiros, Líder tentando consultar Ocorrência encaminhada ou erro com `trocaDeSenhaPendente == true`. | — |
| `404 Not Found` | Registro inexistente, `RASCUNHO` privado de Diário para não-autor, `OBSERVACAO` fora do escopo, `ADVERTENCIA` ainda não comunicada para o destinatário ou Evento inexistente. | — |
| `409 Conflict` | Duplicidade `(usuarioId, dataRegistro, turno)`, Diário duplicado no mesmo dia, tentativa de editar/validar/devolver/reabrir em estado incompatível, revogar Advertência não comunicada ou já revogada, ou lançar chamada final em Evento cancelado. | `codigo`, `statusAtual` |
| `422 Unprocessable Content` | Erro semântico ou falha em lote (`LOTE_CHAMADA_INVALIDO`, `LOTE_VALIDACAO_INVALIDO`): turno sobreposto, horário inválido (`dataSaida + horaFim <= dataRegistro + horaInicio`), `JUSTIFICADA` sem motivo, lacuna sem confirmação, tentativa de validar registro com `vinculoEmRevisao == true`, lançamento final antes de `inicioEm`, ou falta de justificativa em correção/revogação. | `codigo`, `erros`, `itensInvalidos` |

---

## 5. Catálogo de endpoints

### 5.1 Opções auxiliares (`#74`, `#75`, `#76`, `#77`, `#103`)
- `GET /api/pessoas/opcoes` → `{ capacidades: CapacidadesModuloPessoas, horaInicioSugerida: "18:00", horaFimSugerida: "22:00", subsistemas: SubsistemaResumo[], integrantesEscopo: IntegranteOpcao[] }`.

### 5.2 Chamada, Correção, Validação e Indicadores (`#74`, `#102`)
- `GET /api/pessoas/presencas` — filtros: `usuarioId`, `subsistemaId`, `situacao`, `validado` (`boolean`), `vinculoEmRevisao` (`boolean`), `inicio` (`AAAA-MM-DD`), `fim` (`AAAA-MM-DD`). (`403` para `ORIENTADOR`).
- `GET /api/pessoas/presencas/{id}` e `GET /api/pessoas/presencas/{id}/historico` — histórico completo de alterações (com snapshot JSON).
- `POST /api/pessoas/presencas/lote` (`201 Created`) — grava lote atômico de chamadas (`RegistrarChamadaLoteRequisicao`).
- `PUT /api/pessoas/presencas/{id}` (`200 OK`) — edita registro **ainda não validado**.
- `POST /api/pessoas/presencas/{id}/confirmar-vinculo` (`200 OK`) — `{ subsistemaId, motivo }` (Capitão/Gestor confirma registro com `vinculoEmRevisao == true`).
- `POST /api/pessoas/presencas/validacao` (`200 OK`) — `{ ids: number[], observacao?: string }` (Capitão/Gestor valida em lote atômico).
- `POST /api/pessoas/presencas/{id}/correcao` (`200 OK`) — corrige registro **já validado** com `{ situacao, horaInicio, horaFim, dataSaida, justificativa, observacoes, motivo }`, devolvendo à fila (`validadoEm = null`) e gravando histórico.
- `GET /api/pessoas/indicadores` — filtros: `inicio`, `fim`, `subsistemaId`, `usuarioId` → `{ resumoEquipe: IndicadorAgregado, porSubsistema: IndicadorSubsistema[], porIntegrante: IndicadorIntegrante[] }` (`ORIENTADOR` recebe `porIntegrante: []` e `403` se informar `usuarioId`).

### 5.3 Diário de atividades (`#75`)
- `GET /api/pessoas/diarios` (`usuarioId`, `status`, `inicio`, `fim`) e `GET /api/pessoas/diarios/{id}` e `GET /api/pessoas/diarios/{id}/historico`.
- `POST /api/pessoas/diarios` (`201 Created`) — `{ dataAtividade, descricao }`.
- `PUT /api/pessoas/diarios/{id}` (`200 OK`) — `{ descricao }` (somente autor).
- `POST /api/pessoas/diarios/{id}/envio` (`200 OK`) — envia ou reenvia versão (`AGUARDANDO_VALIDACAO`).
- `POST /api/pessoas/diarios/{id}/validacao` (`200 OK`) — `{ comentario? }`.
- `POST /api/pessoas/diarios/{id}/devolucao` (`200 OK`) — `{ motivo }`.
- `POST /api/pessoas/diarios/{id}/reabertura` (`200 OK`) — `{ motivo }`.

### 5.4 Observações, Ocorrências e Advertências (`#76`, `#77`, `#103`)
- **Observações (`/api/pessoas/observacoes`):**
  - `GET /api/pessoas/observacoes` (`usuarioId`, `subsistemaId`), `GET /{id}`, `GET /{id}/historico`
  - `POST /api/pessoas/observacoes` (`201`) — `{ usuarioId, dataOcorrencia, descricao }`
  - `PUT /api/pessoas/observacoes/{id}` (`200`) — `{ descricao, motivo }` (exige `motivo` e grava histórico; `LIDER` autor só corrige enquanto mantiver acesso ao Subsistema de referência)
- **Ocorrências (`/api/pessoas/ocorrencias`):**
  - `POST /api/pessoas/ocorrencias` (`201`) — `{ usuarioId, dataOcorrencia, descricao }` → retorna confirmação resumida sem relato ao Líder!
  - `GET /api/pessoas/ocorrencias` (`usuarioId`, `encerrada`), `GET /{id}` → restrito exclusivamente a Capitão e Gestor (`403` para Líder/Membro/Orientador).
  - `POST /api/pessoas/ocorrencias/{id}/encerramento` (`200`) — `{ motivo }` (Capitão/Gestor encerra sem Advertência).
- **Advertências (`/api/pessoas/advertencias`):**
  - `GET /api/pessoas/advertencias` (`usuarioId`, `situacao`), `GET /{id}` (destinatário vê apenas as próprias comunicadas/revogadas, sem notas nem Ocorrência).
  - `POST /api/pessoas/advertencias` (`201`) — `{ usuarioId, dataOcorrencia, motivoFormal, notasInternas?, ocorrenciaOrigemId? }`.
  - `POST /api/pessoas/advertencias/{id}/comunicacao` (`200`) — `{ textoFormal }` (registra momento e disponibiliza ao destinatário; imutável via trigger `V11`).
  - `POST /api/pessoas/advertencias/{id}/ciencia` (`200`) — destinatário confirma leitura com timestamp (`cienciaEm`), sem implicar concordância.
  - `POST /api/pessoas/advertencias/{id}/revogacao` (`200`) — `{ motivo }` (Capitão/Gestor revoga Advertência comunicada preservando o texto original como `REVOGADA`).

### 5.5 Participação em Eventos (`#78`, consumo pelo Módulo 06 `#150`)
- `GET /api/pessoas/eventos/{eventoId}/participacoes` — lista participantes (`PREVISTA`, finais, capacidades e responsável).
- `GET /api/pessoas/eventos/{eventoId}/participacoes/{id}/historico` — histórico (`historico_participacoes_eventos`).
- `PUT /api/pessoas/eventos/{eventoId}/participacoes/previstas` (`200`) — atualiza lista de `PREVISTA` (sugestões de Subsistemas/Gestores/Inscrições ou seleção manual em Eventos gerais/Reuniões avulsas).
- `POST /api/pessoas/eventos/{eventoId}/participacoes/chamada` (`200`) — lança situações finais (`PRESENTE`, `AUSENTE`, `JUSTIFICADA` com motivo obrigatório; bloqueado antes de `inicioEm`, sem responsável ou em Evento cancelado).
- `POST /api/pessoas/eventos/{eventoId}/participacoes/validacao` (`200`) — valida Participações finais em lote atômico (Capitão/Gestor).
- `POST /api/pessoas/eventos/{eventoId}/participacoes/{id}/correcao` (`200`) — corrige Participação validada com motivo obrigatório, histórico e retorno à fila (Capitão/Gestor).

---

## 6. Rastreabilidade entre endpoints e issues

| Issue | Escopo coberto |
|---|---|
| **`#60` (`[M04-01]`)** | Contrato completo, matriz de acesso, separação Frequência vs Carga horária, divisão com Módulo 06 e exemplos JSON |
| **`#74` (`[M04-02]`)** | `/api/pessoas/opcoes`, chamada retroativa e em lote atômico, turno meia-noite, correção pré-Validação e confirmação de vínculo |
| **`#102` (`[M04-03]`)** | Validação em lote atômico, correção pós-Validação com histórico, consultas com sigilo e `GET /api/pessoas/indicadores` |
| **`#75` (`[M04-04]`)** | Diário de atividades com unicidade por dia, rascunho privado, devolução, reabertura e versões enviadas |
| **`#76` (`[M04-05]`)** | Observações cotidianas com escopo por Subsistema e histórico de correções |
| **`#77` (`[M04-06]`)** | Ocorrências confidenciais encaminhadas por Líder e encerradas por Capitão/Gestor |
| **`#103` (`[M04-07]`)** | Advertências emitidas, comunicadas com proteção contra notas internas, ciência e revogação |
| **`#78` (`[M04-08]`)** | Participação em Eventos consumindo contexto confiável (`REUNIAO`/`EVENTO`/`COMPETICAO`) |

---

## 7. Exemplos completos para mocks e testes

### 7.1 Erro `422` em lote inválido de chamada (`POST /api/pessoas/presencas/lote`) sem vazar outro Subsistema

```json
{
  "type": "about:blank",
  "title": "Unprocessable Content",
  "status": 422,
  "detail": "Nenhum registro do lote foi salvo porque 2 lançamentos precisam de ajuste.",
  "codigo": "LOTE_CHAMADA_INVALIDO",
  "itensInvalidos": [
    {
      "indice": 0,
      "usuarioId": 14,
      "codigo": "TURNO_SOBREPOSTO",
      "mensagem": "Já existe turno entre 18:00 e 22:00 nesta data."
    },
    {
      "indice": 1,
      "usuarioId": 29,
      "codigo": "FORA_DO_ESCOPO",
      "mensagem": "Este integrante não pertence ao Subsistema autorizado na data informada."
    }
  ]
}
```

### 7.2 Chamada retroativa validada cruzando meia-noite (`GET /api/pessoas/presencas/51`)

```json
{
  "id": 51,
  "usuario": { "id": 14, "nome": "Ana Silva" },
  "subsistema": { "id": 2, "nome": "Chassi" },
  "dataRegistro": "2026-11-28",
  "turno": "NOITE",
  "horaInicio": "21:00",
  "horaFim": "02:30",
  "dataSaida": "2026-11-29",
  "duracaoMinutos": 330,
  "situacao": "PRESENTE",
  "justificativa": null,
  "observacoes": "Solda do santo antônio concluída após meia-noite.",
  "vinculoEmRevisao": false,
  "motivoConfirmacaoVinculo": null,
  "registradoPor": { "id": 5, "nome": "Carlos Lima" },
  "registradoEm": "2026-11-30T10:00:00Z",
  "validado": true,
  "validadoPor": { "id": 1, "nome": "Diego Corte" },
  "validadoEm": "2026-11-30T12:15:00Z"
}
```

### 7.3 Diário devolvido: visão privada do autor vs última versão enviada para Capitão/Gestor

1. **Visão do autor (`GET /api/pessoas/diarios/18`):**

```json
{
  "id": 18,
  "autor": { "id": 14, "nome": "Ana Silva" },
  "dataAtividade": "2026-11-28",
  "status": "DEVOLVIDO",
  "descricao": "Rascunho atualizado em andamento: detalhando testes de rigidez.",
  "ultimaVersaoEnviada": "Trabalhei na solda do chassi.",
  "motivoUltimaDevolucao": "Detalhe quais ensaios foram executados no turno.",
  "enviadoEm": "2026-11-29T09:00:00Z",
  "validadoEm": null
}
```

2. **Visão de Capitão/Gestor no mesmo instante (`GET /api/pessoas/diarios/18`):**

```json
{
  "id": 18,
  "autor": { "id": 14, "nome": "Ana Silva" },
  "dataAtividade": "2026-11-28",
  "status": "DEVOLVIDO",
  "descricao": "Trabalhei na solda do chassi.",
  "ultimaVersaoEnviada": "Trabalhei na solda do chassi.",
  "motivoUltimaDevolucao": "Detalhe quais ensaios foram executados no turno.",
  "enviadoEm": "2026-11-29T09:00:00Z",
  "validadoEm": null
}
```

### 7.4 Advertência comunicada (`GET /api/pessoas/advertencias/9`)

1. **Visão do destinatário** (`ocorrenciaOrigemId` e `notasInternas` omitidos como `null`):

```json
{
  "id": 9,
  "destinatario": { "id": 14, "nome": "Ana Silva" },
  "situacao": "COMUNICADA",
  "dataOcorrencia": "2026-11-25",
  "motivoFormal": "Descumprimento reiterado de prazo operacional",
  "textoFormal": "Fica registrada Advertência formal referente à ausência não justificada nas entregas acordadas.",
  "comunicadoEm": "2026-11-26T14:00:00Z",
  "cienciaEm": null,
  "revogadoEm": null,
  "motivoRevogacao": null,
  "ocorrenciaOrigemId": null,
  "notasInternas": null
}
```

2. **Visão de Capitão/Gestor** (acesso completo ao vínculo confidencial e notas internas):

```json
{
  "id": 9,
  "destinatario": { "id": 14, "nome": "Ana Silva" },
  "situacao": "COMUNICADA",
  "dataOcorrencia": "2026-11-25",
  "motivoFormal": "Descumprimento reiterado de prazo operacional",
  "textoFormal": "Fica registrada Advertência formal referente à ausência não justificada nas entregas acordadas.",
  "comunicadoEm": "2026-11-26T14:00:00Z",
  "cienciaEm": null,
  "revogadoEm": null,
  "motivoRevogacao": null,
  "ocorrenciaOrigemId": 4,
  "notasInternas": "Relato encaminhado pelo Líder do Chassi após duas conversas prévias."
}
```

### 7.5 Consulta de Participações em Evento (`GET /api/pessoas/eventos/12/participacoes`)

```json
{
  "evento": {
    "id": 12,
    "tipo": "REUNIAO",
    "nome": "Reunião semanal de Chassi",
    "inicioEm": "2026-12-01T22:00:00Z",
    "cancelado": false,
    "semanal": true,
    "dosGestores": false
  },
  "capacidades": {
    "podeGerenciarPrevistas": true,
    "podeLancarChamadaFinal": true,
    "podeValidar": false,
    "podeCorrigirValidada": false
  },
  "participacoes": [
    {
      "id": 31,
      "usuario": { "id": 14, "nome": "Ana Silva" },
      "situacao": "PRESENTE",
      "justificativa": null,
      "registradaPor": { "id": 5, "nome": "Carlos Lima" },
      "registradaEm": "2026-12-01T22:15:00Z",
      "validada": false,
      "validadaPor": null,
      "validadoEm": null
    }
  ]
}
```
