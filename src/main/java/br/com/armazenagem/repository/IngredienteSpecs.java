package br.com.armazenagem.repository;

import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import br.com.armazenagem.domain.Ingrediente;
import br.com.armazenagem.domain.TipoIngrediente;

/** Filtros opcionais da listagem de ingredientes. */
public final class IngredienteSpecs {

    private static final char ESCAPE = '\\';

    private IngredienteSpecs() {
    }

    /** Nome contém o texto, sem diferenciar maiúsculas de minúsculas. */
    public static Specification<Ingrediente> nomeContem(String texto) {
        String padrao = "%" + escaparCuringas(texto.toLowerCase(Locale.ROOT)) + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("nome")), padrao, ESCAPE);
    }

    public static Specification<Ingrediente> doTipo(TipoIngrediente tipo) {
        return (root, query, cb) -> cb.equal(root.get("tipo"), tipo);
    }

    /** Impede que "%" e "_" digitados pelo usuário funcionem como curingas do LIKE. */
    private static String escaparCuringas(String texto) {
        return texto
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
