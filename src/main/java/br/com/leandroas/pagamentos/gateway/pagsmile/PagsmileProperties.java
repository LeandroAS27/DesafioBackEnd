package br.com.leandroas.pagamentos.gateway.pagsmile;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pagsmile")
public record PagsmileProperties(
    String baseUrl, String appId, String securityKey, String notifyUrl,
    int timeoutConexaoMs, int timeoutLeituraMs
) {

    public PagsmileProperties {
        if (appId == null || appId.isBlank()) {
            throw new IllegalStateException("Configure PAGSMILE_APP_ID para utilizar a Pagsmile.");
        }
        if (securityKey == null || securityKey.isBlank()) {
            throw new IllegalStateException("Configure PAGSMILE_SECURITY_KEY para utilizar a Pagsmile.");
        }
        if (timeoutConexaoMs <= 0 || timeoutLeituraMs <= 0) {
            throw new IllegalStateException("Os limites de tempo da Pagsmile devem ser positivos.");
        }
    }

    @Override
    public String toString() {
        return "PagsmileProperties[credenciais protegidas]";
    }
}
