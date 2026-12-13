package com.fiap.execution.application.ports.in;

import com.fiap.execution.application.dto.MensagemSaga;

public interface ProcessarComandoExecucaoUseCase {
    void processar(MensagemSaga comando);
}
