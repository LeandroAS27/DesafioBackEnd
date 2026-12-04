package br.com.leandroas.pagamentos.transacao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.leandroas.pagamentos.cliente.Cliente;
import br.com.leandroas.pagamentos.cliente.ClienteAutenticado;
import br.com.leandroas.pagamentos.pagamento.Pagamento;
import br.com.leandroas.pagamentos.pagamento.PagamentoNaoEncontradoException;
import br.com.leandroas.pagamentos.pagamento.PagamentoRepository;
import br.com.leandroas.pagamentos.pagamento.StatusPagamento;
import br.com.leandroas.pagamentos.pagamento.dto.CriarPagamentoRequest;
import br.com.leandroas.pagamentos.pagamento.dto.PagamentoResponse;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class HistoricoTransacoesServiceTest {

    private static final UUID CLIENTE_ID = UUID.fromString("f617b675-8a13-4778-a267-f669910c2ac6");
    private static final UUID PAGAMENTO_ID = UUID.fromString("bd504dfa-a440-4a36-9dc5-713f474e5070");
    private static final Instant INICIO = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant FIM = Instant.parse("2026-12-04T23:59:59Z");

    @Mock
    private PagamentoRepository pagamentoRepository;

    @Mock
    private TransacaoPagamentoRepository transacaoRepository;

    @Mock
    private Root<Pagamento> raiz;

    @Mock
    private Path<Cliente> caminhoCliente;

    @Mock
    private Path<UUID> caminhoClienteId;

    @Mock
    private Path<StatusPagamento> caminhoStatus;

    @Mock
    private Path<Instant> caminhoCriadoEm;

    @Mock
    private CriteriaBuilder construtor;

    @Mock
    private Predicate condicaoCliente;

    @Mock
    private Predicate condicaoStatus;

    @Mock
    private Predicate condicaoInicio;

    @Mock
    private Predicate condicaoFim;

    @Mock
    private Cliente cliente;

    @Captor
    private ArgumentCaptor<Specification<Pagamento>> capturadorEspecificacao;

    private HistoricoTransacoesService historicoService;

    @BeforeEach
    void prepararServico() {
        historicoService = new HistoricoTransacoesService(pagamentoRepository, transacaoRepository);
    }

    @Test
    void deveAplicarFiltrosESempreRestringirHistoricoAoClienteAutenticado() {
        // dado
        FiltroHistoricoTransacoes filtro = new FiltroHistoricoTransacoes(StatusPagamento.PENDENTE, INICIO, FIM);
        PageRequest paginacao = PageRequest.of(0, 20);
        CriarPagamentoRequest requisicao = new CriarPagamentoRequest(new BigDecimal("49.90"), "BRL", "Pedido");
        Pagamento pagamento = new Pagamento(cliente, requisicao, "pedido-teste", "juntossefaz");
        when(pagamentoRepository.findAll(ArgumentMatchers.<Specification<Pagamento>>any(), eq(paginacao)))
            .thenReturn(new PageImpl<>(List.of(pagamento), paginacao, 1));
        prepararCaminhosECondicoes(filtro);

        // quando
        Page<PagamentoResponse> resposta = historicoService
            .buscarHistorico(new ClienteAutenticado(CLIENTE_ID), filtro, paginacao);

        // então
        verificarFiltrosCombinados(paginacao);
        assertEquals(1, resposta.getTotalElements());
        assertEquals(pagamento.getId(), resposta.getContent().get(0).id());
    }

    @Test
    void deveRetornarNaoEncontradoAoConsultarTransacoesDeOutroCliente() {
        // dado
        when(pagamentoRepository.findByIdAndClienteId(PAGAMENTO_ID, CLIENTE_ID)).thenReturn(Optional.empty());

        // quando
        assertThrows(PagamentoNaoEncontradoException.class,
            () -> historicoService.buscarTransacoes(new ClienteAutenticado(CLIENTE_ID), PAGAMENTO_ID));

        // então
        verify(pagamentoRepository).findByIdAndClienteId(PAGAMENTO_ID, CLIENTE_ID);
        verifyNoInteractions(transacaoRepository);
    }

    @Test
    void deveBuscarLinhaDoTempoSomenteComPagamentoEClienteAutenticado() {
        // dado
        CriarPagamentoRequest requisicao = new CriarPagamentoRequest(new BigDecimal("49.90"), "BRL", "Pedido");
        Pagamento pagamento = new Pagamento(cliente, requisicao, "pedido-teste", "juntossefaz");
        TransacaoPagamento transacao = pagamento.alterarStatus(StatusPagamento.APROVADO, "Aprovação no teste.");
        when(pagamentoRepository.findByIdAndClienteId(PAGAMENTO_ID, CLIENTE_ID)).thenReturn(Optional.of(pagamento));
        when(transacaoRepository
            .findByPagamentoIdAndPagamentoClienteIdOrderByDataAscIdAsc(PAGAMENTO_ID, CLIENTE_ID))
            .thenReturn(List.of(transacao));

        // quando
        List<TransacaoPagamentoResponse> resposta = historicoService
            .buscarTransacoes(new ClienteAutenticado(CLIENTE_ID), PAGAMENTO_ID);

        // então
        assertEquals(StatusPagamento.APROVADO, resposta.get(0).novoStatus());
        verify(transacaoRepository)
            .findByPagamentoIdAndPagamentoClienteIdOrderByDataAscIdAsc(PAGAMENTO_ID, CLIENTE_ID);
    }

    private void prepararCaminhosECondicoes(FiltroHistoricoTransacoes filtro) {
        when(raiz.<Cliente>get("cliente")).thenReturn(caminhoCliente);
        when(caminhoCliente.<UUID>get("id")).thenReturn(caminhoClienteId);
        when(raiz.<StatusPagamento>get("status")).thenReturn(caminhoStatus);
        when(raiz.<Instant>get("criadoEm")).thenReturn(caminhoCriadoEm);
        when(construtor.equal(caminhoClienteId, CLIENTE_ID)).thenReturn(condicaoCliente);
        when(construtor.equal(caminhoStatus, filtro.status())).thenReturn(condicaoStatus);
        when(construtor.greaterThanOrEqualTo(caminhoCriadoEm, INICIO)).thenReturn(condicaoInicio);
        when(construtor.lessThanOrEqualTo(caminhoCriadoEm, FIM)).thenReturn(condicaoFim);
    }

    private void verificarFiltrosCombinados(PageRequest paginacao) {
        verify(pagamentoRepository).findAll(capturadorEspecificacao.capture(), eq(paginacao));
        capturadorEspecificacao.getValue().toPredicate(raiz, null, construtor);
        verify(construtor).equal(caminhoClienteId, CLIENTE_ID);
        verify(construtor).equal(caminhoStatus, StatusPagamento.PENDENTE);
        verify(construtor).greaterThanOrEqualTo(caminhoCriadoEm, INICIO);
        verify(construtor).lessThanOrEqualTo(caminhoCriadoEm, FIM);
        verify(construtor).and(new Predicate[] {condicaoCliente, condicaoStatus, condicaoInicio, condicaoFim});
    }
}
