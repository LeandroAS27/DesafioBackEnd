package br.com.leandroas.pagamentos.gateway.simulado;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.leandroas.pagamentos.cliente.Cliente;
import br.com.leandroas.pagamentos.gateway.FalhaIntegracaoGatewayException;
import br.com.leandroas.pagamentos.gateway.ResultadoCobranca;
import br.com.leandroas.pagamentos.pagamento.Pagamento;
import br.com.leandroas.pagamentos.pagamento.PagamentoRepository;
import br.com.leandroas.pagamentos.pagamento.StatusPagamento;
import br.com.leandroas.pagamentos.pagamento.dto.CriarPagamentoRequest;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SimuladoPagsmileGatewayTest {

    @Mock
    private PagamentoRepository pagamentoRepository;

    @Mock
    private Cliente cliente;

    private SimuladoPagsmileGateway gateway;

    @BeforeEach
    void prepararGateway() {
        gateway = new SimuladoPagsmileGateway(pagamentoRepository);
    }

    @Test
    void deveCriarCheckoutPendenteQuandoCentavosForemZero() {
        // dado
        Pagamento pagamento = criarPagamento("10.00");

        // quando
        ResultadoCobranca resultado = gateway.criarCobranca(pagamento);

        // então
        assertEquals(StatusPagamento.PENDENTE, resultado.status());
        assertTrue(resultado.idGateway().matches("SIM-[0-9a-f]{8}"));
        assertTrue(resultado.prepayId().startsWith("SIM-PREPAY-"));
        assertEquals("https://checkout.simulado.local/" + pagamento.getId(), resultado.urlCheckout());
        verifyNoInteractions(pagamentoRepository);
    }

    @Test
    void deveAprovarConsultaQuandoCentavosForemZero() {
        // dado
        Pagamento pagamento = criarPagamento("10.00");
        when(pagamentoRepository.findById(pagamento.getId())).thenReturn(Optional.of(pagamento));

        // quando
        ResultadoCobranca resultado = gateway.consultarStatus(pagamento.getId().toString());

        // então
        assertEquals(StatusPagamento.APROVADO, resultado.status());
        verify(pagamentoRepository).findById(pagamento.getId());
    }

    @Test
    void deveRecusarConsultaQuandoCentavosForemUm() {
        // dado
        Pagamento pagamento = criarPagamento("10.01");
        when(pagamentoRepository.findById(pagamento.getId())).thenReturn(Optional.of(pagamento));

        // quando
        ResultadoCobranca resultado = gateway.consultarStatus(pagamento.getId().toString());

        // então
        assertEquals(StatusPagamento.RECUSADO, resultado.status());
    }

    @Test
    void deveLancarFalhaQuandoCentavosForemDois() {
        // dado
        Pagamento pagamento = criarPagamento("10.02");

        // quando
        FalhaIntegracaoGatewayException excecao =
            assertThrows(FalhaIntegracaoGatewayException.class, () -> gateway.criarCobranca(pagamento));

        // então
        assertEquals(new FalhaIntegracaoGatewayException().getMessage(), excecao.getMessage());
        verifyNoInteractions(pagamentoRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.01", "10.03", "10.99"})
    void deveCriarCheckoutPendenteQuandoCentavosNaoIndicaremErro(String valor) {
        // dado
        Pagamento pagamento = criarPagamento(valor);

        // quando
        ResultadoCobranca resultado = gateway.criarCobranca(pagamento);

        // então
        assertEquals(StatusPagamento.PENDENTE, resultado.status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.02", "10.03", "10.99"})
    void deveManterConsultaPendenteQuandoCentavosNaoIndicaremEstadoFinal(String valor) {
        // dado
        Pagamento pagamento = criarPagamento(valor);
        when(pagamentoRepository.findById(pagamento.getId())).thenReturn(Optional.of(pagamento));

        // quando
        ResultadoCobranca resultado = gateway.consultarStatus(pagamento.getId().toString());

        // então
        assertEquals(StatusPagamento.PENDENTE, resultado.status());
    }

    @Test
    void deveLancarFalhaQuandoPagamentoNaoExistir() {
        // dado
        UUID pagamentoId = UUID.randomUUID();
        when(pagamentoRepository.findById(pagamentoId)).thenReturn(Optional.empty());

        // quando
        FalhaIntegracaoGatewayException excecao = assertThrows(FalhaIntegracaoGatewayException.class,
            () -> gateway.consultarStatus(pagamentoId.toString()));

        // então
        assertEquals(new FalhaIntegracaoGatewayException().getMessage(), excecao.getMessage());
    }

    private Pagamento criarPagamento(String valor) {
        CriarPagamentoRequest requisicao = new CriarPagamentoRequest(new BigDecimal(valor), "BRL", "Pedido simulado");
        return new Pagamento(cliente, requisicao, "pedido-simulado", "simulado");
    }
}
