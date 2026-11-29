package br.com.armazenagem.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.TipoOperacao;
import br.com.armazenagem.dto.FiltroMovimentacao;
import br.com.armazenagem.dto.MovimentacaoRequest;
import br.com.armazenagem.dto.MovimentacaoResponse;
import br.com.armazenagem.dto.PaginaResponse;
import br.com.armazenagem.service.HistoricoService;
import br.com.armazenagem.service.MovimentacaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Movimentações", description = "Entradas, saídas e histórico. O histórico não tem alteração nem exclusão.")
@RestController
@RequestMapping("/api/v1/movimentacoes")
public class MovimentacaoController {

    private final MovimentacaoService movimentacaoService;
    private final HistoricoService historicoService;

    public MovimentacaoController(MovimentacaoService movimentacaoService, HistoricoService historicoService) {
        this.movimentacaoService = movimentacaoService;
        this.historicoService = historicoService;
    }

    @Operation(summary = "Registra uma entrada ou saída",
            description = """
                    Altera o saldo do compartimento e grava o histórico na mesma transação.

                    Recusas por regra de armazenamento retornam 400 com um destes códigos: \
                    `TIPO_INCOMPATIVEL`, `TROCA_DE_TIPO_NO_MESMO_DIA`, `CAPACIDADE_EXCEDIDA`, \
                    `ESTOQUE_INSUFICIENTE`. Campos inválidos retornam 400 com `DADOS_INVALIDOS`.""")
    @RespostasDeErro.Requisicao
    @RespostasDeErro.NaoEncontrado
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MovimentacaoResponse registrar(@Valid @RequestBody MovimentacaoRequest request) {
        return movimentacaoService.registrar(request);
    }

    @Operation(summary = "Consulta o histórico",
            description = "Todos os filtros são opcionais e se combinam. Sem ordenação informada, "
                    + "vem da movimentação mais recente para a mais antiga.")
    @RespostasDeErro.Requisicao
    @GetMapping
    public PaginaResponse<MovimentacaoResponse> listar(
            @Parameter(description = "Código do compartimento", example = "C1")
            @RequestParam(required = false) String compartimento,

            @RequestParam(required = false) Long ingredienteId,

            @Parameter(description = "Tipo do ingrediente no momento da movimentação")
            @RequestParam(required = false) TipoIngrediente tipoIngrediente,

            @RequestParam(required = false) TipoOperacao tipoOperacao,

            @Parameter(description = "Trecho do nome do responsável, sem diferenciar maiúsculas")
            @RequestParam(required = false) String responsavel,

            @Parameter(description = "Primeiro dia do período, inclusive, no horário de São Paulo",
                    example = "2026-11-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,

            @Parameter(description = "Último dia do período, inclusive, no horário de São Paulo",
                    example = "2026-11-30")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,

            @Parameter(description = "Número da página, começando em zero")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Itens por página; o máximo é 100")
            @RequestParam(defaultValue = "" + HistoricoService.TAMANHO_PADRAO) int size,

            @Parameter(description = "Ordenação no formato campo,direcao. Campos: dataHora, quantidade, "
                    + "responsavel. Direção: asc ou desc.", example = "dataHora,desc")
            @RequestParam(required = false) String sort) {

        FiltroMovimentacao filtro = new FiltroMovimentacao(
                compartimento, ingredienteId, tipoIngrediente, tipoOperacao, responsavel, de, ate);
        return historicoService.listar(filtro, page, size, sort);
    }
}
