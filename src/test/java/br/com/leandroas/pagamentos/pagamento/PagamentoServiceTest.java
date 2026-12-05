package br.com.leandroas.pagamentos.pagamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.leandroas.pagamentos.cliente.Cliente;
import br.com.leandroas.pagamentos.cliente.ClienteAutenticado;
import br.com.leandroas.pagamentos.cliente.ClienteRepository;
import br.com.leandroas.pagamentos.gateway.FalhaIntegracaoGatewayException;
import br.com.leandroas.pagamentos.gateway.PaymentGateway;
import br.com.leandroas.pagamentos.gateway.ResultadoCobranca;
import br.com.leandroas.pagamentos.pagamento.dto.CriarPagamentoRequest;
import br.com.leandroas.pagamentos.pagamento.dto.PagamentoResponse;
import br.com.leandroas.pagamentos.transacao.TransacaoPagamento;
import br.com.leandroas.pagamentos.transacao.TransacaoPagamentoRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PagamentoServiceTest {

    private static final UUID CLIENTE_ID = UUID.fromString("f617b675-8a13-4778-a267-f669910c2ac6");
    private static final String CHAVE_IDEMPOTENCIA = "pedido-123";
    private static final String GATEWAY_ATIVO = "juntossefaz";
    private static final CriarPagamentoRequest REQUISICAO =
        new CriarPagamentoRequest(new BigDecimal("49.90"), "BRL", "Pedido 123");

    @Mock
    private PagamentoRepository pagamentoRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private TransacaoPagamentoRepository transacaoRepository;

    @Mock
    private PaymentGateway gateway;

    @Mock
    private Cliente cliente;

    private PagamentoService pagamentoService;

    @BeforeEach
    void prepararServico() {
        pagamentoService = new PagamentoService(
            pagamentoRepository, clienteRepository, transacaoRepository, gateway, GATEWAY_ATIVO
        );
    }

    @Test
    void deveCriarPagamentoAprovadoQuandoGatewayAprovar() {
        // dado
        prepararNovaCriacao();
        when(gateway.criarCobranca(any(Pagamento.class)))
            .thenReturn(new ResultadoCobranca("cobranca-teste", StatusPagamento.APROVADO,
                "Aprovado no teste.", null, null));

        // quando
        PagamentoResponse resposta = pagamentoService
            .criarPagamento(new ClienteAutenticado(CLIENTE_ID), REQUISICAO, CHAVE_IDEMPOTENCIA);

        // então
        assertEquals(StatusPagamento.APROVADO, resposta.status());
        assertEquals("cobranca-teste", resposta.idGateway());
        assertEquals(REQUISICAO.valor(), resposta.valor());
        verificarHistorico(StatusPagamento.APROVADO);
    }

    // TODO(testes): executar a suíte MockMvc com PostgreSQL e adicionar testes de idempotência concorrente.
    @Test
    void deveRegistrarErroIntegracaoQuandoGatewayFalhar() {
        // dado
        prepararNovaCriacao();
        when(gateway.criarCobranca(any(Pagamento.class))).thenThrow(new FalhaIntegracaoGatewayException());

        // quando
        assertThrows(FalhaIntegracaoGatewayException.class, () -> pagamentoService
            .criarPagamento(new ClienteAutenticado(CLIENTE_ID), REQUISICAO, CHAVE_IDEMPOTENCIA));

        // então
        ArgumentCaptor<Pagamento> capturador = ArgumentCaptor.forClass(Pagamento.class);
        verify(pagamentoRepository).saveAndFlush(capturador.capture());
        assertEquals(StatusPagamento.ERRO_INTEGRACAO, capturador.getValue().getStatus());
        verificarHistorico(StatusPagamento.ERRO_INTEGRACAO);
    }

    @Test
    void deveRetornarMesmoPagamentoQuandoChaveECorpoForemRepetidos() {
        // dado
        Pagamento pagamentoExistente = new Pagamento(cliente, REQUISICAO, CHAVE_IDEMPOTENCIA, GATEWAY_ATIVO);
        when(clienteRepository.buscarAtivoParaCriacao(CLIENTE_ID)).thenReturn(Optional.of(cliente));
        when(pagamentoRepository.findByClienteIdAndIdempotencyKey(CLIENTE_ID, CHAVE_IDEMPOTENCIA))
            .thenReturn(Optional.of(pagamentoExistente));

        // quando
        PagamentoResponse resposta = pagamentoService
            .criarPagamento(new ClienteAutenticado(CLIENTE_ID), REQUISICAO, CHAVE_IDEMPOTENCIA);

        // então
        assertEquals(pagamentoExistente.getId(), resposta.id());
        verify(pagamentoRepository, never()).saveAndFlush(any(Pagamento.class));
        verifyNoInteractions(gateway, transacaoRepository);
    }

    @Test
    void deveRecusarChaveRepetidaQuandoCorpoForDiferente() {
        // dado
        Pagamento pagamentoExistente = new Pagamento(cliente, REQUISICAO, CHAVE_IDEMPOTENCIA, GATEWAY_ATIVO);
        CriarPagamentoRequest outraRequisicao = new CriarPagamentoRequest(new BigDecimal("80.00"), "BRL", "Pedido 123");
        when(clienteRepository.buscarAtivoParaCriacao(CLIENTE_ID)).thenReturn(Optional.of(cliente));
        when(pagamentoRepository.findByClienteIdAndIdempotencyKey(CLIENTE_ID, CHAVE_IDEMPOTENCIA))
            .thenReturn(Optional.of(pagamentoExistente));

        // quando
        assertThrows(ConflitoIdempotenciaException.class, () -> pagamentoService
            .criarPagamento(new ClienteAutenticado(CLIENTE_ID), outraRequisicao, CHAVE_IDEMPOTENCIA));

        // então
        verifyNoInteractions(gateway, transacaoRepository);
    }

    @Test
    void deveLancarExcecaoQuandoTransicaoDeEstadoFinalForInvalida() {
        // dado
        Pagamento pagamento = new Pagamento(cliente, REQUISICAO, CHAVE_IDEMPOTENCIA, GATEWAY_ATIVO);
        pagamento.alterarStatus(StatusPagamento.APROVADO, "Aprovação no teste.");

        // quando
        assertThrows(TransicaoStatusPagamentoInvalidaException.class,
            () -> pagamento.alterarStatus(StatusPagamento.CANCELADO, "Cancelamento no teste."));

        // então
        assertEquals(StatusPagamento.APROVADO, pagamento.getStatus());
    }


    @Test
    void deveReenviarCobrancaQuandoPagamentoEstiverComErroIntegracao() {
        // dado
        Pagamento pagamento = prepararPagamentoExistenteComErro();
        when(gateway.criarCobranca(pagamento)).thenReturn(new ResultadoCobranca(
            "transacao-teste", StatusPagamento.PENDENTE, "Checkout criado.", "prepay-teste",
            "https://checkout.example.invalid/pedido"));

        // quando
        PagamentoResponse resposta = pagamentoService
            .criarPagamento(new ClienteAutenticado(CLIENTE_ID), REQUISICAO, CHAVE_IDEMPOTENCIA);

        // então
        assertEquals(StatusPagamento.PENDENTE, resposta.status());
        assertEquals("prepay-teste", resposta.prepayIdGateway());
        assertEquals("https://checkout.example.invalid/pedido", resposta.urlCheckout());
        verify(gateway).criarCobranca(pagamento);
        verificarTransicaoRegistrada(StatusPagamento.ERRO_INTEGRACAO, StatusPagamento.PENDENTE);
    }

    @Test
    void deveRegistrarNovoErroQuandoReenvioFalhar() {
        // dado
        Pagamento pagamento = prepararPagamentoExistenteComErro();
        when(gateway.criarCobranca(pagamento)).thenThrow(new FalhaIntegracaoGatewayException());

        // quando
        assertThrows(FalhaIntegracaoGatewayException.class, () -> pagamentoService
            .criarPagamento(new ClienteAutenticado(CLIENTE_ID), REQUISICAO, CHAVE_IDEMPOTENCIA));

        // então
        assertEquals(StatusPagamento.ERRO_INTEGRACAO, pagamento.getStatus());
        verify(transacaoRepository, times(2)).save(any(TransacaoPagamento.class));
    }

    @ParameterizedTest
    @EnumSource(value = StatusPagamento.class, names = "ERRO_INTEGRACAO", mode = EnumSource.Mode.EXCLUDE)
    void devePermitirRetomadaQuandoEstadoAnteriorForErroIntegracao(StatusPagamento destino) {
        // dado
        Pagamento pagamento = new Pagamento(cliente, REQUISICAO, CHAVE_IDEMPOTENCIA, GATEWAY_ATIVO);
        pagamento.alterarStatus(StatusPagamento.ERRO_INTEGRACAO, "Falha no teste.");

        // quando
        TransacaoPagamento transacao = pagamento.alterarStatus(destino, "Retomada no teste.");

        // então
        assertEquals(destino, pagamento.getStatus());
        assertEquals(StatusPagamento.ERRO_INTEGRACAO, transacao.getStatusAnterior());
    }

    @Test
    void deveAprovarPagamentoQuandoSincronizacaoRetornarSucesso() {
        // dado
        Pagamento pagamento = prepararPagamentoParaSincronizacao();
        when(gateway.consultarStatus(pagamento.getId().toString())).thenReturn(
            new ResultadoCobranca("transacao-teste", StatusPagamento.APROVADO, "Consultado.", null, null));

        // quando
        PagamentoResponse resposta = pagamentoService.sincronizarStatus(new ClienteAutenticado(CLIENTE_ID),
            pagamento.getId());

        // então
        assertEquals(StatusPagamento.APROVADO, resposta.status());
        verificarTransicaoRegistrada(StatusPagamento.PENDENTE, StatusPagamento.APROVADO);
    }

    @Test
    void devePreservarEstadoQuandoConsultaFalhar() {
        // dado
        Pagamento pagamento = prepararPagamentoParaSincronizacao();
        when(gateway.consultarStatus(pagamento.getId().toString())).thenThrow(new FalhaIntegracaoGatewayException());

        // quando
        assertThrows(FalhaIntegracaoGatewayException.class, () ->
            pagamentoService.sincronizarStatus(new ClienteAutenticado(CLIENTE_ID), pagamento.getId()));

        // então
        assertEquals(StatusPagamento.PENDENTE, pagamento.getStatus());
        verifyNoInteractions(transacaoRepository);
    }

    @ParameterizedTest
    @EnumSource(value = StatusPagamento.class, names = "PENDENTE", mode = EnumSource.Mode.EXCLUDE)
    void deveIgnorarConsultaQuandoPagamentoNaoEstiverPendente(StatusPagamento status) {
        // dado
        Pagamento pagamento = prepararPagamentoParaSincronizacao();
        pagamento.alterarStatus(status, "Estado do teste.");

        // quando
        PagamentoResponse resposta = pagamentoService
            .sincronizarStatus(new ClienteAutenticado(CLIENTE_ID), pagamento.getId());

        // então
        assertEquals(status, resposta.status());
        verifyNoInteractions(gateway, transacaoRepository);
    }

    @Test
    void devePreservarCheckoutQuandoConsultaRetornarEstadoDesconhecido() {
        // dado
        Pagamento pagamento = prepararPagamentoParaSincronizacao();
        pagamento.registrarDadosCheckout("transacao-teste", "prepay-teste", "https://checkout.example.invalid/pedido");
        when(gateway.consultarStatus(pagamento.getId().toString()))
            .thenReturn(new ResultadoCobranca("transacao-teste", null, "Estado não suportado.", null, null));

        // quando
        PagamentoResponse resposta = pagamentoService
            .sincronizarStatus(new ClienteAutenticado(CLIENTE_ID), pagamento.getId());

        // então
        assertEquals(StatusPagamento.PENDENTE, resposta.status());
        assertEquals("prepay-teste", resposta.prepayIdGateway());
        assertEquals("https://checkout.example.invalid/pedido", resposta.urlCheckout());
        verifyNoInteractions(transacaoRepository);
    }

    private Pagamento prepararPagamentoExistenteComErro() {
        Pagamento pagamento = new Pagamento(cliente, REQUISICAO, CHAVE_IDEMPOTENCIA, GATEWAY_ATIVO);
        pagamento.alterarStatus(StatusPagamento.ERRO_INTEGRACAO, "Falha no teste.");
        when(clienteRepository.buscarAtivoParaCriacao(CLIENTE_ID)).thenReturn(Optional.of(cliente));
        when(pagamentoRepository.findByClienteIdAndIdempotencyKey(CLIENTE_ID, CHAVE_IDEMPOTENCIA))
            .thenReturn(Optional.of(pagamento));
        return pagamento;
    }

    private Pagamento prepararPagamentoParaSincronizacao() {
        Pagamento pagamento = new Pagamento(cliente, REQUISICAO, CHAVE_IDEMPOTENCIA, GATEWAY_ATIVO);
        when(pagamentoRepository.buscarDoClienteParaAtualizacao(pagamento.getId(), CLIENTE_ID))
            .thenReturn(Optional.of(pagamento));
        return pagamento;
    }

    private void verificarTransicaoRegistrada(StatusPagamento anterior, StatusPagamento novo) {
        ArgumentCaptor<TransacaoPagamento> capturador = ArgumentCaptor.forClass(TransacaoPagamento.class);
        verify(transacaoRepository).save(capturador.capture());
        assertEquals(anterior, capturador.getValue().getStatusAnterior());
        assertEquals(novo, capturador.getValue().getNovoStatus());
    }

    private void prepararNovaCriacao() {
        when(clienteRepository.buscarAtivoParaCriacao(CLIENTE_ID)).thenReturn(Optional.of(cliente));
        when(pagamentoRepository.findByClienteIdAndIdempotencyKey(CLIENTE_ID, CHAVE_IDEMPOTENCIA))
            .thenReturn(Optional.empty());
    }

    private void verificarHistorico(StatusPagamento estadoEsperado) {
        ArgumentCaptor<TransacaoPagamento> capturador = ArgumentCaptor.forClass(TransacaoPagamento.class);
        verify(transacaoRepository, times(2)).save(capturador.capture());
        List<TransacaoPagamento> transacoes = capturador.getAllValues();
        assertEquals(StatusPagamento.PENDENTE, transacoes.get(0).getNovoStatus());
        assertEquals(StatusPagamento.PENDENTE, transacoes.get(1).getStatusAnterior());
        assertEquals(estadoEsperado, transacoes.get(1).getNovoStatus());
    }
}
