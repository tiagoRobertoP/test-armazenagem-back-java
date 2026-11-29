package br.com.armazenagem.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Saldo de um ingrediente dentro de um compartimento. */
@Entity
@Table(name = "estoque")
public class Estoque {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "compartimento_id", nullable = false)
    private Compartimento compartimento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ingrediente_id", nullable = false)
    private Ingrediente ingrediente;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal quantidade;

    protected Estoque() {
        // exigido pelo JPA
    }

    public Estoque(Compartimento compartimento, Ingrediente ingrediente, BigDecimal quantidade) {
        this.compartimento = compartimento;
        this.ingrediente = ingrediente;
        this.quantidade = quantidade;
    }

    public void adicionar(BigDecimal quantidade) {
        this.quantidade = this.quantidade.add(quantidade);
    }

    /** Quem chama garante que há saldo suficiente. */
    public void retirar(BigDecimal quantidade) {
        this.quantidade = this.quantidade.subtract(quantidade);
    }

    public Long getId() {
        return id;
    }

    public Compartimento getCompartimento() {
        return compartimento;
    }

    public Ingrediente getIngrediente() {
        return ingrediente;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }
}
