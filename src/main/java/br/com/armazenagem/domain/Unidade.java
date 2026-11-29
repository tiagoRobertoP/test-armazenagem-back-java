package br.com.armazenagem.domain;

import java.math.BigDecimal;

public enum Unidade {

    KG("kg"),
    L("L");

    private final String simbolo;

    Unidade(String simbolo) {
        this.simbolo = simbolo;
    }

    public String getSimbolo() {
        return simbolo;
    }

    /**
     * Quantidade para exibição em mensagens: sem zeros à direita e com vírgula
     * decimal. Exemplos: "350 kg", "12,5 L".
     */
    public String formatar(BigDecimal quantidade) {
        String numero = quantidade.stripTrailingZeros().toPlainString().replace('.', ',');
        return numero + " " + simbolo;
    }
}
