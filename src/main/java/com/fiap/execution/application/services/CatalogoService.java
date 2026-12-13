package com.fiap.execution.application.services;

import com.fiap.execution.application.dto.PecaRequestDTO;
import com.fiap.execution.application.dto.ServicoRequestDTO;
import com.fiap.execution.application.exceptions.NaoEncontradoException;
import com.fiap.execution.application.ports.in.CatalogoUseCase;
import com.fiap.execution.application.ports.out.CatalogoRepositoryPort;
import com.fiap.execution.application.ports.out.EstoquePort;
import com.fiap.execution.domain.model.Peca;
import com.fiap.execution.domain.model.Servico;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Catálogo de serviços e peças com preço, e entrada de estoque. */
@Service
public class CatalogoService implements CatalogoUseCase {

    private final CatalogoRepositoryPort repository;
    private final EstoquePort estoque;

    public CatalogoService(CatalogoRepositoryPort repository, EstoquePort estoque) {
        this.repository = repository;
        this.estoque = estoque;
    }

    @Override
    public Servico criarServico(ServicoRequestDTO r) {
        return repository.salvar(Servico.builder().id(UUID.randomUUID().toString()).nome(r.nome())
                .descricao(r.descricao()).precoMaoDeObra(r.precoMaoDeObra())
                .categoria(r.categoria() != null ? r.categoria() : "PREVENTIVA").build());
    }

    @Override
    public Servico atualizarServico(String id, ServicoRequestDTO r) {
        Servico s = repository.buscarServico(id)
                .orElseThrow(() -> new NaoEncontradoException("Serviço não encontrado: " + id));
        s.setNome(r.nome());
        s.setDescricao(r.descricao());
        s.setPrecoMaoDeObra(r.precoMaoDeObra());
        if (r.categoria() != null) {
            s.setCategoria(r.categoria());
        }
        return repository.salvar(s);
    }

    @Override
    public List<Servico> listarServicos() {
        return repository.listarServicos().stream().sorted(Comparator.comparing(Servico::getNome)).toList();
    }

    @Override
    public Peca criarPeca(PecaRequestDTO r) {
        return repository.salvar(Peca.builder().id(UUID.randomUUID().toString()).nome(r.nome())
                .descricao(r.descricao()).precoVenda(r.precoVenda()).quantidadeEstoque(r.quantidadeEstoque())
                .quantidadeMinima(r.quantidadeMinima()).build());
    }

    @Override
    public Peca atualizarPeca(String id, PecaRequestDTO r) {
        Peca p = buscarPeca(id);
        // Estoque só muda por entrada/baixa (operações atômicas), não pelo cadastro.
        p.setNome(r.nome());
        p.setDescricao(r.descricao());
        p.setPrecoVenda(r.precoVenda());
        p.setQuantidadeMinima(r.quantidadeMinima());
        return repository.salvar(p);
    }

    @Override
    public List<Peca> listarPecas() {
        return repository.listarPecas().stream().sorted(Comparator.comparing(Peca::getNome)).toList();
    }

    @Override
    public Peca buscarPeca(String id) {
        return repository.buscarPeca(id).orElseThrow(() -> new NaoEncontradoException("Peça não encontrada: " + id));
    }

    @Override
    public Peca entradaEstoque(String id, int quantidade) {
        buscarPeca(id);
        estoque.entrada(id, quantidade);
        return buscarPeca(id);
    }
}
