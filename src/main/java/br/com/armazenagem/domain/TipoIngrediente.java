package br.com.armazenagem.domain;

import java.math.BigDecimal;

/**
 * Tipo de ingrediente. A capacidade máxima de um compartimento depende do tipo
 * que ele está armazenando.
 */
public enum TipoIngrediente {

    SECO("secos", new BigDecimal("600"), Unidade.KG),
    LIQUIDO("líquidos", new BigDecimal("500"), Unidade.L),
    REFRIGERADO("refrigerados", new BigDecimal("400"), Unidade.KG);

    private final String descricaoPlural;
    private final BigDecimal capacidadeMaxima;
    private final Unidade unidade;

    TipoIngrediente(String descricaoPlural, BigDecimal capacidadeMaxima, Unidade unidade) {
        this.descricaoPlural = descricaoPlural;
        this.capacidadeMaxima = capacidadeMaxima;
        this.unidade = unidade;
    }

    /** Usado nas mensagens: "ingredientes secos". */
    public String getDescricaoPlural() {
        return descricaoPlural;
    }

    public BigDecimal getCapacidadeMaxima() {
        return capacidadeMaxima;
    }

    public Unidade getUnidade() {
        return unidade;
    }
}
