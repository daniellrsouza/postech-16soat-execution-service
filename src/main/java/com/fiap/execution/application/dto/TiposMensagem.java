package com.fiap.execution.application.dto;

/** Tipos de mensagem da saga que o execution consome (comandos) e publica (eventos). */
public final class TiposMensagem {

    public static final String INICIAR_DIAGNOSTICO = "IniciarDiagnostico";
    public static final String EXECUTAR_REPARO = "ExecutarReparo";
    public static final String RESPONDER_ORCAMENTO_ADICIONAL = "ResponderOrcamentoAdicional";
    public static final String CANCELAR_EXECUCAO = "CancelarExecucao";

    public static final String DIAGNOSTICO_INICIADO = "DiagnosticoIniciado";
    public static final String DIAGNOSTICO_CONCLUIDO = "DiagnosticoConcluido";
    public static final String REPARO_INICIADO = "ReparoIniciado";
    public static final String ORCAMENTO_ADICIONAL_SOLICITADO = "OrcamentoAdicionalSolicitado";
    public static final String REPARO_CONCLUIDO = "ReparoConcluido";
    public static final String REPARO_FALHOU = "ReparoFalhou";
    public static final String EXECUCAO_CANCELADA = "ExecucaoCancelada";

    private TiposMensagem() {
    }
}
