
package br.com.leandroas.pagamentos.config;

import br.com.leandroas.pagamentos.cliente.ClienteRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration
public class SecurityConfig {

    private final ClienteRepository clienteRepository;
    private final HandlerExceptionResolver resolvedorExcecoes;

    public SecurityConfig(ClienteRepository clienteRepository,
        @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolvedorExcecoes) {
        this.clienteRepository = clienteRepository;
        this.resolvedorExcecoes = resolvedorExcecoes;
    }

    @Bean
    public SecurityFilterChain configurarSeguranca(HttpSecurity seguranca) throws Exception {
        // A API autentica por header explícito e não utiliza cookies nem sessões do navegador.
        seguranca.csrf(configuracao -> configuracao.disable());
        seguranca.sessionManagement(configuracao ->
            configuracao.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        seguranca.requestCache(configuracao -> configuracao.disable());
        seguranca.formLogin(configuracao -> configuracao.disable());
        seguranca.httpBasic(configuracao -> configuracao.disable());
        seguranca.logout(configuracao -> configuracao.disable());
        configurarAutorizacao(seguranca);
        configurarErros(seguranca);
        seguranca.addFilterBefore(new CorrelationIdFilter(), SecurityContextHolderFilter.class);
        seguranca.addFilterBefore(new ChaveApiAuthenticationFilter(clienteRepository, resolvedorExcecoes),
            UsernamePasswordAuthenticationFilter.class);
        return seguranca.build();
    }

    private void configurarAutorizacao(HttpSecurity seguranca) throws Exception {
        seguranca.authorizeHttpRequests(autorizacao -> autorizacao
            .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/actuator/health").permitAll()
            .anyRequest().authenticated());
    }

    private void configurarErros(HttpSecurity seguranca) throws Exception {
        seguranca.exceptionHandling(configuracao -> configuracao
            .authenticationEntryPoint((requisicao, resposta, excecao) -> resolvedorExcecoes.resolveException(
                requisicao, resposta, null, new BadCredentialsException("Autenticação por X-API-Key obrigatória.")
            ))
            .accessDeniedHandler((requisicao, resposta, excecao) ->
                resolvedorExcecoes.resolveException(requisicao, resposta, null, excecao)));
    }
}
