package br.com.armazenagem.domain;

import java.math.BigDecimal;
import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Registro de histórico de uma entrada ou saída. É imutável: não há edição nem
 * exclusão.
 *
 * <p>O tipo e a unidade do ingrediente são copiados no momento da movimentação,
 * para que o histórico não mude se o ingrediente for alterado depois.
 */
@Entity
@Table(name = "movimentacao")
public class Movimentacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "data_hora", nullable = false)
    private Instant dataHora;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "tipo_operacao", nullable = false, length = 10)
    private TipoOperacao tipoOperacao;

    @Column(nullable = false, precision = 10, scale = 3)
    private BigDecimal quantidade;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "tipo_ingrediente", nullable = false, length = 20)
    private TipoIngrediente tipoIngrediente;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 5)
    private Unidade unidade;

    @Column(nullable = false, length = 100)
    private String responsavel;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "compartimento_id", nullable = false)
    private Compartimento compartimento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ingrediente_id", nullable = false)
    private Ingrediente ingrediente;

    protected Movimentacao() {
        // exigido pelo JPA
    }

    public Movimentacao(Instant dataHora, TipoOperacao tipoOperacao, BigDecimal quantidade, String responsavel,
            Compartimento compartimento, Ingrediente ingrediente) {
        this.dataHora = dataHora;
        this.tipoOperacao = tipoOperacao;
        this.quantidade = quantidade;
        this.responsavel = responsavel;
        this.compartimento = compartimento;
        this.ingrediente = ingrediente;
        this.tipoIngrediente = ingrediente.getTipo();
        this.unidade = ingrediente.getTipo().getUnidade();
    }

    public Long getId() {
        return id;
    }

    public Instant getDataHora() {
        return dataHora;
    }

    public TipoOperacao getTipoOperacao() {
        return tipoOperacao;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    public TipoIngrediente getTipoIngrediente() {
        return tipoIngrediente;
    }

    public Unidade getUnidade() {
        return unidade;
    }

    public String getResponsavel() {
        return responsavel;
    }

    public Compartimento getCompartimento() {
        return compartimento;
    }

    public Ingrediente getIngrediente() {
        return ingrediente;
    }
}
