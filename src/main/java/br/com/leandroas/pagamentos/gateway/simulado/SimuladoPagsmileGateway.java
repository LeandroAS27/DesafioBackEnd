package br.com.leandroas.pagamentos.gateway.simulado;

import br.com.leandroas.pagamentos.gateway.FalhaIntegracaoGatewayException;
import br.com.leandroas.pagamentos.gateway.PaymentGateway;
import br.com.leandroas.pagamentos.gateway.ResultadoCobranca;
import br.com.leandroas.pagamentos.pagamento.Pagamento;
import br.com.leandroas.pagamentos.pagamento.PagamentoRepository;
import br.com.leandroas.pagamentos.pagamento.StatusPagamento;
import java.math.BigDecimal;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "gateway.ativo", havingValue = "simulado")
public class SimuladoPagsmileGateway implements PaymentGateway {

    private static final Logger LOGGER = LoggerFactory.getLogger(SimuladoPagsmileGateway.class);
    private static final int CENTAVOS_APROVACAO = 0;
    private static final int CENTAVOS_RECUSA = 1;
    private static final int CENTAVOS_ERRO_INTEGRACAO = 2;
    private static final int ESCALA_CENTAVOS = 2;
    private static final int TAMANHO_UUID_CURTO = 8;
    private static final String PREFIXO_IDENTIFICADOR = "SIM-";
    private static final String PREFIXO_PREPAY = "SIM-PREPAY-";
    private static final String URL_CHECKOUT = "https://checkout.simulado.local/";
    private static final String MENSAGEM_SIMULACAO = "Resultado simulado localmente, sem cobrança real.";

    private final PagamentoRepository pagamentoRepository;

    public SimuladoPagsmileGateway(PagamentoRepository pagamentoRepository) {
        this.pagamentoRepository = pagamentoRepository;
    }

    @Override
    public ResultadoCobranca criarCobranca(Pagamento pagamento) {
        if (calcularCentavos(pagamento.getValor()) == CENTAVOS_ERRO_INTEGRACAO) {
            LOGGER.warn("pagamentoId={}, status={}", pagamento.getId(), StatusPagamento.ERRO_INTEGRACAO);
            throw new FalhaIntegracaoGatewayException();
        }
        return criarResultado(pagamento, StatusPagamento.PENDENTE);
    }

    @Override
    public ResultadoCobranca consultarStatus(String idGateway) {
        Pagamento pagamento = pagamentoRepository.findById(converterIdentificador(idGateway))
            .orElseThrow(FalhaIntegracaoGatewayException::new);
        StatusPagamento status = decidirStatus(calcularCentavos(pagamento.getValor()));
        return criarResultado(pagamento, status);
    }

    private int calcularCentavos(BigDecimal valor) {
        return valor.remainder(BigDecimal.ONE).movePointRight(ESCALA_CENTAVOS).intValueExact();
    }

    private StatusPagamento decidirStatus(int centavos) {
        if (centavos == CENTAVOS_APROVACAO) {
            return StatusPagamento.APROVADO;
        }
        if (centavos == CENTAVOS_RECUSA) {
            return StatusPagamento.RECUSADO;
        }
        return StatusPagamento.PENDENTE;
    }

    private ResultadoCobranca criarResultado(Pagamento pagamento, StatusPagamento status) {
        String identificadorCurto = pagamento.getId().toString().substring(0, TAMANHO_UUID_CURTO);
        LOGGER.info("pagamentoId={}, status={}", pagamento.getId(), status);
        return new ResultadoCobranca(PREFIXO_IDENTIFICADOR + identificadorCurto, status,
            MENSAGEM_SIMULACAO, PREFIXO_PREPAY + identificadorCurto, URL_CHECKOUT + pagamento.getId());
    }

    private UUID converterIdentificador(String identificador) {
        try {
            return UUID.fromString(identificador);
        } catch (IllegalArgumentException excecao) {
            throw new FalhaIntegracaoGatewayException();
        }
    }
}
