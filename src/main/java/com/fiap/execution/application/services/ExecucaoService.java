package com.fiap.execution.application.services;

import com.fiap.execution.application.dto.ItemSolicitadoDTO;
import com.fiap.execution.application.dto.OrdemExecucaoResponseDTO;
import com.fiap.execution.application.exceptions.NaoEncontradoException;
import com.fiap.execution.application.ports.in.ExecucaoUseCase;
import com.fiap.execution.application.ports.out.CatalogoRepositoryPort;
import com.fiap.execution.application.ports.out.EstoquePort;
import com.fiap.execution.application.ports.out.OrdemExecucaoRepositoryPort;
import com.fiap.execution.domain.exceptions.EstoqueInsuficienteException;
import com.fiap.execution.domain.model.ItemExecucao;
import com.fiap.execution.domain.model.OrdemExecucao;
import com.fiap.execution.domain.model.Peca;
import com.fiap.execution.domain.model.Servico;
import com.fiap.execution.domain.model.StatusExecucao;
import com.fiap.execution.domain.model.TipoItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.fiap.execution.application.dto.TiposMensagem.*;

@Service
public class ExecucaoService implements ExecucaoUseCase {

    private static final Logger log = LoggerFactory.getLogger(ExecucaoService.class);

    private static final Comparator<OrdemExecucao> PRIORIDADE = Comparator
            .comparing(OrdemExecucao::isUrgente).reversed()
            .thenComparing(OrdemExecucao::getRecebidaEm, Comparator.nullsLast(Comparator.naturalOrder()));

    private final OrdemExecucaoRepositoryPort repository;
    private final CatalogoRepositoryPort catalogo;
    private final EstoquePort estoque;
    private final EventosExecucao eventos;

    public ExecucaoService(OrdemExecucaoRepositoryPort repository, CatalogoRepositoryPort catalogo,
                           EstoquePort estoque, EventosExecucao eventos) {
        this.repository = repository;
        this.catalogo = catalogo;
        this.estoque = estoque;
        this.eventos = eventos;
    }

    @Override
    public List<OrdemExecucaoResponseDTO> listarFila(StatusExecucao status) {
        return repository.listarTodas().stream()
                .filter(o -> status != null ? o.getStatus() == status : !o.isEncerrada())
                .sorted(PRIORIDADE)
                .map(OrdemExecucaoResponseDTO::from)
                .toList();
    }

    @Override
    public OrdemExecucaoResponseDTO buscar(Long osId) {
        return OrdemExecucaoResponseDTO.from(carregar(osId));
    }

    @Override
    public OrdemExecucaoResponseDTO iniciarDiagnostico(Long osId) {
        OrdemExecucao ordem = carregar(osId);
        ordem.iniciarDiagnostico();
        repository.salvar(ordem);
        eventos.publicar(DIAGNOSTICO_INICIADO, ordem, Map.of());
        return OrdemExecucaoResponseDTO.from(ordem);
    }

    @Override
    public OrdemExecucaoResponseDTO concluirDiagnostico(Long osId, List<ItemSolicitadoDTO> itens) {
        OrdemExecucao ordem = carregar(osId);
        List<ItemExecucao> resolvidos = resolver(itens);
        ordem.concluirDiagnostico(resolvidos);
        repository.salvar(ordem);
        eventos.publicar(DIAGNOSTICO_CONCLUIDO, ordem, Map.of("itens", EventosExecucao.itens(resolvidos)));
        return OrdemExecucaoResponseDTO.from(ordem);
    }

    @Override
    public OrdemExecucaoResponseDTO iniciarReparo(Long osId) {
        OrdemExecucao ordem = carregar(osId);
        List<ItemExecucao> pecas = ordem.iniciarReparo();
        try {
            estoque.baixar(pecas);
            ordem.registrarBaixa(pecas);
        } catch (EstoqueInsuficienteException e) {
            log.warn("Reparo da OS {} não pode começar: {}", osId, e.getMessage());
            ordem.falhar(e.getMessage());
            repository.salvar(ordem);
            eventos.publicar(REPARO_FALHOU, ordem, Map.of("motivo", e.getMessage()));
            return OrdemExecucaoResponseDTO.from(ordem);
        }
        repository.salvar(ordem);
        Map<String, Object> dados = new HashMap<>();
        if (ordem.getOrcamentoId() != null) {
            dados.put("orcamentoId", ordem.getOrcamentoId());
        }
        eventos.publicar(REPARO_INICIADO, ordem, dados);
        return OrdemExecucaoResponseDTO.from(ordem);
    }

    @Override
    public OrdemExecucaoResponseDTO solicitarAdicional(Long osId, List<ItemSolicitadoDTO> itens) {
        OrdemExecucao ordem = carregar(osId);
        List<ItemExecucao> resolvidos = resolver(itens);
        ordem.solicitarAdicional(resolvidos);
        repository.salvar(ordem);
        eventos.publicar(ORCAMENTO_ADICIONAL_SOLICITADO, ordem, Map.of("itens", EventosExecucao.itens(resolvidos)));
        return OrdemExecucaoResponseDTO.from(ordem);
    }

    @Override
    public OrdemExecucaoResponseDTO concluirReparo(Long osId) {
        OrdemExecucao ordem = carregar(osId);
        ordem.concluir();
        repository.salvar(ordem);
        eventos.publicar(REPARO_CONCLUIDO, ordem, Map.of());
        return OrdemExecucaoResponseDTO.from(ordem);
    }

    @Override
    public OrdemExecucaoResponseDTO registrarFalha(Long osId, String motivo) {
        OrdemExecucao ordem = carregar(osId);
        ordem.falhar(motivo);
        repository.salvar(ordem);
        eventos.publicar(REPARO_FALHOU, ordem, Map.of("motivo", motivo));
        return OrdemExecucaoResponseDTO.from(ordem);
    }

    private OrdemExecucao carregar(Long osId) {
        return repository.buscar(osId)
                .orElseThrow(() -> new NaoEncontradoException("OS " + osId + " não está na oficina"));
    }

    private List<ItemExecucao> resolver(List<ItemSolicitadoDTO> itens) {
        if (itens == null) {
            return List.of();
        }
        return itens.stream().map(this::resolver).toList();
    }

    private ItemExecucao resolver(ItemSolicitadoDTO item) {
        if (item.tipo() == TipoItem.SERVICO) {
            Servico s = catalogo.buscarServico(item.itemId())
                    .filter(Servico::isAtivo)
                    .orElseThrow(() -> new NaoEncontradoException("Serviço não encontrado: " + item.itemId()));
            return new ItemExecucao(TipoItem.SERVICO, s.getId(), s.getNome(), item.quantidade(), s.getPrecoMaoDeObra());
        }
        Peca p = catalogo.buscarPeca(item.itemId())
                .filter(Peca::isAtivo)
                .orElseThrow(() -> new NaoEncontradoException("Peça não encontrada: " + item.itemId()));
        return new ItemExecucao(TipoItem.PECA, p.getId(), p.getNome(), item.quantidade(), p.getPrecoVenda());
    }
}
