package com.fiap.execution.application.ports.in;

import com.fiap.execution.application.dto.PecaRequestDTO;
import com.fiap.execution.application.dto.ServicoRequestDTO;
import com.fiap.execution.domain.model.Peca;
import com.fiap.execution.domain.model.Servico;

import java.util.List;

public interface CatalogoUseCase {
    Servico criarServico(ServicoRequestDTO request);

    Servico atualizarServico(String id, ServicoRequestDTO request);

    List<Servico> listarServicos();

    Peca criarPeca(PecaRequestDTO request);

    Peca atualizarPeca(String id, PecaRequestDTO request);

    List<Peca> listarPecas();

    Peca buscarPeca(String id);

    Peca entradaEstoque(String id, int quantidade);
}
