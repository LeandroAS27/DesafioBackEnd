package br.com.leandroas.pagamentos.gateway.pagsmile;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "gateway.ativo", havingValue = "pagsmile", matchIfMissing = true)
@EnableConfigurationProperties(PagsmileProperties.class)
public class PagsmileHttpConfig {

    @Bean("pagsmileRestClientBuilder")
    @ConditionalOnMissingBean(name = "pagsmileRestClientBuilder")
    public RestClient.Builder configurarClienteHttp(PagsmileProperties propriedades) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(propriedades.timeoutConexaoMs());
        fabrica.setReadTimeout(propriedades.timeoutLeituraMs());
        return RestClient.builder().requestFactory(fabrica);
    }
}
