package br.com.armazenagem.domain;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Um dos 5 compartimentos do armazém (C1 a C5), criados pela migração.
 *
 * <p>{@code tipoAtual} é mantido mesmo depois que o compartimento esvazia: junto
 * com {@code ultimaMovimentacaoEm}, é o que permite aplicar a regra de que um
 * compartimento só troca de tipo no dia seguinte.
 */
@Entity
@Table(name = "compartimento")
public class Compartimento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 10)
    private String codigo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "tipo_atual", length = 20)
    private TipoIngrediente tipoAtual;

    @Column(name = "ultima_movimentacao_em")
    private Instant ultimaMovimentacaoEm;

    protected Compartimento() {
        // exigido pelo JPA
    }

    public Compartimento(String codigo, TipoIngrediente tipoAtual, Instant ultimaMovimentacaoEm) {
        this.codigo = codigo;
        this.tipoAtual = tipoAtual;
        this.ultimaMovimentacaoEm = ultimaMovimentacaoEm;
    }

    public Long getId() {
        return id;
    }

    public String getCodigo() {
        return codigo;
    }

    public TipoIngrediente getTipoAtual() {
        return tipoAtual;
    }

    public Instant getUltimaMovimentacaoEm() {
        return ultimaMovimentacaoEm;
    }
}
