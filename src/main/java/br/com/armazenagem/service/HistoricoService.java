package br.com.armazenagem.service;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.armazenagem.config.RelogioDoArmazem;
import br.com.armazenagem.domain.Movimentacao;
import br.com.armazenagem.dto.FiltroMovimentacao;
import br.com.armazenagem.dto.MovimentacaoResponse;
import br.com.armazenagem.dto.PaginaResponse;
import br.com.armazenagem.exception.CodigoErro;
import br.com.armazenagem.exception.RegraDeNegocioException;
import br.com.armazenagem.repository.MovimentacaoRepository;
import br.com.armazenagem.repository.MovimentacaoSpecs;

/** Consulta do histórico de movimentações. Só lê: o histórico não tem alteração nem exclusão. */
@Service
public class HistoricoService {

    public static final int TAMANHO_PADRAO = 20;
    public static final int TAMANHO_MAXIMO = 100;

    /** Campos aceitos em {@code sort}: nome usado na API e propriedade da entidade. */
    private static final Map<String, String> CAMPOS_DE_ORDENACAO = Map.of(
            "dataHora", "dataHora",
            "quantidade", "quantidade",
            "responsavel", "responsavel");

    private final MovimentacaoRepository movimentacaoRepository;
    private final RelogioDoArmazem relogio;

    public HistoricoService(MovimentacaoRepository movimentacaoRepository, RelogioDoArmazem relogio) {
        this.movimentacaoRepository = movimentacaoRepository;
        this.relogio = relogio;
    }

    /**
     * @param pagina    número da página, começando em zero
     * @param tamanho   itens por página; acima de {@value #TAMANHO_MAXIMO} é reduzido ao máximo
     * @param ordenacao {@code campo,direcao}, por exemplo {@code dataHora,asc}; sem valor, da
     *                  movimentação mais recente para a mais antiga
     */
    @Transactional(readOnly = true)
    public PaginaResponse<MovimentacaoResponse> listar(FiltroMovimentacao filtro, int pagina, int tamanho,
            String ordenacao) {
        if (pagina < 0) {
            throw invalido("A página não pode ser negativa.");
        }
        if (tamanho < 1) {
            throw invalido("O tamanho da página deve ser de pelo menos 1.");
        }
        if (filtro.de() != null && filtro.ate() != null && filtro.de().isAfter(filtro.ate())) {
            throw invalido("O início do período (%s) é posterior ao fim (%s).".formatted(filtro.de(), filtro.ate()));
        }

        PageRequest paginacao = PageRequest.of(pagina, Math.min(tamanho, TAMANHO_MAXIMO), ordem(ordenacao));

        return PaginaResponse.de(movimentacaoRepository
                .findAll(Specification.allOf(filtros(filtro)), paginacao)
                .map(MovimentacaoResponse::de));
    }

    private List<Specification<Movimentacao>> filtros(FiltroMovimentacao filtro) {
        List<Specification<Movimentacao>> filtros = new ArrayList<>();
        if (preenchido(filtro.compartimento())) {
            filtros.add(MovimentacaoSpecs.doCompartimento(filtro.compartimento().strip().toUpperCase(Locale.ROOT)));
        }
        if (filtro.ingredienteId() != null) {
            filtros.add(MovimentacaoSpecs.doIngrediente(filtro.ingredienteId()));
        }
        if (filtro.tipoIngrediente() != null) {
            filtros.add(MovimentacaoSpecs.doTipoDeIngrediente(filtro.tipoIngrediente()));
        }
        if (filtro.tipoOperacao() != null) {
            filtros.add(MovimentacaoSpecs.daOperacao(filtro.tipoOperacao()));
        }
        if (preenchido(filtro.responsavel())) {
            filtros.add(MovimentacaoSpecs.responsavelContem(filtro.responsavel().strip()));
        }
        // O período é em dias do armazém: do começo do dia "de" até o fim do dia "ate".
        ZoneId zona = relogio.zona();
        if (filtro.de() != null) {
            filtros.add(MovimentacaoSpecs.aPartirDe(filtro.de().atStartOfDay(zona).toInstant()));
        }
        if (filtro.ate() != null) {
            filtros.add(MovimentacaoSpecs.antesDe(filtro.ate().plusDays(1).atStartOfDay(zona).toInstant()));
        }
        return filtros;
    }

    /** O id desempata, para que a ordem entre páginas seja sempre a mesma. */
    private static Sort ordem(String ordenacao) {
        if (!preenchido(ordenacao)) {
            return Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id"));
        }
        String[] partes = ordenacao.strip().split(",");
        String propriedade = CAMPOS_DE_ORDENACAO.get(partes[0].strip());
        Sort.Direction direcao = partes.length == 1 ? Sort.Direction.ASC : direcao(partes[1].strip());

        if (propriedade == null || direcao == null || partes.length > 2) {
            throw invalido("A ordenação '%s' é inválida. Use campo,direcao, com campo dataHora, quantidade ou "
                    .formatted(ordenacao) + "responsavel e direção asc ou desc.");
        }
        return Sort.by(new Sort.Order(direcao, propriedade), new Sort.Order(direcao, "id"));
    }

    private static Sort.Direction direcao(String texto) {
        return Sort.Direction.fromOptionalString(texto).orElse(null);
    }

    private static boolean preenchido(String texto) {
        return texto != null && !texto.isBlank();
    }

    private static RegraDeNegocioException invalido(String mensagem) {
        return new RegraDeNegocioException(HttpStatus.BAD_REQUEST, CodigoErro.DADOS_INVALIDOS, mensagem);
    }
}
