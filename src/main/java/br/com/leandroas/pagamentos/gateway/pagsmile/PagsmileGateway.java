package br.com.leandroas.pagamentos.gateway.pagsmile;

import br.com.leandroas.pagamentos.gateway.FalhaIntegracaoGatewayException;
import br.com.leandroas.pagamentos.gateway.PaymentGateway;
import br.com.leandroas.pagamentos.gateway.ResultadoCobranca;
import br.com.leandroas.pagamentos.pagamento.Pagamento;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "gateway.ativo", havingValue = "pagsmile")
public class PagsmileGateway implements PaymentGateway {

    @Override
    public ResultadoCobranca criarCobranca(Pagamento pagamento) {
        // TODO(gateway): conferir na documentação oficial do sandbox
        throw new FalhaIntegracaoGatewayException();
    }

    @Override
    public ResultadoCobranca consultarStatus(String idGateway) {
        // TODO(gateway): conferir na documentação oficial do sandbox
        throw new FalhaIntegracaoGatewayException();
    }
}
