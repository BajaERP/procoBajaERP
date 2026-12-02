package com.procobajaerp.backend.documentacao.drive;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.procobajaerp.backend.documentacao.domain.ConfidencialidadeDocumento;
import com.procobajaerp.backend.documentacao.service.RelogioDocumentos;

/**
 * Implementação em memória de {@link DriveArmazenamentoPort} para testes automatizados e execução isolada.
 */
@Component
@ConditionalOnProperty(name = "procobaja.drive.modo", havingValue = "memoria", matchIfMissing = true)
public class DriveEmMemoriaAdapter implements DriveArmazenamentoPort {

    private final RelogioDocumentos relogio;
    private final Map<String, ArquivoInterno> arquivos = new ConcurrentHashMap<>();
    private final AtomicInteger sequencia = new AtomicInteger(1);
    private volatile String erroProximaOperacao;

    public DriveEmMemoriaAdapter(RelogioDocumentos relogio) {
        this.relogio = relogio;
    }

    public void limpar() {
        arquivos.clear();
        sequencia.set(1);
        erroProximaOperacao = null;
    }

    public void simularFalhaProximaOperacao(String mensagem) {
        this.erroProximaOperacao = mensagem;
    }

    public String registrarArquivoExterno(
            String pastaId,
            String nome,
            String mimeType,
            byte[] conteudo,
            boolean compartilhamentoRestrito,
            String escopoEfetivo,
            List<VersaoInicial> versoesIniciais) {
        String id = "drv-ext-" + sequencia.getAndIncrement();
        OffsetDateTime agora = relogio.agora();
        List<VersaoInterna> versoes = new ArrayList<>();
        if (versoesIniciais == null || versoesIniciais.isEmpty()) {
            versoes.add(new VersaoInterna("rev-ext-1", "v1", agora, conteudo, true));
        } else {
            for (VersaoInicial v : versoesIniciais) {
                versoes.add(new VersaoInterna(
                        v.revisionId(),
                        v.rotulo(),
                        v.modificadaEm() == null ? agora : v.modificadaEm(),
                        v.conteudo(),
                        v.disponivel()));
            }
        }
        arquivos.put(id, new ArquivoInterno(
                id, pastaId == null ? "pasta-padrao" : pastaId,
                nome, mimeType, (long) conteudo.length, agora, false,
                compartilhamentoRestrito, escopoEfetivo, versoes));
        return id;
    }

    public void marcarVersaoIndisponivel(String driveFileId, String driveRevisionId) {
        ArquivoInterno arq = arquivos.get(driveFileId);
        if (arq != null) {
            arq.versoes.replaceAll(v -> v.revisionId.equals(driveRevisionId)
                    ? new VersaoInterna(v.revisionId, v.rotulo, v.modificadaEm, new byte[0], false)
                    : v);
        }
    }

    public void ajustarCompartilhamento(String driveFileId, boolean restrito, String escopoEfetivo) {
        ArquivoInterno arq = arquivos.get(driveFileId);
        if (arq != null) {
            arq.compartilhamentoRestrito = restrito;
            arq.escopoEfetivo = escopoEfetivo;
        }
    }

    @Override
    public List<ArquivoDrive> listarArquivosPasta(String pastaId) {
        verificarFalha();
        String pastaAlvo = pastaId == null || pastaId.isBlank() ? "pasta-padrao" : pastaId;
        return arquivos.values().stream()
                .filter(a -> !a.naLixeira && pastaAlvo.equals(a.pastaId))
                .map(ArquivoInterno::toDto)
                .toList();
    }

    @Override
    public ArquivoDrive obterMetadados(String driveFileId) {
        verificarFalha();
        ArquivoInterno arq = arquivos.get(driveFileId);
        if (arq == null) {
            throw new DriveIndisponivelException("Arquivo não encontrado no Drive compartilhado.");
        }
        return arq.toDto();
    }

    @Override
    public VerificacaoCompartilhamentoDrive verificarCompartilhamento(
            String driveFileId,
            ConfidencialidadeDocumento classificacaoPretendida) {
        verificarFalha();
        ArquivoInterno arq = arquivos.get(driveFileId);
        if (arq == null) {
            throw new DriveIndisponivelException("Arquivo não encontrado no Drive para verificar permissões.");
        }
        if (classificacaoPretendida != ConfidencialidadeDocumento.COMUM && !arq.compartilhamentoRestrito) {
            return new VerificacaoCompartilhamentoDrive(
                    false,
                    arq.escopoEfetivo,
                    "O arquivo está compartilhado além do acesso confidencial pretendido. Restrinja o acesso no Drive antes de importar.");
        }
        return new VerificacaoCompartilhamentoDrive(true, arq.escopoEfetivo, null);
    }

    @Override
    public ResultadoEnvioDrive enviarArquivo(
            String nome,
            String mimeType,
            byte[] conteudo,
            ConfidencialidadeDocumento classificacao) {
        verificarFalha();
        String id = "drv-" + sequencia.getAndIncrement();
        String revId = "rev-" + sequencia.getAndIncrement();
        OffsetDateTime agora = relogio.agora();
        List<VersaoInterna> versoes = new ArrayList<>();
        versoes.add(new VersaoInterna(revId, "v1", agora, conteudo.clone(), true));
        boolean restrito = classificacao != ConfidencialidadeDocumento.COMUM;
        arquivos.put(id, new ArquivoInterno(
                id, "pasta-padrao", nome, mimeType, (long) conteudo.length, agora, false,
                restrito, restrito ? "RESTRITO_AREA_SEGURA" : "EQUIPE_INTERNA", versoes));
        return new ResultadoEnvioDrive(id, revId, mimeType, (long) conteudo.length, agora);
    }

    @Override
    public VersaoDrive publicarNovaVersao(
            String driveFileId,
            String nome,
            String mimeType,
            byte[] conteudo,
            String rotuloVersao) {
        verificarFalha();
        ArquivoInterno arq = arquivos.get(driveFileId);
        if (arq == null || arq.naLixeira) {
            throw new DriveIndisponivelException("Arquivo não disponível no Drive para atualização de versão.");
        }
        OffsetDateTime agora = relogio.agora();
        String revId = "rev-" + sequencia.getAndIncrement();
        String rotulo = rotuloVersao == null || rotuloVersao.isBlank()
                ? "v" + (arq.versoes.size() + 1)
                : rotuloVersao;
        arq.mimeType = mimeType;
        arq.tamanhoBytes = (long) conteudo.length;
        VersaoInterna nova = new VersaoInterna(revId, rotulo, agora, conteudo.clone(), true);
        arq.versoes.add(nova);
        return nova.toDto();
    }

    @Override
    public List<VersaoDrive> listarVersoes(String driveFileId) {
        verificarFalha();
        ArquivoInterno arq = arquivos.get(driveFileId);
        if (arq == null) {
            return List.of();
        }
        return arq.versoes.stream().map(VersaoInterna::toDto).toList();
    }

    @Override
    public ConteudoVersaoDrive baixarVersao(String driveFileId, String driveRevisionId) {
        verificarFalha();
        ArquivoInterno arq = arquivos.get(driveFileId);
        if (arq == null || arq.naLixeira) {
            throw new VersaoIndisponivelNoDriveException();
        }
        VersaoInterna alvo = driveRevisionId == null
                ? (arq.versoes.isEmpty() ? null : arq.versoes.getLast())
                : arq.versoes.stream().filter(v -> driveRevisionId.equals(v.revisionId)).findFirst().orElse(null);
        if (alvo == null || !alvo.disponivel) {
            throw new VersaoIndisponivelNoDriveException();
        }
        return new ConteudoVersaoDrive(arq.nome, arq.mimeType, alvo.bytes.clone());
    }

    @Override
    public void enviarParaLixeira(String driveFileId) {
        verificarFalha();
        ArquivoInterno arq = arquivos.get(driveFileId);
        if (arq == null) {
            throw new DriveIndisponivelException("Arquivo não encontrado no Drive para envio à lixeira.");
        }
        arq.naLixeira = true;
    }

    @Override
    public void restaurarDaLixeira(String driveFileId) {
        verificarFalha();
        ArquivoInterno arq = arquivos.get(driveFileId);
        if (arq == null || !arq.naLixeira) {
            throw new DriveIndisponivelException("Arquivo não encontrado na lixeira do Drive para restauração.");
        }
        arq.naLixeira = false;
    }

    private void verificarFalha() {
        String mensagem = erroProximaOperacao;
        if (mensagem != null) {
            erroProximaOperacao = null;
            throw new DriveIndisponivelException(mensagem);
        }
    }

    public record VersaoInicial(
            String revisionId,
            String rotulo,
            OffsetDateTime modificadaEm,
            byte[] conteudo,
            boolean disponivel) {
    }

    private static final class ArquivoInterno {
        final String id;
        final String pastaId;
        final String nome;
        String mimeType;
        Long tamanhoBytes;
        final OffsetDateTime criadoEm;
        boolean naLixeira;
        boolean compartilhamentoRestrito;
        String escopoEfetivo;
        final List<VersaoInterna> versoes;

        ArquivoInterno(
                String id,
                String pastaId,
                String nome,
                String mimeType,
                Long tamanhoBytes,
                OffsetDateTime criadoEm,
                boolean naLixeira,
                boolean compartilhamentoRestrito,
                String escopoEfetivo,
                List<VersaoInterna> versoes) {
            this.id = id;
            this.pastaId = pastaId;
            this.nome = nome;
            this.mimeType = mimeType;
            this.tamanhoBytes = tamanhoBytes;
            this.criadoEm = criadoEm;
            this.naLixeira = naLixeira;
            this.compartilhamentoRestrito = compartilhamentoRestrito;
            this.escopoEfetivo = escopoEfetivo;
            this.versoes = versoes;
        }

        ArquivoDrive toDto() {
            return new ArquivoDrive(id, pastaId, nome, mimeType, tamanhoBytes, criadoEm, naLixeira);
        }
    }

    private record VersaoInterna(
            String revisionId,
            String rotulo,
            OffsetDateTime modificadaEm,
            byte[] bytes,
            boolean disponivel) {

        VersaoDrive toDto() {
            return new VersaoDrive(revisionId, rotulo, modificadaEm, (long) bytes.length, disponivel);
        }
    }
}
