package br.com.armazenagem.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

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

    /**
     * Registra que houve uma entrada ou saída.
     *
     * @param tipo   tipo do compartimento depois da movimentação: o do ingrediente
     *               que entrou, ou o mesmo de antes em uma saída
     * @param quando instante da movimentação
     */
    public void registrarMovimentacao(TipoIngrediente tipo, Instant quando) {
        this.tipoAtual = tipo;
        this.ultimaMovimentacaoEm = quando;
    }

    /**
     * Regra do dia: um compartimento que armazenou um tipo hoje só pode
     * armazenar outro tipo amanhã.
     *
     * <p>Este é o único lugar em que a regra é calculada. Só faz sentido para um
     * compartimento vazio; com saldo, a troca de tipo já é impossível.
     *
     * @param hoje dia atual na zona do armazém
     * @param zona zona do armazém
     * @return o dia a partir do qual o compartimento aceita outro tipo, ou
     *         {@code null} se já aceita (nunca foi usado, ou a última
     *         movimentação foi em um dia anterior)
     */
    public LocalDate diaDaLiberacao(LocalDate hoje, ZoneId zona) {
        if (tipoAtual == null || ultimaMovimentacaoEm == null) {
            return null;
        }
        LocalDate diaDaUltimaMovimentacao = ultimaMovimentacaoEm.atZone(zona).toLocalDate();
        return diaDaUltimaMovimentacao.isBefore(hoje) ? null : diaDaUltimaMovimentacao.plusDays(1);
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
