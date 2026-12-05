package br.com.leandroas.pagamentos.gateway.pagsmile;

import br.com.leandroas.pagamentos.gateway.FalhaIntegracaoGatewayException;
import br.com.leandroas.pagamentos.gateway.PaymentGateway;
import br.com.leandroas.pagamentos.gateway.ResultadoCobranca;
import br.com.leandroas.pagamentos.pagamento.Pagamento;
import br.com.leandroas.pagamentos.pagamento.StatusPagamento;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
@ConditionalOnProperty(name = "gateway.ativo", havingValue = "pagsmile", matchIfMissing = true)
public class PagsmileGateway implements PaymentGateway {

    private static final Logger LOGGER = LoggerFactory.getLogger(PagsmileGateway.class);
    private static final String CODIGO_SUCESSO = "10000";
    private static final String PEDIDO_DUPLICADO = "duplicate-out_trade_no";
    private static final String ROTA_CRIACAO = "/trade/create";
    private static final String ROTA_CONSULTA = "/trade/query";
    private static final String TIPO_CHECKOUT = "WEB";
    private static final String MENSAGEM_RESULTADO = "Resultado consultado na Pagsmile.";
    private static final int LIMITE_ASSUNTO = 128;
    private static final int ESCALA_MONETARIA = 2;
    private static final BigDecimal VALOR_MINIMO = new BigDecimal("0.01");
    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("999999999");
    private static final DateTimeFormatter FORMATO_INSTANTE =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneOffset.UTC);

    private final RestClient restClient;
    private final PagsmileProperties propriedades;
    private final MapeadorStatusPagsmile mapeador = new MapeadorStatusPagsmile();

    public PagsmileGateway(@Qualifier("pagsmileRestClientBuilder") RestClient.Builder construtor,
        PagsmileProperties propriedades) {
        this.propriedades = propriedades;
        String credenciais = propriedades.appId() + ":" + propriedades.securityKey();
        String autorizacao = "Basic " + Base64.getEncoder()
            .encodeToString(credenciais.getBytes(StandardCharsets.UTF_8));
        this.restClient = construtor.baseUrl(propriedades.baseUrl())
            .defaultHeader(HttpHeaders.AUTHORIZATION, autorizacao).build();
    }

    @Override
    public ResultadoCobranca criarCobranca(Pagamento pagamento) {
        validarValor(pagamento.getValor());
        RespostaHttp resposta = enviarRequisicao(
            ROTA_CRIACAO, criarRequisicao(pagamento), pagamento.getId().toString());
        if (resposta.corpo() != null && PEDIDO_DUPLICADO.equals(resposta.corpo().subcodigo())
            && (resposta.status() == HttpStatus.BAD_REQUEST.value() || resposta.sucessoHttp())) {
            return consultarStatus(pagamento.getId().toString());
        }
        PagsmileResposta corpo = validarResposta(resposta);
        if (estaVazio(corpo.numeroTransacao()) || estaVazio(corpo.urlCheckout())) {
            throw new FalhaIntegracaoGatewayException();
        }
        return new ResultadoCobranca(corpo.numeroTransacao(), StatusPagamento.PENDENTE,
            MENSAGEM_RESULTADO, corpo.prepayId(), corpo.urlCheckout());
    }

    @Override
    public ResultadoCobranca consultarStatus(String idGateway) {
        PagsmileConsultaRequest requisicao =
            new PagsmileConsultaRequest(propriedades.appId(), formatarInstante(), idGateway);
        PagsmileResposta resposta = validarResposta(enviarRequisicao(ROTA_CONSULTA, requisicao, idGateway));
        if (estaVazio(resposta.numeroTransacao())) {
            throw new FalhaIntegracaoGatewayException();
        }
        return new ResultadoCobranca(resposta.numeroTransacao(), mapeador.mapearStatus(resposta.status()),
            MENSAGEM_RESULTADO, null, null);
    }

    private PagsmileCriarCheckoutRequest criarRequisicao(Pagamento pagamento) {
        String descricao = pagamento.getDescricao();
        String assunto = descricao.substring(0, Math.min(descricao.length(), LIMITE_ASSUNTO));
        String valor = pagamento.getValor().setScale(ESCALA_MONETARIA, RoundingMode.HALF_UP).toPlainString();
        return new PagsmileCriarCheckoutRequest(
            propriedades.appId(), pagamento.getId().toString(), propriedades.notifyUrl(), formatarInstante(),
            assunto, valor, pagamento.getMoeda(), descricao, pagamento.obterClienteId().toString(), TIPO_CHECKOUT);
    }

    private RespostaHttp enviarRequisicao(String rota, Object corpo, String pagamentoId) {
        try {
            RespostaHttp resposta = restClient.post().uri(rota).contentType(MediaType.APPLICATION_JSON).body(corpo)
                .exchange((requisicao, retorno) -> new RespostaHttp(
                    retorno.getStatusCode().value(), retorno.bodyTo(PagsmileResposta.class)));
            registrarResposta(pagamentoId, resposta);
            return resposta;
        } catch (RestClientException excecao) {
            LOGGER.warn("Falha de transporte Pagsmile: pagamentoId={}", pagamentoId);
            throw new FalhaIntegracaoGatewayException();
        }
    }

    private PagsmileResposta validarResposta(RespostaHttp resposta) {
        if (resposta == null || !resposta.sucessoHttp() || resposta.corpo() == null
            || !CODIGO_SUCESSO.equals(resposta.corpo().codigo())) {
            throw new FalhaIntegracaoGatewayException();
        }
        return resposta.corpo();
    }

    private void registrarResposta(String pagamentoId, RespostaHttp resposta) {
        PagsmileResposta corpo = resposta.corpo();
        LOGGER.info("Resposta Pagsmile: pagamentoId={}, httpStatus={}, code={}, subCode={}",
            pagamentoId, resposta.status(), protegerCodigo(corpo == null ? null : corpo.codigo()),
            protegerCodigo(corpo == null ? null : corpo.subcodigo()));
    }

    private String protegerCodigo(String codigo) {
        if (codigo == null || !codigo.matches("[A-Za-z0-9_-]{1,64}")) {
            return "AUSENTE_OU_INVALIDO";
        }
        return codigo;
    }

    private void validarValor(BigDecimal valor) {
        if (valor.compareTo(VALOR_MINIMO) < 0 || valor.compareTo(VALOR_MAXIMO) > 0) {
            throw new FalhaIntegracaoGatewayException();
        }
    }

    private boolean estaVazio(String valor) {
        return valor == null || valor.isBlank();
    }

    private String formatarInstante() {
        // TODO(doc): confirmar o fuso do timestamp; UTC é a convenção provisória desta integração.
        return FORMATO_INSTANTE.format(Instant.now());
    }

    private record RespostaHttp(int status, PagsmileResposta corpo) {

        private boolean sucessoHttp() {
            return HttpStatusCode.valueOf(status).is2xxSuccessful();
        }
    }
}
