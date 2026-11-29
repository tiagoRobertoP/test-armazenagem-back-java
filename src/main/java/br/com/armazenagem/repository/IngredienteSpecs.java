package br.com.armazenagem.repository;

import org.springframework.data.jpa.domain.Specification;

import br.com.armazenagem.domain.Ingrediente;
import br.com.armazenagem.domain.TipoIngrediente;

/** Filtros opcionais da listagem de ingredientes. */
public final class IngredienteSpecs {

    private IngredienteSpecs() {
    }

    /** Nome contém o texto, sem diferenciar maiúsculas de minúsculas. */
    public static Specification<Ingrediente> nomeContem(String texto) {
        String padrao = PadraoLike.contem(texto);
        return (root, query, cb) -> cb.like(cb.lower(root.get("nome")), padrao, PadraoLike.ESCAPE);
    }

    public static Specification<Ingrediente> doTipo(TipoIngrediente tipo) {
        return (root, query, cb) -> cb.equal(root.get("tipo"), tipo);
    }
}
