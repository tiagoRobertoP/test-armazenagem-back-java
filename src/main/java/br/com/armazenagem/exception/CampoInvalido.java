package br.com.armazenagem.exception;

/** Um item da lista {@code campos} das respostas {@code DADOS_INVALIDOS}. */
public record CampoInvalido(String campo, String mensagem) {
}
