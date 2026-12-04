package br.com.leandroas.pagamentos.config;

import br.com.leandroas.pagamentos.cliente.Cliente;
import br.com.leandroas.pagamentos.cliente.ClienteAutenticado;
import br.com.leandroas.pagamentos.cliente.ClienteRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

public class ChaveApiAuthenticationFilter extends OncePerRequestFilter {

    private static final String HEADER_CHAVE_API = "X-API-Key";
    private static final int COMPRIMENTO_MINIMO = 32;
    private static final int COMPRIMENTO_MAXIMO = 512;

    private final ClienteRepository clienteRepository;
    private final HandlerExceptionResolver resolvedorExcecoes;

    public ChaveApiAuthenticationFilter(ClienteRepository clienteRepository,
        HandlerExceptionResolver resolvedorExcecoes) {
        this.clienteRepository = clienteRepository;
        this.resolvedorExcecoes = resolvedorExcecoes;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requisicao, HttpServletResponse resposta, FilterChain cadeia)
        throws ServletException, IOException {
        String chaveApi = requisicao.getHeader(HEADER_CHAVE_API);
        if (chaveApi == null) {
            cadeia.doFilter(requisicao, resposta);
            return;
        }
        try {
            autenticarChave(requisicao, chaveApi);
        } catch (BadCredentialsException excecao) {
            SecurityContextHolder.clearContext();
            resolvedorExcecoes.resolveException(requisicao, resposta, null, excecao);
            return;
        }
        cadeia.doFilter(requisicao, resposta);
    }

    private void autenticarChave(HttpServletRequest requisicao, String chaveApi) {
        validarFormato(requisicao, chaveApi);
        String hashRecebido = calcularHash(chaveApi);
        Cliente cliente = clienteRepository.findByHashChaveApiAndAtivoTrue(hashRecebido)
            .orElseThrow(() -> new BadCredentialsException("Chave de API inválida."));
        if (!MessageDigest.isEqual(HexFormat.of().parseHex(hashRecebido),
            HexFormat.of().parseHex(cliente.getHashChaveApi()))) {
            throw new BadCredentialsException("Chave de API inválida.");
        }
        ClienteAutenticado clienteAutenticado = new ClienteAutenticado(cliente.getId());
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(
            new UsernamePasswordAuthenticationToken(clienteAutenticado, null, List.of())
        );
        SecurityContextHolder.setContext(contexto);
    }

    private void validarFormato(HttpServletRequest requisicao, String chaveApi) {
        int quantidadeHeaders = Collections.list(requisicao.getHeaders(HEADER_CHAVE_API)).size();
        if (quantidadeHeaders != 1 || chaveApi.length() < COMPRIMENTO_MINIMO
            || chaveApi.length() > COMPRIMENTO_MAXIMO) {
            throw new BadCredentialsException("Chave de API inválida.");
        }
    }

    private String calcularHash(String chaveApi) {
        try {
            MessageDigest calculador = MessageDigest.getInstance("SHA-256");
            byte[] hash = calculador.digest(chaveApi.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException excecao) {
            throw new IllegalStateException("SHA-256 não está disponível na JVM.", excecao);
        }
    }
}
