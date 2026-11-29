package br.com.armazenagem.dto;

import java.util.List;

import org.springframework.data.domain.Page;

/**
 * Uma página de resultados. É um formato próprio, e não o {@code Page} do
 * Spring serializado, porque o JSON daquele não é estável entre versões.
 *
 * @param pagina número da página, começando em zero
 * @param tamanho quantidade máxima de itens por página
 */
public record PaginaResponse<T>(
        List<T> conteudo,
        int pagina,
        int tamanho,
        long totalElementos,
        int totalPaginas) {

    public static <T> PaginaResponse<T> de(Page<T> pagina) {
        return new PaginaResponse<>(
                pagina.getContent(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages());
    }
}
