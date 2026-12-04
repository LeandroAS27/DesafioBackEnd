package br.com.leandroas.pagamentos.transacao;

import br.com.leandroas.pagamentos.pagamento.Pagamento;
import br.com.leandroas.pagamentos.pagamento.StatusPagamento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transacao_pagamento")
public class TransacaoPagamento {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pagamento_id", nullable = false)
    private Pagamento pagamento;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_anterior", length = 30)
    private StatusPagamento statusAnterior;

    @Enumerated(EnumType.STRING)
    @Column(name = "novo_status", nullable = false, length = 30)
    private StatusPagamento novoStatus;

    @Column(nullable = false)
    private Instant data;

    @Column(nullable = false, length = 255)
    private String mensagem;

    protected TransacaoPagamento() {
    }

    public TransacaoPagamento(Pagamento pagamento, StatusPagamento statusAnterior,
        StatusPagamento novoStatus, Instant data, String mensagem) {
        this.id = UUID.randomUUID();
        this.pagamento = pagamento;
        this.statusAnterior = statusAnterior;
        this.novoStatus = novoStatus;
        this.data = data;
        this.mensagem = mensagem;
    }

    public UUID getId() {
        return id;
    }

    public StatusPagamento getStatusAnterior() {
        return statusAnterior;
    }

    public StatusPagamento getNovoStatus() {
        return novoStatus;
    }

    public Instant getData() {
        return data;
    }

    public String getMensagem() {
        return mensagem;
    }
}
