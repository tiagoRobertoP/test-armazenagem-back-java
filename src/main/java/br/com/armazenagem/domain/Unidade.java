package br.com.armazenagem.domain;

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
}
