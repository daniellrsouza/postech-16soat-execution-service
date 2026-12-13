package com.fiap.execution.adapters.out.dynamodb;

import com.fiap.execution.application.ports.out.CatalogoRepositoryPort;
import com.fiap.execution.application.ports.out.MensagensProcessadasPort;
import com.fiap.execution.application.ports.out.OrdemExecucaoRepositoryPort;
import com.fiap.execution.domain.model.ItemExecucao;
import com.fiap.execution.domain.model.OrdemExecucao;
import com.fiap.execution.domain.model.Peca;
import com.fiap.execution.domain.model.Servico;
import com.fiap.execution.domain.model.StatusExecucao;
import com.fiap.execution.domain.model.TipoItem;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Expression;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.PutItemEnhancedRequest;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class ExecucaoDynamoDbAdapter implements OrdemExecucaoRepositoryPort, CatalogoRepositoryPort, MensagensProcessadasPort {

    private static final Duration TTL_MENSAGENS = Duration.ofDays(7);

    private final DynamoDbTable<OrdemExecucaoBean> ordens;
    private final DynamoDbTable<CatalogoBean> catalogo;
    private final DynamoDbTable<MensagemProcessadaBean> mensagens;

    public ExecucaoDynamoDbAdapter(DynamoDbEnhancedClient client, DynamoDbProperties props) {
        this.ordens = client.table(props.tabelaOrdens(), TableSchema.fromBean(OrdemExecucaoBean.class));
        this.catalogo = client.table(props.tabelaCatalogo(), TableSchema.fromBean(CatalogoBean.class));
        this.mensagens = client.table(props.tabelaMensagens(), TableSchema.fromBean(MensagemProcessadaBean.class));
    }

    // ---- ordens ----

    @Override
    public OrdemExecucao salvar(OrdemExecucao o) {
        ordens.putItem(paraBean(o));
        return o;
    }

    @Override
    public Optional<OrdemExecucao> buscar(Long osId) {
        return Optional.ofNullable(ordens.getItem(Key.builder().partitionValue(osId).build()))
                .map(ExecucaoDynamoDbAdapter::paraDominio);
    }

    @Override
    public List<OrdemExecucao> listarTodas() {
        // Volume de uma oficina: scan é suficiente e evita um índice pago a mais.
        return ordens.scan().items().stream().map(ExecucaoDynamoDbAdapter::paraDominio).toList();
    }

    // ---- catálogo ----

    @Override
    public Servico salvar(Servico s) {
        CatalogoBean b = new CatalogoBean();
        b.setTipo(TipoItem.SERVICO.name());
        b.setId(s.getId());
        b.setNome(s.getNome());
        b.setDescricao(s.getDescricao());
        b.setPreco(s.getPrecoMaoDeObra());
        b.setCategoria(s.getCategoria());
        b.setAtivo(s.isAtivo());
        catalogo.putItem(b);
        return s;
    }

    @Override
    public Optional<Servico> buscarServico(String id) {
        return buscarCatalogo(TipoItem.SERVICO, id).map(ExecucaoDynamoDbAdapter::servico);
    }

    @Override
    public List<Servico> listarServicos() {
        return listarCatalogo(TipoItem.SERVICO).stream().map(ExecucaoDynamoDbAdapter::servico).toList();
    }

    @Override
    public Peca salvar(Peca p) {
        CatalogoBean b = new CatalogoBean();
        b.setTipo(TipoItem.PECA.name());
        b.setId(p.getId());
        b.setNome(p.getNome());
        b.setDescricao(p.getDescricao());
        b.setPreco(p.getPrecoVenda());
        b.setQuantidadeEstoque(p.getQuantidadeEstoque());
        b.setQuantidadeMinima(p.getQuantidadeMinima());
        b.setAtivo(p.isAtivo());
        catalogo.putItem(b);
        return p;
    }

    @Override
    public Optional<Peca> buscarPeca(String id) {
        return buscarCatalogo(TipoItem.PECA, id).map(ExecucaoDynamoDbAdapter::peca);
    }

    @Override
    public List<Peca> listarPecas() {
        return listarCatalogo(TipoItem.PECA).stream().map(ExecucaoDynamoDbAdapter::peca).toList();
    }

    // ---- idempotência ----

    @Override
    public boolean registrarSeNova(String messageId) {
        MensagemProcessadaBean b = new MensagemProcessadaBean();
        b.setMessageId(messageId);
        b.setExpiraEm(Instant.now().plus(TTL_MENSAGENS).getEpochSecond());
        try {
            mensagens.putItem(PutItemEnhancedRequest.builder(MensagemProcessadaBean.class)
                    .item(b)
                    .conditionExpression(Expression.builder().expression("attribute_not_exists(messageId)").build())
                    .build());
            return true;
        } catch (ConditionalCheckFailedException e) {
            return false;
        }
    }

    private Optional<CatalogoBean> buscarCatalogo(TipoItem tipo, String id) {
        return Optional.ofNullable(catalogo.getItem(Key.builder().partitionValue(tipo.name()).sortValue(id).build()));
    }

    private List<CatalogoBean> listarCatalogo(TipoItem tipo) {
        return catalogo.query(QueryConditional.keyEqualTo(Key.builder().partitionValue(tipo.name()).build()))
                .items().stream().toList();
    }

    private static Servico servico(CatalogoBean b) {
        return Servico.builder().id(b.getId()).nome(b.getNome()).descricao(b.getDescricao())
                .precoMaoDeObra(b.getPreco()).categoria(b.getCategoria())
                .ativo(!Boolean.FALSE.equals(b.getAtivo())).build();
    }

    private static Peca peca(CatalogoBean b) {
        return Peca.builder().id(b.getId()).nome(b.getNome()).descricao(b.getDescricao()).precoVenda(b.getPreco())
                .quantidadeEstoque(b.getQuantidadeEstoque() != null ? b.getQuantidadeEstoque() : 0)
                .quantidadeMinima(b.getQuantidadeMinima() != null ? b.getQuantidadeMinima() : 0)
                .ativo(!Boolean.FALSE.equals(b.getAtivo())).build();
    }

    static OrdemExecucaoBean paraBean(OrdemExecucao o) {
        OrdemExecucaoBean b = new OrdemExecucaoBean();
        b.setOsId(o.getOsId());
        b.setSagaId(o.getSagaId() != null ? o.getSagaId().toString() : null);
        b.setCorrelationId(o.getCorrelationId());
        b.setClienteId(o.getClienteId());
        b.setVeiculoId(o.getVeiculoId());
        b.setQueixaCliente(o.getQueixaCliente());
        b.setUrgente(o.isUrgente());
        b.setStatus(o.getStatus().name());
        b.setOrcamentoId(o.getOrcamentoId());
        b.setItens(beans(o.getItens()));
        b.setItensAdicionaisPendentes(beans(o.getItensAdicionaisPendentes()));
        b.setPecasBaixadas(beans(o.getPecasBaixadas()));
        b.setMotivo(o.getMotivo());
        b.setRecebidaEm(o.getRecebidaEm());
        b.setAtualizadaEm(o.getAtualizadaEm());
        return b;
    }

    static OrdemExecucao paraDominio(OrdemExecucaoBean b) {
        return OrdemExecucao.builder()
                .osId(b.getOsId())
                .sagaId(b.getSagaId() != null ? UUID.fromString(b.getSagaId()) : null)
                .correlationId(b.getCorrelationId())
                .clienteId(b.getClienteId())
                .veiculoId(b.getVeiculoId())
                .queixaCliente(b.getQueixaCliente())
                .urgente(Boolean.TRUE.equals(b.getUrgente()))
                .status(StatusExecucao.valueOf(b.getStatus()))
                .orcamentoId(b.getOrcamentoId())
                .itens(dominio(b.getItens()))
                .itensAdicionaisPendentes(dominio(b.getItensAdicionaisPendentes()))
                .pecasBaixadas(dominio(b.getPecasBaixadas()))
                .motivo(b.getMotivo())
                .recebidaEm(b.getRecebidaEm())
                .atualizadaEm(b.getAtualizadaEm())
                .build();
    }

    private static List<ItemExecucaoBean> beans(List<ItemExecucao> itens) {
        return itens.stream().map(ItemExecucaoBean::de).toList();
    }

    private static List<ItemExecucao> dominio(List<ItemExecucaoBean> beans) {
        return beans == null ? new ArrayList<>() : new ArrayList<>(beans.stream().map(ItemExecucaoBean::paraDominio).toList());
    }
}
