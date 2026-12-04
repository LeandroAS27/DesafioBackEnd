package br.com.leandroas.pagamentos.cliente;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "cliente")
public class Cliente {

    @Id
    private UUID id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "hash_chave_api", nullable = false, unique = true, length = 64)
    private String hashChaveApi;

    @Column(nullable = false)
    private boolean ativo;

    protected Cliente() {
    }

    public UUID getId() {
        return id;
    }

    public String getHashChaveApi() {
        return hashChaveApi;
    }
}
