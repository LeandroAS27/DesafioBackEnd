package br.com.leandroas.pagamentos.gateway;

public class FalhaIntegracaoGatewayException extends RuntimeException {

    public FalhaIntegracaoGatewayException() {
        super("Não foi possível concluir a comunicação com o gateway de pagamentos.");
    }
}
