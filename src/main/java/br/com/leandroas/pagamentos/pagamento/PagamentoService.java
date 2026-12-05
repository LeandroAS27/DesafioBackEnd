package br.com.leandroas.pagamentos.pagamento;

import br.com.leandroas.pagamentos.cliente.Cliente;
import br.com.leandroas.pagamentos.cliente.ClienteAutenticado;
import br.com.leandroas.pagamentos.cliente.ClienteRepository;
import br.com.leandroas.pagamentos.gateway.FalhaIntegracaoGatewayException;
import br.com.leandroas.pagamentos.gateway.PaymentGateway;
import br.com.leandroas.pagamentos.gateway.ResultadoCobranca;
import br.com.leandroas.pagamentos.pagamento.dto.CriarPagamentoRequest;
import br.com.leandroas.pagamentos.pagamento.dto.PagamentoResponse;
import br.com.leandroas.pagamentos.transacao.TransacaoPagamento;
import br.com.leandroas.pagamentos.transacao.TransacaoPagamentoRepository;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cria pagamentos do cliente autenticado e mantém seu histórico de estados. */
@Service
public class PagamentoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PagamentoService.class);
    private static final String MENSAGEM_CRIACAO = "Pagamento criado.";
    private static final String MENSAGEM_ESTADO = "Estado retornado pelo gateway.";
    private static final String MENSAGEM_FALHA = "Falha na comunicação com o gateway.";
    private static final String MENSAGEM_NOVA_TENTATIVA = "Nova tentativa de cobrança.";

    private final PagamentoRepository pagamentoRepository;
    private final ClienteRepository clienteRepository;
    private final TransacaoPagamentoRepository transacaoRepository;
    private final PaymentGateway gateway;
    private final String gatewayAtivo;

    public PagamentoService(PagamentoRepository pagamentoRepository, ClienteRepository clienteRepository,
        TransacaoPagamentoRepository transacaoRepository, PaymentGateway gateway,
        @Value("${gateway.ativo}") String gatewayAtivo) {
        this.pagamentoRepository = pagamentoRepository;
        this.clienteRepository = clienteRepository;
        this.transacaoRepository = transacaoRepository;
        this.gateway = gateway;
        this.gatewayAtivo = gatewayAtivo;
    }

    @Transactional(noRollbackFor = FalhaIntegracaoGatewayException.class)
    public PagamentoResponse criarPagamento(ClienteAutenticado clienteAutenticado,
        CriarPagamentoRequest requisicao, String chaveIdempotencia) {
        // O bloqueio por cliente serializa criações para proteger a idempotência concorrente.
        Cliente cliente = clienteRepository.buscarAtivoParaCriacao(clienteAutenticado.id())
            .orElseThrow(() -> new BadCredentialsException("Cliente não autorizado."));
        Optional<Pagamento> pagamentoExistente = pagamentoRepository
            .findByClienteIdAndIdempotencyKey(clienteAutenticado.id(), chaveIdempotencia);
        if (pagamentoExistente.isPresent()) {
            return responderPagamentoExistente(pagamentoExistente.get(), requisicao);
        }

        Pagamento pagamento = registrarPagamento(cliente, requisicao, chaveIdempotencia);
        enviarCobranca(pagamento);
        return PagamentoResponse.de(pagamento);
    }

    @Transactional(readOnly = true)
    public PagamentoResponse buscarPorId(ClienteAutenticado clienteAutenticado, UUID pagamentoId) {
        Pagamento pagamentoEncontrado = pagamentoRepository
            .findByIdAndClienteId(pagamentoId, clienteAutenticado.id())
            .orElseThrow(PagamentoNaoEncontradoException::new);
        return PagamentoResponse.de(pagamentoEncontrado);
    }

    @Transactional
    public PagamentoResponse sincronizarStatus(ClienteAutenticado clienteAutenticado, UUID pagamentoId) {
        Pagamento pagamento = pagamentoRepository
            .buscarDoClienteParaAtualizacao(pagamentoId, clienteAutenticado.id())
            .orElseThrow(PagamentoNaoEncontradoException::new);
        if (pagamento.getStatus() != StatusPagamento.PENDENTE) {
            return PagamentoResponse.de(pagamento);
        }
        ResultadoCobranca resultado = gateway.consultarStatus(pagamento.getId().toString());
        validarResultado(resultado);
        pagamento.registrarDadosCheckout(resultado.idGateway(), resultado.prepayId(), resultado.urlCheckout());
        atualizarStatusSeNecessario(pagamento, resultado.status());
        return PagamentoResponse.de(pagamento);
    }

    private PagamentoResponse responderPagamentoExistente(Pagamento pagamento, CriarPagamentoRequest requisicao) {
        if (!pagamento.correspondeA(requisicao)) {
            throw new ConflitoIdempotenciaException();
        }
        if (pagamento.getStatus() == StatusPagamento.ERRO_INTEGRACAO) {
            registrarMudancaDeStatus(pagamento, StatusPagamento.PENDENTE, MENSAGEM_NOVA_TENTATIVA);
            enviarCobranca(pagamento);
        }
        return PagamentoResponse.de(pagamento);
    }

    private Pagamento registrarPagamento(Cliente cliente, CriarPagamentoRequest requisicao, String chaveIdempotencia) {
        Pagamento pagamento = new Pagamento(cliente, requisicao, chaveIdempotencia, gatewayAtivo);
        pagamentoRepository.saveAndFlush(pagamento);
        transacaoRepository.save(new TransacaoPagamento(
            pagamento, null, StatusPagamento.PENDENTE, pagamento.getCriadoEm(), MENSAGEM_CRIACAO
        ));
        LOGGER.info("Pagamento criado: pagamentoId={}, gateway={}", pagamento.getId(), gatewayAtivo);
        return pagamento;
    }

    private void enviarCobranca(Pagamento pagamento) {
        try {
            LOGGER.info("Iniciando chamada ao gateway: pagamentoId={}", pagamento.getId());
            ResultadoCobranca resultado = gateway.criarCobranca(pagamento);
            validarResultado(resultado);
            pagamento.registrarDadosCheckout(resultado.idGateway(), resultado.prepayId(), resultado.urlCheckout());
            atualizarStatusSeNecessario(pagamento, resultado.status());
        } catch (FalhaIntegracaoGatewayException excecao) {
            registrarMudancaDeStatus(pagamento, StatusPagamento.ERRO_INTEGRACAO, MENSAGEM_FALHA);
            LOGGER.warn("Falha do gateway: pagamentoId={}, gateway={}", pagamento.getId(), gatewayAtivo);
            // A exceção está em noRollbackFor para persistir o erro e a linha do tempo antes do HTTP 502.
            throw excecao;
        }
    }

    private void validarResultado(ResultadoCobranca resultado) {
        if (resultado == null) {
            throw new FalhaIntegracaoGatewayException();
        }
    }

    private void atualizarStatusSeNecessario(Pagamento pagamento, StatusPagamento novoStatus) {
        if (novoStatus == null || pagamento.getStatus() == novoStatus) {
            return;
        }
        registrarMudancaDeStatus(pagamento, novoStatus, MENSAGEM_ESTADO);
    }

    private void registrarMudancaDeStatus(Pagamento pagamento, StatusPagamento novoStatus, String motivo) {
        TransacaoPagamento transacao = pagamento.alterarStatus(novoStatus, motivo);
        transacaoRepository.save(transacao);
        LOGGER.info("Mudança de status: pagamentoId={}, statusAnterior={}, novoStatus={}",
            pagamento.getId(), transacao.getStatusAnterior(), novoStatus);
    }
}
