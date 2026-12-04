package br.com.leandroas.pagamentos.transacao;

import br.com.leandroas.pagamentos.cliente.ClienteAutenticado;
import br.com.leandroas.pagamentos.pagamento.Pagamento;
import br.com.leandroas.pagamentos.pagamento.PagamentoNaoEncontradoException;
import br.com.leandroas.pagamentos.pagamento.PagamentoRepository;
import br.com.leandroas.pagamentos.pagamento.dto.PagamentoResponse;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consulta pagamentos e transações sempre limitados ao cliente autenticado. */
@Service
@Transactional(readOnly = true)
public class HistoricoTransacoesService {

    private final PagamentoRepository pagamentoRepository;
    private final TransacaoPagamentoRepository transacaoRepository;

    public HistoricoTransacoesService(PagamentoRepository pagamentoRepository,
        TransacaoPagamentoRepository transacaoRepository) {
        this.pagamentoRepository = pagamentoRepository;
        this.transacaoRepository = transacaoRepository;
    }

    public Page<PagamentoResponse> buscarHistorico(ClienteAutenticado clienteAutenticado,
        FiltroHistoricoTransacoes filtro, Pageable paginacao) {
        Specification<Pagamento> especificacao = criarEspecificacao(clienteAutenticado, filtro);
        return pagamentoRepository.findAll(especificacao, paginacao).map(PagamentoResponse::de);
    }

    public List<TransacaoPagamentoResponse> buscarTransacoes(ClienteAutenticado clienteAutenticado, UUID pagamentoId) {
        pagamentoRepository.findByIdAndClienteId(pagamentoId, clienteAutenticado.id())
            .orElseThrow(PagamentoNaoEncontradoException::new);
        List<TransacaoPagamento> transacoes = transacaoRepository
            .findByPagamentoIdAndPagamentoClienteIdOrderByDataAscIdAsc(pagamentoId, clienteAutenticado.id());
        List<TransacaoPagamentoResponse> respostas = new ArrayList<>();
        for (TransacaoPagamento transacao : transacoes) {
            respostas.add(TransacaoPagamentoResponse.de(transacao));
        }
        return List.copyOf(respostas);
    }

    private Specification<Pagamento> criarEspecificacao(ClienteAutenticado clienteAutenticado,
        FiltroHistoricoTransacoes filtro) {
        return (raiz, consulta, construtor) -> {
            List<Predicate> condicoes = new ArrayList<>();
            condicoes.add(construtor.equal(raiz.get("cliente").get("id"), clienteAutenticado.id()));
            adicionarFiltros(raiz, construtor, filtro, condicoes);
            return construtor.and(condicoes.toArray(Predicate[]::new));
        };
    }

    private void adicionarFiltros(Root<Pagamento> raiz, CriteriaBuilder construtor,
        FiltroHistoricoTransacoes filtro, List<Predicate> condicoes) {
        if (filtro.status() != null) {
            condicoes.add(construtor.equal(raiz.get("status"), filtro.status()));
        }
        if (filtro.dataInicio() != null) {
            condicoes.add(construtor.greaterThanOrEqualTo(raiz.get("criadoEm"), filtro.dataInicio()));
        }
        if (filtro.dataFim() != null) {
            condicoes.add(construtor.lessThanOrEqualTo(raiz.get("criadoEm"), filtro.dataFim()));
        }
    }
}
