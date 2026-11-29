package br.com.armazenagem.exception;

/** Valor do campo {@code codigo} das respostas de erro, usado pelo front para identificar o caso. */
public enum CodigoErro {

    DADOS_INVALIDOS,
    NAO_ENCONTRADO,
    INGREDIENTE_DUPLICADO,
    INGREDIENTE_EM_USO,

    /** Erro de protocolo HTTP sem código próprio (método não permitido, tipo de mídia etc.). */
    REQUISICAO_INVALIDA,
    ERRO_INTERNO
}
