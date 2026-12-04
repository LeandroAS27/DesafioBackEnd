package br.com.leandroas.pagamentos.gateway.juntossefaz;

import br.com.leandroas.pagamentos.gateway.FalhaIntegracaoGatewayException;
import br.com.leandroas.pagamentos.gateway.PaymentGateway;
import br.com.leandroas.pagamentos.gateway.ResultadoCobranca;
import br.com.leandroas.pagamentos.pagamento.Pagamento;
import br.com.leandroas.pagamentos.pagamento.StatusPagamento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(name = "gateway.ativo", havingValue = "juntossefaz", matchIfMissing = true)
public class JuntosSeFazGateway implements PaymentGateway {

    private static final Logger LOGGER = LoggerFactory.getLogger(JuntosSeFazGateway.class);
    private static final String MENSAGEM_STUB = "Stub local: nenhuma cobrança externa foi enviada.";

    private final RestClient restClient;
    private final String chaveApi;

    public JuntosSeFazGateway(RestClient.Builder construtor,
        @Value("${gateway.base-url}") String urlBase, @Value("${gateway.api-key}") String chaveApi) {
        this.restClient = construtor.baseUrl(urlBase).build();
        this.chaveApi = chaveApi;
    }

    @Override
    public ResultadoCobranca criarCobranca(Pagamento pagamento) {
        LOGGER.info("Chamada ao stub do gateway: pagamentoId={}", pagamento.getId());
        // TODO(gateway): conferir na documentação oficial do sandbox
        // Definir rota, autenticação, payload, limites de tempo, idempotência e mapeamento de erros.
        return new ResultadoCobranca(null, StatusPagamento.PENDENTE, MENSAGEM_STUB);
    }

    @Override
    public ResultadoCobranca consultarStatus(String idGateway) {
        // TODO(gateway): conferir na documentação oficial do sandbox
        throw new FalhaIntegracaoGatewayException();
    }
}
