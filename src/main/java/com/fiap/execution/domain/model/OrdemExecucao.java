package com.fiap.execution.domain.model;

import com.fiap.execution.domain.exceptions.ExecucaoStatusException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A OS do ponto de vista da oficina: diagnóstico, reparo e peças baixadas do estoque.
 * Criada pelo comando IniciarDiagnostico da saga.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrdemExecucao {

    private static final Set<StatusExecucao> ENCERRADOS =
            EnumSet.of(StatusExecucao.CONCLUIDA, StatusExecucao.FALHOU, StatusExecucao.CANCELADA);

    private Long osId;
    private UUID sagaId;
    private String correlationId;
    private String clienteId;
    private String veiculoId;
    private String queixaCliente;
    private boolean urgente;
    private StatusExecucao status;
    private String orcamentoId;
    @Builder.Default
    private List<ItemExecucao> itens = new ArrayList<>();
    @Builder.Default
    private List<ItemExecucao> itensAdicionaisPendentes = new ArrayList<>();
    /** Peças já retiradas do estoque; devolvidas se a execução for cancelada. */
    @Builder.Default
    private List<ItemExecucao> pecasBaixadas = new ArrayList<>();
    private String motivo;
    private Instant recebidaEm;
    private Instant atualizadaEm;

    public static OrdemExecucao receber(Long osId, UUID sagaId, String correlationId, String clienteId,
                                        String veiculoId, String queixaCliente, boolean urgente) {
        Instant agora = Instant.now();
        return OrdemExecucao.builder()
                .osId(osId).sagaId(sagaId).correlationId(correlationId)
                .clienteId(clienteId).veiculoId(veiculoId).queixaCliente(queixaCliente).urgente(urgente)
                .status(StatusExecucao.AGUARDANDO_DIAGNOSTICO)
                .recebidaEm(agora).atualizadaEm(agora)
                .build();
    }

    public void iniciarDiagnostico() {
        mudar(StatusExecucao.AGUARDANDO_DIAGNOSTICO, StatusExecucao.EM_DIAGNOSTICO, "iniciar diagnóstico");
    }

    public void concluirDiagnostico(List<ItemExecucao> itensDiagnostico) {
        if (itensDiagnostico == null || itensDiagnostico.isEmpty()) {
            throw new IllegalArgumentException("Diagnóstico precisa de pelo menos um serviço ou peça");
        }
        mudar(StatusExecucao.EM_DIAGNOSTICO, StatusExecucao.AGUARDANDO_APROVACAO, "concluir diagnóstico");
        this.itens = new ArrayList<>(itensDiagnostico);
    }

    /** Orçamento inicial pago: entra na fila de reparo. */
    public void liberarParaReparo(String orcamentoId) {
        mudar(StatusExecucao.AGUARDANDO_APROVACAO, StatusExecucao.AGUARDANDO_REPARO, "liberar para reparo");
        this.orcamentoId = orcamentoId;
    }

    /** @return as peças que precisam sair do estoque agora */
    public List<ItemExecucao> iniciarReparo() {
        mudar(StatusExecucao.AGUARDANDO_REPARO, StatusExecucao.EM_REPARO, "iniciar reparo");
        return pecas(itens);
    }

    public void registrarBaixa(List<ItemExecucao> pecas) {
        this.pecasBaixadas.addAll(pecas);
    }

    public void solicitarAdicional(List<ItemExecucao> adicionais) {
        if (adicionais == null || adicionais.isEmpty()) {
            throw new IllegalArgumentException("Orçamento adicional precisa de pelo menos um item");
        }
        mudar(StatusExecucao.EM_REPARO, StatusExecucao.AGUARDANDO_ADICIONAL, "solicitar orçamento adicional");
        this.itensAdicionaisPendentes = new ArrayList<>(adicionais);
    }

    /**
     * Resposta do cliente ao adicional (via saga). Volta para EM_REPARO.
     *
     * @return as peças adicionais que precisam sair do estoque (vazio se recusado)
     */
    public List<ItemExecucao> responderAdicional(boolean aprovado) {
        mudar(StatusExecucao.AGUARDANDO_ADICIONAL, StatusExecucao.EM_REPARO, "responder orçamento adicional");
        List<ItemExecucao> pendentes = this.itensAdicionaisPendentes;
        this.itensAdicionaisPendentes = new ArrayList<>();
        if (!aprovado) {
            return List.of();
        }
        this.itens.addAll(pendentes);
        return pecas(pendentes);
    }

    public void concluir() {
        mudar(StatusExecucao.EM_REPARO, StatusExecucao.CONCLUIDA, "concluir reparo");
    }

    public void falhar(String motivo) {
        if (status != StatusExecucao.EM_REPARO && status != StatusExecucao.AGUARDANDO_ADICIONAL) {
            throw new ExecucaoStatusException("Não é possível registrar falha da OS " + osId + " com status " + status);
        }
        this.motivo = motivo;
        atualizar(StatusExecucao.FALHOU);
    }

    /**
     * Compensação da saga.
     *
     * @return as peças a devolver ao estoque
     */
    public List<ItemExecucao> cancelar(String motivo) {
        if (status == StatusExecucao.CANCELADA || status == StatusExecucao.CONCLUIDA) {
            return List.of();
        }
        this.motivo = motivo;
        atualizar(StatusExecucao.CANCELADA);
        List<ItemExecucao> devolver = new ArrayList<>(pecasBaixadas);
        pecasBaixadas.clear();
        return devolver;
    }

    public boolean isEncerrada() {
        return ENCERRADOS.contains(status);
    }

    private static List<ItemExecucao> pecas(List<ItemExecucao> lista) {
        return lista.stream().filter(ItemExecucao::isPeca).toList();
    }

    private void mudar(StatusExecucao esperado, StatusExecucao novo, String acao) {
        if (status != esperado) {
            throw new ExecucaoStatusException("Não é possível " + acao + " da OS " + osId + " com status " + status);
        }
        atualizar(novo);
    }

    private void atualizar(StatusExecucao novo) {
        this.status = novo;
        this.atualizadaEm = Instant.now();
    }
}
