package br.com.leandroas.pagamentos.gateway.pagsmile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.com.leandroas.pagamentos.cliente.Cliente;
import br.com.leandroas.pagamentos.gateway.FalhaIntegracaoGatewayException;
import br.com.leandroas.pagamentos.gateway.ResultadoCobranca;
import br.com.leandroas.pagamentos.pagamento.Pagamento;
import br.com.leandroas.pagamentos.pagamento.StatusPagamento;
import br.com.leandroas.pagamentos.pagamento.dto.CriarPagamentoRequest;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class PagsmileGatewayTest {

    private static final String URL_BASE = "https://gateway-test.pagsmile.com";
    private static final String RESPOSTA_CRIACAO = """
        {"code":"10000","trade_no":"transacao-teste","prepay_id":"prepay-teste",
        "web_url":"https://checkout.example.invalid/pedido","campo_ignorado":true}
        """;

    private MockRestServiceServer servidor;
    private PagsmileGateway gateway;
    private Pagamento pagamento;

    @BeforeEach
    void prepararGateway() {
        RestClient.Builder construtor = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(construtor).build();
        gateway = new PagsmileGateway(construtor, new PagsmileProperties(
            URL_BASE, "app-teste", "chave-teste", "https://example.invalid/notificar", 3000, 10000));
        Cliente cliente = mock(Cliente.class);
        when(cliente.getId()).thenReturn(UUID.randomUUID());
        pagamento = new Pagamento(cliente,
            new CriarPagamentoRequest(new BigDecimal("49.90"), "BRL", "Pedido teste"), "pedido", "pagsmile");
    }

    @AfterEach
    void verificarRequisicoes() {
        servidor.verify();
    }

    @Test
    void deveRetornarCheckoutPendenteQuandoCriacaoForBemSucedida() {
        // dado
        String autorizacao = "Basic " + Base64.getEncoder()
            .encodeToString("app-teste:chave-teste".getBytes(StandardCharsets.UTF_8));
        servidor.expect(requestTo(URL_BASE + "/trade/create")).andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", autorizacao))
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.out_trade_no").value(pagamento.getId().toString()))
            .andExpect(jsonPath("$.buyer_id").value(pagamento.obterClienteId().toString()))
            .andExpect(jsonPath("$.trade_type").value("WEB"))
            .andExpect(jsonPath("$.order_amount").value("49.90"))
            .andRespond(withSuccess(RESPOSTA_CRIACAO, MediaType.APPLICATION_JSON));

        // quando
        ResultadoCobranca resultado = gateway.criarCobranca(pagamento);

        // então
        assertEquals(StatusPagamento.PENDENTE, resultado.status());
        assertEquals("transacao-teste", resultado.idGateway());
        assertEquals("prepay-teste", resultado.prepayId());
        assertEquals("https://checkout.example.invalid/pedido", resultado.urlCheckout());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"code\":\"40002\"}", "", "{invalido}", "{\"code\":\"10000\"}"})
    void deveLancarFalhaQuandoCorpoNaoRepresentarCheckoutValido(String resposta) {
        // dado
        servidor.expect(requestTo(URL_BASE + "/trade/create"))
            .andRespond(withSuccess(resposta, MediaType.APPLICATION_JSON));

        // quando
        FalhaIntegracaoGatewayException excecao =
            assertThrows(FalhaIntegracaoGatewayException.class, () -> gateway.criarCobranca(pagamento));

        // então
        assertEquals(new FalhaIntegracaoGatewayException().getMessage(), excecao.getMessage());
    }

    @Test
    void deveLancarFalhaQuandoServidorRetornarErroHttp() {
        // dado
        servidor.expect(requestTo(URL_BASE + "/trade/create")).andRespond(withServerError());

        // quando
        FalhaIntegracaoGatewayException excecao =
            assertThrows(FalhaIntegracaoGatewayException.class, () -> gateway.criarCobranca(pagamento));

        // então
        assertEquals(FalhaIntegracaoGatewayException.class, excecao.getClass());
    }

    @Test
    void deveLancarFalhaQuandoConexaoExcederLimiteDeTempo() {
        // dado
        servidor.expect(requestTo(URL_BASE + "/trade/create")).andRespond(withException(new SocketTimeoutException()));

        // quando
        FalhaIntegracaoGatewayException excecao =
            assertThrows(FalhaIntegracaoGatewayException.class, () -> gateway.criarCobranca(pagamento));

        // então
        assertEquals(FalhaIntegracaoGatewayException.class, excecao.getClass());
    }

    @ParameterizedTest
    @ValueSource(ints = {200, 400})
    void deveConsultarPedidoQuandoProvedorInformarDuplicidade(int statusHttp) {
        // dado
        servidor.expect(requestTo(URL_BASE + "/trade/create")).andRespond(withStatus(HttpStatus.valueOf(statusHttp))
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"code\":\"40002\",\"sub_code\":\"duplicate-out_trade_no\"}"));
        esperarConsulta("SUCCESS");

        // quando
        ResultadoCobranca resultado = gateway.criarCobranca(pagamento);

        // então
        assertEquals(StatusPagamento.APROVADO, resultado.status());
        assertNull(resultado.urlCheckout());
    }

    @ParameterizedTest
    @CsvSource({"SUCCESS, APROVADO", "REFUSED, RECUSADO", "EXPIRED, CANCELADO",
        "INITIAL, PENDENTE", "PROCESSING, PENDENTE", "AUTHORIZED, PENDENTE", "CANCEL, CANCELADO"})
    void deveMapearEstadoQuandoConsultarPedido(String statusExterno, StatusPagamento esperado) {
        // dado
        esperarConsulta(statusExterno);

        // quando
        ResultadoCobranca resultado = gateway.consultarStatus(pagamento.getId().toString());

        // então
        assertEquals(esperado, resultado.status());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"REFUNDED", "CHARGEBACK", "DISPUTE", "REFUSE_FAILED", "DESCONHECIDO"})
    void devePreservarEstadoQuandoStatusNaoForSuportado(String statusExterno) {
        // dado
        MapeadorStatusPagsmile mapeador = new MapeadorStatusPagsmile();

        // quando
        StatusPagamento resultado = mapeador.mapearStatus(statusExterno);

        // então
        assertNull(resultado);
    }

    private void esperarConsulta(String statusExterno) {
        servidor.expect(requestTo(URL_BASE + "/trade/query")).andExpect(method(HttpMethod.POST))
            .andExpect(jsonPath("$.out_trade_no").value(pagamento.getId().toString()))
            .andRespond(withSuccess(
                "{\"code\":\"10000\",\"trade_no\":\"transacao-teste\",\"trade_status\":\""
                    + statusExterno + "\"}", MediaType.APPLICATION_JSON));
    }
}
