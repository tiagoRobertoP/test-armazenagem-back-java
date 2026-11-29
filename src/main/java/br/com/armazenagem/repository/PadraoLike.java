package br.com.armazenagem.repository;

import java.util.Locale;

/** Monta o padrão de um filtro "contém", sem diferenciar maiúsculas de minúsculas. */
final class PadraoLike {

    /** Caractere de escape a informar no LIKE. */
    static final char ESCAPE = '\\';

    private PadraoLike() {
    }

    /**
     * Padrão para comparar com a coluna em minúsculas. "%" e "_" digitados pelo
     * usuário são tratados como texto, não como curingas.
     */
    static String contem(String texto) {
        String escapado = texto.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escapado + "%";
    }
}
