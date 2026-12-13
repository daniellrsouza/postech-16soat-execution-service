package com.fiap.execution.domain;

import com.fiap.execution.domain.exceptions.ExecucaoStatusException;
import com.fiap.execution.domain.model.ItemExecucao;
import com.fiap.execution.domain.model.OrdemExecucao;
import com.fiap.execution.domain.model.Peca;
import com.fiap.execution.domain.model.StatusExecucao;
import com.fiap.execution.domain.model.TipoItem;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("OrdemExecucao")
class OrdemExecucaoTest {

    private static final ItemExecucao SERVICO = new ItemExecucao(TipoItem.SERVICO, "s1", "Troca", 1, BigDecimal.TEN);
    private static final ItemExecucao PECA = new ItemExecucao(TipoItem.PECA, "p1", "Filtro", 2, BigDecimal.ONE);
    private static final ItemExecucao PECA_EXTRA = new ItemExecucao(TipoItem.PECA, "p2", "Vela", 4, BigDecimal.ONE);

    private OrdemExecucao recebida() {
        return OrdemExecucao.receber(1L, UUID.randomUUID(), "c", "cli", "vei", "barulho", true);
    }

    private OrdemExecucao emReparo() {
        OrdemExecucao o = recebida();
        o.iniciarDiagnostico();
        o.concluirDiagnostico(List.of(SERVICO, PECA));
        o.liberarParaReparo("orc-1");
        o.registrarBaixa(o.iniciarReparo());
        return o;
    }

    @Test
    @DisplayName("percorre diagnóstico, reparo e conclusão")
    void fluxo() {
        OrdemExecucao o = recebida();
        assertThat(o.getStatus()).isEqualTo(StatusExecucao.AGUARDANDO_DIAGNOSTICO);
        o.iniciarDiagnostico();
        o.concluirDiagnostico(List.of(SERVICO, PECA));
        assertThat(o.getStatus()).isEqualTo(StatusExecucao.AGUARDANDO_APROVACAO);
        o.liberarParaReparo("orc-1");
        assertThat(o.getOrcamentoId()).isEqualTo("orc-1");
        List<ItemExecucao> pecas = o.iniciarReparo();
        assertThat(pecas).containsExactly(PECA);
        o.registrarBaixa(pecas);
        o.concluir();
        assertThat(o.getStatus()).isEqualTo(StatusExecucao.CONCLUIDA);
        assertThat(o.isEncerrada()).isTrue();
        assertThat(o.cancelar("tarde")).isEmpty();
    }

    @Test
    @DisplayName("adicional aprovado soma itens e devolve as peças novas; recusado só volta ao reparo")
    void adicional() {
        OrdemExecucao o = emReparo();
        o.solicitarAdicional(List.of(PECA_EXTRA));
        assertThat(o.getStatus()).isEqualTo(StatusExecucao.AGUARDANDO_ADICIONAL);
        assertThat(o.responderAdicional(true)).containsExactly(PECA_EXTRA);
        assertThat(o.getItens()).hasSize(3);
        assertThat(o.getItensAdicionaisPendentes()).isEmpty();

        o.solicitarAdicional(List.of(PECA_EXTRA));
        assertThat(o.responderAdicional(false)).isEmpty();
        assertThat(o.getStatus()).isEqualTo(StatusExecucao.EM_REPARO);
        assertThat(o.getItens()).hasSize(3);
    }

    @Test
    @DisplayName("cancelar devolve as peças baixadas uma vez só")
    void cancelar() {
        OrdemExecucao o = emReparo();
        assertThat(o.cancelar("falha")).containsExactly(PECA);
        assertThat(o.getStatus()).isEqualTo(StatusExecucao.CANCELADA);
        assertThat(o.getMotivo()).isEqualTo("falha");
        assertThat(o.cancelar("de novo")).isEmpty();
    }

    @Test
    @DisplayName("falha só durante o reparo; depois da falha o cancelamento devolve o estoque")
    void falha() {
        assertThatThrownBy(() -> recebida().falhar("x")).isInstanceOf(ExecucaoStatusException.class);
        OrdemExecucao o = emReparo();
        o.solicitarAdicional(List.of(PECA_EXTRA));
        o.falhar("sem peça");
        assertThat(o.getStatus()).isEqualTo(StatusExecucao.FALHOU);
        assertThat(o.cancelar("compensação")).containsExactly(PECA);
    }

    @Test
    @DisplayName("transições fora de ordem e listas vazias são recusadas")
    void invalidas() {
        OrdemExecucao o = recebida();
        assertThatThrownBy(() -> o.liberarParaReparo("x")).isInstanceOf(ExecucaoStatusException.class);
        assertThatThrownBy(o::iniciarReparo).isInstanceOf(ExecucaoStatusException.class);
        assertThatThrownBy(o::concluir).isInstanceOf(ExecucaoStatusException.class);
        assertThatThrownBy(() -> o.responderAdicional(true)).isInstanceOf(ExecucaoStatusException.class);
        o.iniciarDiagnostico();
        assertThatThrownBy(() -> o.concluirDiagnostico(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> o.concluirDiagnostico(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> emReparo().solicitarAdicional(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> emReparo().solicitarAdicional(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("item e peça validam dados")
    void itens() {
        assertThatThrownBy(() -> new ItemExecucao(null, "x", "d", 1, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ItemExecucao(TipoItem.PECA, null, "d", 1, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ItemExecucao(TipoItem.PECA, " ", "d", 1, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ItemExecucao(TipoItem.PECA, "x", "d", 0, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThat(Peca.builder().quantidadeEstoque(1).quantidadeMinima(2).build().estoqueAbaixoDoMinimo()).isTrue();
        assertThat(Peca.builder().quantidadeEstoque(2).quantidadeMinima(2).build().estoqueAbaixoDoMinimo()).isFalse();
    }
}
