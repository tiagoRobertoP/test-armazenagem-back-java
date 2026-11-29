package br.com.armazenagem.repository;

import java.time.Instant;

import org.springframework.data.jpa.domain.Specification;

import br.com.armazenagem.domain.Movimentacao;
import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.TipoOperacao;

/** Filtros opcionais da consulta do histórico. Cada um é independente e todos se combinam com "e". */
public final class MovimentacaoSpecs {

    private MovimentacaoSpecs() {
    }

    public static Specification<Movimentacao> doCompartimento(String codigo) {
        return (root, query, cb) -> cb.equal(root.get("compartimento").get("codigo"), codigo);
    }

    public static Specification<Movimentacao> doIngrediente(Long ingredienteId) {
        return (root, query, cb) -> cb.equal(root.get("ingrediente").get("id"), ingredienteId);
    }

    /** Tipo do ingrediente no momento da movimentação. */
    public static Specification<Movimentacao> doTipoDeIngrediente(TipoIngrediente tipo) {
        return (root, query, cb) -> cb.equal(root.get("tipoIngrediente"), tipo);
    }

    public static Specification<Movimentacao> daOperacao(TipoOperacao tipoOperacao) {
        return (root, query, cb) -> cb.equal(root.get("tipoOperacao"), tipoOperacao);
    }

    /** Responsável contém o texto, sem diferenciar maiúsculas de minúsculas. */
    public static Specification<Movimentacao> responsavelContem(String texto) {
        String padrao = PadraoLike.contem(texto);
        return (root, query, cb) -> cb.like(cb.lower(root.get("responsavel")), padrao, PadraoLike.ESCAPE);
    }

    /** Movimentações a partir do instante, inclusive. */
    public static Specification<Movimentacao> aPartirDe(Instant inicio) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("dataHora"), inicio);
    }

    /** Movimentações anteriores ao instante, exclusive. */
    public static Specification<Movimentacao> antesDe(Instant fim) {
        return (root, query, cb) -> cb.lessThan(root.get("dataHora"), fim);
    }
}
