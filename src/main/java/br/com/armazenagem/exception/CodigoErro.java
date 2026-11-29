package br.com.armazenagem.exception;

/** Valor do campo {@code codigo} das respostas de erro, usado pelo front para identificar o caso. */
public enum CodigoErro {

    DADOS_INVALIDOS,
    NAO_ENCONTRADO,
    INGREDIENTE_DUPLICADO,
    INGREDIENTE_EM_USO,

    /** O compartimento tem saldo de outro tipo. */
    TIPO_INCOMPATIVEL,
    /** O compartimento está vazio, mas armazenou outro tipo hoje. */
    TROCA_DE_TIPO_NO_MESMO_DIA,
    /** A entrada é maior que o espaço livre. */
    CAPACIDADE_EXCEDIDA,
    /** A saída é maior que o saldo do ingrediente no compartimento. */
    ESTOQUE_INSUFICIENTE,

    /** Erro de protocolo HTTP sem código próprio (método não permitido, tipo de mídia etc.). */
    REQUISICAO_INVALIDA,
    ERRO_INTERNO
}
