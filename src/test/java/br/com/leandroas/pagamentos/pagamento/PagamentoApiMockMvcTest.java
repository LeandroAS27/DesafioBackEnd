package br.com.leandroas.pagamentos.pagamento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(properties = {
    "gateway.ativo=pagsmile",
    "pagsmile.app-id=app-teste",
    "pagsmile.security-key=chave-teste",
    "pagsmile.base-url=https://gateway-test.pagsmile.com",
    "pagsmile.notify-url=https://example.invalid/notificar"
})
@AutoConfigureMockMvc
@Import(PagamentoApiMockMvcTest.ConfiguracaoHttpSimulado.class)
@Testcontainers(disabledWithoutDocker = true)
class PagamentoApiMockMvcTest {

    private static final String ROTA = "/api/v1/pagamentos";
    private static final String URL_GATEWAY = "https://gateway-test.pagsmile.com";
    private static final String CORPO_VALIDO = "{\"valor\":49.90,\"moeda\":\"BRL\",\"descricao\":\"Pedido teste\"}";
    private static final String CHECKOUT = """
        {"code":"10000","trade_no":"transacao-teste","prepay_id":"prepay-teste",
        "web_url":"https://checkout.example.invalid/pedido"}
        """;

    @Container
    private static final PostgreSQLContainer<?> BANCO = new PostgreSQLContainer<>("postgres:17-alpine");

    private final MockMvc mockMvc;
    private final JdbcTemplate banco;
    private final ObjectMapper conversor;
    private final MockRestServiceServer servidor;

    private String chaveApi;
    private UUID clienteId;

    @Autowired
    PagamentoApiMockMvcTest(MockMvc mockMvc, JdbcTemplate banco, ObjectMapper conversor,
        MockRestServiceServer servidor) {
        this.mockMvc = mockMvc;
        this.banco = banco;
        this.conversor = conversor;
        this.servidor = servidor;
    }

    @DynamicPropertySource
    static void configurarBanco(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", BANCO::getJdbcUrl);
        registro.add("spring.datasource.username", BANCO::getUsername);
        registro.add("spring.datasource.password", BANCO::getPassword);
    }

    @BeforeEach
    void prepararCliente() throws Exception {
        servidor.reset();
        chaveApi = UUID.randomUUID().toString() + UUID.randomUUID();
        clienteId = inserirCliente(chaveApi);
    }

    @AfterEach
    void verificarRequisicoesExternas() {
        servidor.verify();
    }

    @Test
    void deveRetornarCheckoutELocationQuandoCriacaoForBemSucedida() throws Exception {
        // dado
        esperarCriacaoBemSucedida();

        // quando
        MvcResult resultado = mockMvc.perform(criarRequisicao("pedido-criado"))
            .andExpect(status().isCreated()).andExpect(header().exists("Location")).andReturn();

        // então
        String identificador = lerId(resultado);
        assertEquals(ROTA + "/" + identificador, resultado.getResponse().getHeader("Location"));
        assertEquals("https://checkout.example.invalid/pedido",
            conversor.readTree(resultado.getResponse().getContentAsString()).get("urlCheckout").asText());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"valor\":-1,\"moeda\":\"BRL\",\"descricao\":\"Pedido\"}",
        "{\"valor\":49.90,\"moeda\":\"INVALIDA\",\"descricao\":\"Pedido\"}"
    })
    void deveRetornar400QuandoCorpoForInvalido(String corpo) throws Exception {
        // dado
        MockHttpServletRequestBuilder requisicao = criarRequisicao("pedido-invalido").content(corpo);

        // quando
        MvcResult resultado = mockMvc.perform(requisicao).andReturn();

        // então
        assertEquals(400, resultado.getResponse().getStatus());
    }

    @Test
    void deveRetornar400QuandoChaveIdempotenciaEstiverAusente() throws Exception {
        // dado
        MockHttpServletRequestBuilder requisicao = post(ROTA).header("X-API-Key", chaveApi)
            .contentType(MediaType.APPLICATION_JSON).content(CORPO_VALIDO);

        // quando
        MvcResult resultado = mockMvc.perform(requisicao).andReturn();

        // então
        assertEquals(400, resultado.getResponse().getStatus());
    }

    @Test
    void deveRetornar401QuandoChaveApiEstiverAusente() throws Exception {
        // dado
        MockHttpServletRequestBuilder requisicao = post(ROTA).header("Idempotency-Key", "pedido")
            .contentType(MediaType.APPLICATION_JSON).content(CORPO_VALIDO);

        // quando
        MvcResult resultado = mockMvc.perform(requisicao).andReturn();

        // então
        assertEquals(401, resultado.getResponse().getStatus());
    }

    @Test
    void deveRetornar404QuandoPagamentoNaoExistir() throws Exception {
        // dado
        MockHttpServletRequestBuilder requisicao = get(ROTA + "/" + UUID.randomUUID()).header("X-API-Key", chaveApi);

        // quando
        MvcResult resultado = mockMvc.perform(requisicao).andReturn();

        // então
        assertEquals(404, resultado.getResponse().getStatus());
    }

    @Test
    void deveRetornar404QuandoPagamentoPertencerAOutroCliente() throws Exception {
        // dado
        esperarCriacaoBemSucedida();
        String pagamentoId = criarPagamento("pedido-outro-cliente");
        String outraChave = chaveApi + "-outro";
        inserirCliente(outraChave);

        // quando
        MvcResult resultado = mockMvc.perform(get(ROTA + "/" + pagamentoId)
            .header("X-API-Key", outraChave)).andReturn();

        // então
        assertEquals(404, resultado.getResponse().getStatus());
    }

    @Test
    void devePersistirErroIntegracaoQuandoGatewayFalhar() throws Exception {
        // dado
        servidor.expect(requestTo(URL_GATEWAY + "/trade/create")).andRespond(withServerError());

        // quando
        MvcResult resultado = mockMvc.perform(criarRequisicao("pedido-falha")).andReturn();

        // então
        assertEquals(502, resultado.getResponse().getStatus());
        assertEquals("ERRO_INTEGRACAO", buscarStatus("pedido-falha"));
        assertEquals(2, contarTransacoes("pedido-falha"));
    }

    @Test
    void deveRetornarMesmoIdQuandoRepetirPedidoConcluido() throws Exception {
        // dado
        esperarCriacaoBemSucedida();
        String identificador = criarPagamento("pedido-repetido");

        // quando
        MvcResult resultado = mockMvc.perform(criarRequisicao("pedido-repetido"))
            .andExpect(status().isCreated()).andReturn();

        // então
        assertEquals(identificador, lerId(resultado));
        assertEquals(1, contarTransacoes("pedido-repetido"));
    }

    @Test
    void deveReenviarMesmoPagamentoQuandoRepetirPedidoAposFalha() throws Exception {
        // dado
        servidor.expect(requestTo(URL_GATEWAY + "/trade/create")).andRespond(withServerError());
        esperarCriacaoBemSucedida();
        mockMvc.perform(criarRequisicao("pedido-retomado")).andExpect(status().isBadGateway());
        UUID identificador = buscarPagamentoId("pedido-retomado");

        // quando
        MvcResult resultado = mockMvc.perform(criarRequisicao("pedido-retomado"))
            .andExpect(status().isCreated()).andReturn();

        // então
        assertEquals(identificador.toString(), lerId(resultado));
        assertEquals("PENDENTE", buscarStatus("pedido-retomado"));
        assertEquals(3, contarTransacoes("pedido-retomado"));
    }

    @Test
    void deveAprovarPagamentoQuandoSincronizacaoRetornarSucesso() throws Exception {
        // dado
        esperarCriacaoBemSucedida();
        servidor.expect(requestTo(URL_GATEWAY + "/trade/query"))
            .andRespond(withSuccess(
                "{\"code\":\"10000\",\"trade_no\":\"transacao-teste\",\"trade_status\":\"SUCCESS\"}",
                MediaType.APPLICATION_JSON));
        String identificador = criarPagamento("pedido-sincronizado");

        // quando
        mockMvc.perform(post(ROTA + "/" + identificador + "/sincronizar").header("X-API-Key", chaveApi))
            .andExpect(status().isOk());

        // então
        assertEquals("APROVADO", buscarStatus("pedido-sincronizado"));
        assertEquals(2, contarTransacoes("pedido-sincronizado"));
    }

    @Test
    void devePreservarPagamentoQuandoSincronizacaoFalhar() throws Exception {
        // dado
        esperarCriacaoBemSucedida();
        servidor.expect(requestTo(URL_GATEWAY + "/trade/query")).andRespond(withServerError());
        String identificador = criarPagamento("pedido-consulta-falhou");

        // quando
        mockMvc.perform(post(ROTA + "/" + identificador + "/sincronizar").header("X-API-Key", chaveApi))
            .andExpect(status().isBadGateway());

        // então
        assertEquals("PENDENTE", buscarStatus("pedido-consulta-falhou"));
        assertEquals(1, contarTransacoes("pedido-consulta-falhou"));
    }

    private MockHttpServletRequestBuilder criarRequisicao(String chaveIdempotencia) {
        return post(ROTA).header("X-API-Key", chaveApi).header("Idempotency-Key", chaveIdempotencia)
            .contentType(MediaType.APPLICATION_JSON).content(CORPO_VALIDO);
    }

    private void esperarCriacaoBemSucedida() {
        servidor.expect(requestTo(URL_GATEWAY + "/trade/create"))
            .andExpect(jsonPath("$.trade_type").value("WEB"))
            .andExpect(jsonPath("$.out_trade_no").exists())
            .andRespond(withSuccess(CHECKOUT, MediaType.APPLICATION_JSON));
    }

    private String criarPagamento(String chaveIdempotencia) throws Exception {
        return lerId(mockMvc.perform(criarRequisicao(chaveIdempotencia))
            .andExpect(status().isCreated()).andReturn());
    }

    private String lerId(MvcResult resultado) throws Exception {
        return conversor.readTree(resultado.getResponse().getContentAsString()).get("id").asText();
    }

    private UUID inserirCliente(String chave) throws Exception {
        UUID identificador = UUID.randomUUID();
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(chave.getBytes(StandardCharsets.UTF_8));
        banco.update("INSERT INTO cliente (id, nome, email, hash_chave_api, ativo) VALUES (?, ?, ?, ?, TRUE)",
            identificador, "Cliente do teste", identificador + "@example.invalid", HexFormat.of().formatHex(hash));
        return identificador;
    }

    private UUID buscarPagamentoId(String chaveIdempotencia) {
        return banco.queryForObject("SELECT id FROM pagamento WHERE cliente_id = ? AND idempotency_key = ?",
            UUID.class, clienteId, chaveIdempotencia);
    }

    private String buscarStatus(String chaveIdempotencia) {
        return banco.queryForObject("SELECT status FROM pagamento WHERE cliente_id = ? AND idempotency_key = ?",
            String.class, clienteId, chaveIdempotencia);
    }

    private int contarTransacoes(String chaveIdempotencia) {
        Integer quantidade = banco.queryForObject(
            "SELECT count(*) FROM transacao_pagamento WHERE pagamento_id = ?", Integer.class,
            buscarPagamentoId(chaveIdempotencia));
        return quantidade.intValue();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ConfiguracaoHttpSimulado {

        private final RestClient.Builder construtor = RestClient.builder();
        private final MockRestServiceServer servidor = MockRestServiceServer.bindTo(construtor).build();

        @Bean
        @Primary
        @Qualifier("pagsmileRestClientBuilder")
        RestClient.Builder criarConstrutorSimulado() {
            return construtor;
        }

        @Bean
        MockRestServiceServer criarServidorSimulado() {
            return servidor;
        }
    }
}
