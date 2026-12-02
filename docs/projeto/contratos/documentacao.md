# Contrato da API e do Drive · Documentação (Módulo 05)

Contrato compartilhado entre backend, frontend e camada do Google Drive compartilhado para o Módulo 05 (**Documentação**), referente à issue `#61` (`[M05-01]`) e às entregas dependentes (`#80`, `#108`, `#146`, `#163`, `#109`, `#81`).

- **Referências:** [Guia do módulo](../modulos/documentacao.md) · [Guia de modelagem](../modelagem.md) · [Vocabulário do domínio](../../../CONTEXT.md) · [Arquitetura do backend](../../../backend/ARCHITECTURE.md)
- **Limite de escopo de banco:** o contrato usa integralmente o esquema vigente na `develop` (`DBML v6`, migrações Flyway `V1` a `V11`), sem criar nem alterar tabelas, colunas, índices ou restrições.
- **Derivação de Gestor Financeiro:** usa `Usuario.isGestorFinanceiro()` (`ativo == true`, `Perfil.GESTOR`, Subsistema `"Financeiro"`). A visibilidade contextual de Orçamentos em análise no módulo Financeiro **não** concede acesso à biblioteca confidencial.

---

## 1. Sessão, CSRF, formatos e convenções

- **Autenticação e sessão:** sessão no servidor via cookie `JSESSIONID` (`HttpOnly`), enviada com `credentials: "same-origin"` ([ADR 0001](../../adr/0001-sessao-no-servidor.md)).
- **Proteção CSRF:** todas as requisições que alteram estado (`POST`, `PUT`, `DELETE`) exigem `X-XSRF-TOKEN` obtido via `GET /api/auth/csrf` (inclusive envios `multipart/form-data`).
- **Bloqueio por Senha provisória:** qualquer rota de `/api/documentos/**` retorna `403 Forbidden` (via `TrocaDeSenhaPendenteHandler`) enquanto `trocaDeSenhaPendente` for `true`.
- **Sessão ausente ou expirada:** retorna `401 Unauthorized`.
- **Identificadores e datas:** IDs numéricos (`number`), JSON em `camelCase`, instantes `OffsetDateTime` ISO-8601 no fuso **`America/Sao_Paulo`** (ou UTC equivalente), relógio de servidor injetável `RelogioDocumentos`.

---

## 2. Distinção conceitual e domínios

- **Documento (`documentos`):** cadastro de metadados no ERP referenciando um arquivo único no Drive (`drive_file_id` `UNIQUE`).
- **Versão (`versoes_documentos`):** revisão (`drive_revision_id`) vinculada ao mesmo `Documento`, mantendo as Associações e permissões originais.
- **Associação temática (`documentos_subsistemas` → `subsistemasAssociados`):** liga o Documento a Subsistemas por afinidade temática. **Não** concede nem restringe acesso sozinha.
- **Acesso por Subsistema (`documentos_acessos_subsistemas` → `subsistemasAutorizados`):** ativo quando `confidencialidade == COMUM` e `restritoASubsistemas == true` (`chk_documento_escopo`: exige `confidencialidade == COMUM`). Define quem pode consultar, buscar e baixar.
- **Estado de exclusão:** `ativo == true` e `enviadoALixeiraEm == null` na biblioteca ativa; `ativo == false` e `enviadoALixeiraEm != null` somente após confirmação do envio à lixeira pelo Drive (`chk_documento_lixeira`). `SolicitacaoExclusaoDocumento` segue `PENDENTE → REPROVADA | APROVADA → EXECUTADA` (`chk_documento_exclusao_confirmada`: `EXECUTADA` exige `confirmadaNoDriveEm != null && confirmadaNoDriveEm >= analisadaEm`).

| Enum | Valores | Observações |
|---|---|---|
| `ConfidencialidadeDocumento` | `COMUM`, `ADMIN_CONFIDENCIAL`, `FINANCEIRO_CONFIDENCIAL` | Quando `COMUM`, o campo booleano `restritoASubsistemas` diferencia **Comum de equipe** (`false`) de **Comum restrito a Subsistemas** (`true`). |
| `StatusExclusaoDocumento` | `PENDENTE`, `APROVADA`, `REPROVADA`, `EXECUTADA` | `APROVADA` significa decisão favorável aguardando ou tentando confirmação da lixeira no Drive; `EXECUTADA` ocorre somente após confirmação do Drive. |
| `DecisaoExclusaoDocumento` | `APROVAR`, `REPROVAR` | Comando de decisão de Capitão ou Gestor autorizado. |

---

## 3. Matriz de acesso por classificação e Perfil

| Classificação efetiva | `CAPITAO_ADMIN` | `GESTOR` (comum) | `Gestor Financeiro` | `LIDER` | `MEMBRO` | `ORIENTADOR` |
|---|---|---|---|---|---|---|
| **Comum de equipe** (`COMUM`, `restritoASubsistemas == false`) | Ler, enviar, editar, reclassificar, publicar versão, excluir/restaurar | Ler, enviar, editar, reclassificar, publicar versão, excluir/restaurar | Ler, enviar, editar, reclassificar, publicar versão, excluir/restaurar | Ler, enviar, publicar versão se autor, solicitar exclusão no seu contexto | Ler, enviar, publicar versão se autor | Ler e enviar (`COMUM` de equipe) |
| **Comum restrito a Subsistemas** (`COMUM`, `restritoASubsistemas == true`) | Ler e operar integralmente | Ler e operar integralmente | Ler e operar integralmente | Ler/enviar se `subsistema` do Líder estiver em `subsistemasAutorizados`; solicitar exclusão se for do contexto do próprio Subsistema | Ler/enviar/publicar versão (se autor) somente se o `subsistema` do Membro estiver em `subsistemasAutorizados` | Sem acesso (`404`) |
| **Administrativo confidencial** (`ADMIN_CONFIDENCIAL`) | Ler e operar integralmente | Ler e operar integralmente | Ler e operar integralmente | Sem acesso (`404`) | Sem acesso (`404`) | Sem acesso (`404`) |
| **Financeiro confidencial** (`FINANCEIRO_CONFIDENCIAL`) | Ler e operar integralmente | Sem acesso (`404`) | Ler e operar integralmente (único não-Capitão que reclassifica de/para financeiro) | Sem acesso (`404`) | Sem acesso (`404`) | Sem acesso (`404`) |

**Regras adicionais de visibilidade:**
1. Metadados fora do escopo do usuário são excluídos **antes** da busca textual, filtros, consulta por Associação de Subsistema, listagem de solicitações de exclusão e histórico.
2. Qualquer acesso direto (`GET /api/documentos/{id}`, `/versoes`, `/versoes/{v}/download`, `/conteudo`, `/historico`, `/solicitacoes-exclusao`) a um Documento fora do escopo de leitura responde **`404 Not Found`**.
3. Publicação de nova Versão: permitida ao `enviadoPor` **apenas enquanto mantiver acesso de leitura ao Documento** (se o Documento for reclassificado fechando acesso ao autor, este passa a receber `404`), além de `CAPITAO_ADMIN` e `GESTOR` com acesso ao Documento.
4. Lixeira (`ativo == false`): oculta por padrão; acessível via `incluirLixeira=true` apenas para `CAPITAO_ADMIN` e `GESTOR` dentro de seu escopo.

---

## 4. Objetos `capacidades`

- **`CapacidadesModuloDocumentos`** (retornado em `GET /api/documentos/opcoes` e `GET /api/documentos`):
  - `podeGerenciarCategorias: boolean` (`CAPITAO_ADMIN` / `GESTOR`)
  - `podeImportarDoDrive: boolean` (`CAPITAO_ADMIN` / `GESTOR`)
  - `podeEnviarComumRestrito: boolean`
  - `podeEnviarAdminConfidencial: boolean`
  - `podeEnviarFinanceiroConfidencial: boolean`
  - `podeVerLixeira: boolean` (`CAPITAO_ADMIN` / `GESTOR`)
- **`CapacidadesDocumento`** (em cada item/detalhe de Documento):
  - `podeEditarMetadados: boolean`
  - `podeReclassificar: boolean` (exige `CAPITAO_ADMIN` ou `Gestor Financeiro` quando `confidencialidade == FINANCEIRO_CONFIDENCIAL`)
  - `podePublicarVersao: boolean`
  - `podeSolicitarExclusao: boolean`
  - `podeDecidirExclusao: boolean`
  - `podeRestaurar: boolean` (`!ativo && enviadoALixeiraEm != null` e Perfil autorizado)

---

## 5. Endpoints da API (`/api/documentos/**`)

### 5.1 Opções e Biblioteca (`#80`)
- `GET /api/documentos/opcoes`: retorna `capacidadesModulo`, `categorias`, `subsistemasAtivos`, `classificacoesDisponiveis`.
- `GET /api/documentos`: filtros opcionais `categoriaId`, `confidencialidade`, `restritoASubsistemas`, `subsistemaAssociadoId`, `subsistemaAutorizadoId`, `busca`, `incluirLixeira` (padrão `false`). Retorna `{ capacidadesModulo, itens }`.
- `GET /api/documentos/{id}`: retorna `DocumentoDetalheResposta` (metadados, `categoria`, `confidencialidade`, `restritoASubsistemas`, `subsistemasAssociados`, `subsistemasAutorizados`, versões resumidas, última solicitação de exclusão e `capacidades`).
- `GET /api/documentos/associacoes/subsistema/{subsistemaId}`: lista Documentos tematicamente vinculados em `documentos_subsistemas` após aplicar o filtro de acesso da biblioteca (para integração por outros módulos).
- `GET /api/documentos/{id}/historico`: lista `historico_operacoes_documentos` em ordem decrescente (`operado_em DESC, id DESC`).

### 5.2 Categorias e Classificação (`#108`)
- `GET /api/documentos/categorias`
- `POST /api/documentos/categorias` (`201`) e `PUT /api/documentos/categorias/{categoriaId}`: exclusivos `CAPITAO_ADMIN`/`GESTOR`; nome único case-insensitive (`409`). Alterar Categoria nunca muda acesso nem confidencialidade.
- `PUT /api/documentos/{id}/categoria`: move Documento para outra Categoria (`ALTERACAO_CATEGORIA` no histórico).
- `PUT /api/documentos/{id}/subsistemas`: atualiza `subsistemasAssociados` (`ATUALIZACAO_ASSOCIACOES` no histórico) sem alterar `subsistemasAutorizados`.
- `PUT /api/documentos/{id}/classificacao`:
  - Payload: `{ categoria?: null, confidencialidade, restritoASubsistemas, subsistemasAutorizadosIds, confirmouConferenciaConteudoEHistorico, motivo }`.
  - Se houver **ampliação de acesso** (ex.: `FINANCEIRO_CONFIDENCIAL → ADMIN_CONFIDENCIAL`, `CONFIDENCIAL → COMUM`, `COMUM restrito → COMUM de equipe`, ou inclusão de novo Subsistema autorizado) e `confirmouConferenciaConteudoEHistorico != true`, responde **`422 Unprocessable Content`** com `{ requerConfirmacaoAmpliacaoAcesso: true, detail: "..." }` orientando o cadastro separado de uma cópia revisada caso apenas o conteúdo atual possa ser divulgado.
  - Grava `RECLASSIFICACAO` em `historico_operacoes_documentos` (`dados_anteriores`, `dados_novos` JSONB).

### 5.3 Envio, Cópia Revisada e Importação do Drive (`#146`)
- `POST /api/documentos` (`multipart/form-data`, `201`): partes `arquivo` (`MultipartFile`) + JSON `metadados` (ou campos de formulário equivalentes): `{ nome, categoriaId, confidencialidade, restritoASubsistemas, subsistemasAutorizadosIds, subsistemasAssociadosIds, observacoes }`. Envia ao Drive antes de persistir no ERP.
- `POST /api/documentos/{id}/copia-revisada` (`multipart/form-data`, `201`): cria novo arquivo independente no Drive preservando o Documento original e seu histórico restritos; grava `COPIA_REVISADA` no histórico da nova cópia.
- `GET /api/documentos/drive/pasta` (opcional `pastaId`): lista arquivos da pasta autorizada no Drive com `jaImportado` e `documentoExistenteId` (`CAPITAO_ADMIN` / `GESTOR`).
- `POST /api/documentos/importacao` (`201`): `{ driveFileId, nome, categoriaId, confidencialidade, restritoASubsistemas, subsistemasAutorizadosIds, subsistemasAssociadosIds, observacoes }`.
  - `driveFileId` já cadastrado → **`409 Conflict`** com `documentoId`.
  - Classificação confidencial com compartilhamento efetivo mais amplo no Drive → **`422 Unprocessable Content`** com `compartilhamentoIncompativel: true`.

### 5.4 Versões e Download (`#163`)
- `POST /api/documentos/{id}/versoes` (`multipart/form-data`, `201`): publica nova Versão somente após confirmação do Drive (`NOVA_VERSAO` no histórico), preservando todas as Associações; em falha (`503`), a Versão anterior continua disponível.
- `GET /api/documentos/{id}/versoes`: sincroniza versões pré-ERP retornadas pelo Drive, preserva histórico registrado e marca `disponivelNoDrive: false` + `mensagemIndisponibilidade: "Versão indisponível no Drive"` quando não pode mais ser baixada.
- `GET /api/documentos/{id}/versoes/{versaoId}/download` (`disposicao=attachment|inline`) e `GET /api/documentos/{id}/conteudo`: revalidam autorização no servidor, baixam do Drive e retornam `410 Gone` quando a Versão estiver indisponível no Drive.

### 5.5 Exclusão e Restauração (`#109`)
- `POST /api/documentos/{id}/solicitacoes-exclusao` (`201`): `{ motivo }`. `LIDER` no próprio contexto ou `CAPITAO_ADMIN`/`GESTOR`. Bloqueia segunda pendência simultânea (`409`).
- `GET /api/documentos/{id}/solicitacoes-exclusao` e `GET /api/documentos/solicitacoes-exclusao`.
- `POST /api/documentos/solicitacoes-exclusao/{solicitacaoId}/decisao`: `{ decisao: "APROVAR" | "REPROVAR", justificativa }`. Na aprovação, persiste decisão `APROVADA` antes de chamar `enviarParaLixeira`; só após confirmação do Drive marca `EXECUTADA` + `ativo = false` + `enviadoALixeiraEm`. Em falha temporária do Drive (`503`), o Documento continua na biblioteca ativa e a solicitação permanece `APROVADA` para retentativa via `POST /api/documentos/solicitacoes-exclusao/{solicitacaoId}/tentar-execucao`.
- `POST /api/documentos/{id}/restauracao`: restaura Documento da lixeira (`!ativo && enviadoALixeiraEm != null`) após confirmação do Drive, recuperando vínculos e permissões anteriores (`RESTAURACAO` no histórico).

---

## 6. Contrato interno do adaptador do Google Drive (`DriveArmazenamentoPort`)

Operações previstas entre o backend e o Google Drive compartilhado (REST API v3 em produção via `GoogleDriveHttpAdapter`, simuladas nos testes via `DriveEmMemoriaAdapter` e bloqueadas com `503` em `DriveNaoConfiguradoAdapter`):

1. `listarArquivosPasta(String pastaId)` → `List<ArquivoDrive>`
2. `obterMetadados(String driveFileId)` → `ArquivoDrive`
3. `verificarCompartilhamento(String driveFileId, ConfidencialidadeDocumento classificacaoPretendida)` → `VerificacaoCompartilhamentoDrive` (`compativel`, `escopoEfetivo`, `motivoIncompatibilidade`)
4. `enviarArquivo(String nome, String mimeType, byte[] conteudo, ConfidencialidadeDocumento classificacao, String pastaDestinoId)` → `ResultadoEnvioDrive`
5. `publicarNovaVersao(String driveFileId, String nome, String mimeType, byte[] conteudo, String rotuloVersao)` → `VersaoDrive`
6. `listarVersoes(String driveFileId)` → `List<VersaoDrive>` (`disponivelParaDownload` controla `"Versão indisponível no Drive"`)
7. `baixarVersao(String driveFileId, String driveRevisionId)` → `ConteudoVersaoDrive` (bytes + nome + mimeType)
8. `enviarParaLixeira(String driveFileId)` → confirmação ou `DriveIndisponivelException`
9. `restaurarDaLixeira(String driveFileId)` → confirmação ou `DriveIndisponivelException`

---

## 7. Exemplos de erros e respostas para mocks e testes (`ProblemDetail` RFC 9457)

### 7.1 Acesso negado / fora de escopo (`404 Not Found`)
```json
{
  "type": "about:blank",
  "title": "Not Found",
  "status": 404,
  "detail": "Documento não encontrado."
}
```

### 7.2 Arquivo já importado (`409 Conflict`)
```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "Este arquivo do Drive já está cadastrado no ERP.",
  "documentoId": 42
}
```

### 7.3 Compartilhamento incompatível no Drive (`422 Unprocessable Content`)
```json
{
  "type": "about:blank",
  "title": "Unprocessable Entity",
  "status": 422,
  "detail": "O arquivo está compartilhado além do acesso confidencial pretendido. Restrinja o acesso no Drive antes de importar.",
  "compartilhamentoIncompativel": true,
  "escopoEfetivo": "LINK_EQUIPE_AMPLO"
}
```

### 7.4 Versão indisponível no Drive (`410 Gone`)
```json
{
  "type": "about:blank",
  "title": "Gone",
  "status": 410,
  "detail": "Versão indisponível no Drive",
  "versaoIndisponivel": true
}
```

### 7.5 Falha temporária ao enviar à lixeira (`503 Service Unavailable`)
```json
{
  "type": "about:blank",
  "title": "Service Unavailable",
  "status": 503,
  "detail": "O Google Drive não confirmou o envio à lixeira no momento. O documento permanece ativo e você pode tentar novamente.",
  "solicitacaoId": 19,
  "statusSolicitacao": "APROVADA"
}
```

### 7.6 Ampliação de acesso sem conferência explícita (`422 Unprocessable Content`)
```json
{
  "type": "about:blank",
  "title": "Unprocessable Entity",
  "status": 422,
  "detail": "Confira o conteúdo atual e o histórico antes de ampliar o acesso. Se apenas o conteúdo atual puder ser divulgado, cadastre uma cópia revisada mantendo o original restrito.",
  "requerConfirmacaoAmpliacaoAcesso": true
}
```
