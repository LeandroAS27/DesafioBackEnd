package br.com.leandroas.pagamentos.pagamento;

import br.com.leandroas.pagamentos.cliente.Cliente;
import br.com.leandroas.pagamentos.pagamento.dto.CriarPagamentoRequest;
import br.com.leandroas.pagamentos.transacao.TransacaoPagamento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "pagamento", uniqueConstraints = {
    @UniqueConstraint(name = "uk_pagamento_cliente_idempotencia", columnNames = {"cliente_id", "idempotency_key"})
})
public class Pagamento {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @DecimalMin(value = "0.00", inclusive = false)
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, length = 3)
    private String moeda;

    @Column(nullable = false, length = 255)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatusPagamento status;

    @Column(name = "id_gateway", length = 255)
    private String idGateway;

    @Column(name = "prepay_id_gateway", length = 255)
    private String prepayIdGateway;

    @Column(name = "url_checkout", length = 2048)
    private String urlCheckout;

    @Column(name = "gateway_utilizado", nullable = false, length = 30)
    private String gatewayUtilizado;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected Pagamento() {
    }

    public Pagamento(Cliente cliente, CriarPagamentoRequest requisicao, String chaveIdempotencia, String gateway) {
        this.id = UUID.randomUUID();
        this.cliente = cliente;
        this.valor = requisicao.valor();
        this.moeda = requisicao.moeda();
        this.descricao = requisicao.descricao();
        this.status = StatusPagamento.PENDENTE;
        this.gatewayUtilizado = gateway;
        this.idempotencyKey = chaveIdempotencia;
        this.criadoEm = Instant.now();
        this.atualizadoEm = criadoEm;
    }

    public TransacaoPagamento alterarStatus(StatusPagamento novoStatus, String motivo) {
        if (!permiteTransicao(status, novoStatus)) {
            throw new TransicaoStatusPagamentoInvalidaException(status, novoStatus);
        }

        StatusPagamento statusAnterior = status;
        status = novoStatus;
        atualizadoEm = Instant.now();
        return new TransacaoPagamento(this, statusAnterior, novoStatus, atualizadoEm, motivo);
    }

    public boolean correspondeA(CriarPagamentoRequest requisicao) {
        return valor.compareTo(requisicao.valor()) == 0
            && moeda.equals(requisicao.moeda())
            && Objects.equals(descricao, requisicao.descricao());
    }

    public void registrarDadosCheckout(String identificadorExterno, String prepayId, String novaUrlCheckout) {
        if (identificadorExterno != null) {
            idGateway = identificadorExterno;
        }
        if (prepayId != null) {
            prepayIdGateway = prepayId;
        }
        if (novaUrlCheckout != null) {
            urlCheckout = novaUrlCheckout;
        }
        atualizadoEm = Instant.now();
    }

    public UUID obterClienteId() {
        return cliente.getId();
    }

    public String getPrepayIdGateway() {
        return prepayIdGateway;
    }

    public String getUrlCheckout() {
        return urlCheckout;
    }

    public UUID getId() {
        return id;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public String getMoeda() {
        return moeda;
    }

    public String getDescricao() {
        return descricao;
    }

    public StatusPagamento getStatus() {
        return status;
    }

    public String getIdGateway() {
        return idGateway;
    }

    public String getGatewayUtilizado() {
        return gatewayUtilizado;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }

    private boolean permiteTransicao(StatusPagamento origem, StatusPagamento destino) {
        if (destino == null || origem == destino) {
            return false;
        }
        if (origem == StatusPagamento.PENDENTE) {
            return true;
        }
        return origem == StatusPagamento.ERRO_INTEGRACAO && destino != StatusPagamento.ERRO_INTEGRACAO;
    }
}
