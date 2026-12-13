package com.fiap.execution.domain.model;

/** Situação da OS dentro da oficina (fila de diagnóstico e de reparo). */
public enum StatusExecucao {
    AGUARDANDO_DIAGNOSTICO,
    EM_DIAGNOSTICO,
    /** Diagnóstico pronto; orçamento com o cliente (billing). */
    AGUARDANDO_APROVACAO,
    /** Orçamento pago; na fila de reparo. */
    AGUARDANDO_REPARO,
    EM_REPARO,
    /** Mecânico pediu orçamento adicional; reparo segue sem os itens novos até a resposta. */
    AGUARDANDO_ADICIONAL,
    CONCLUIDA,
    FALHOU,
    CANCELADA
}
