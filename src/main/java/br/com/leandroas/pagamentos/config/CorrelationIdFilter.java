package br.com.leandroas.pagamentos.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

public class CorrelationIdFilter extends OncePerRequestFilter {

    private static final String HEADER_CORRELACAO = "X-Correlation-Id";
    private static final String CHAVE_MDC = "correlationId";
    private static final Pattern FORMATO_PERMITIDO = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
        throws ServletException, IOException {
        String identificador = obterIdentificador(requisicao);
        resposta.setHeader(HEADER_CORRELACAO, identificador);
        try (MDC.MDCCloseable contexto = MDC.putCloseable(CHAVE_MDC, identificador)) {
            cadeia.doFilter(requisicao, resposta);
        }
    }

    private String obterIdentificador(HttpServletRequest requisicao) {
        String identificadorRecebido = requisicao.getHeader(HEADER_CORRELACAO);
        if (identificadorRecebido != null && FORMATO_PERMITIDO.matcher(identificadorRecebido).matches()) {
            return identificadorRecebido;
        }
        return UUID.randomUUID().toString();
    }
}
