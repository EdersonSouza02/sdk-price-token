package io.github.edersonsouza02.pricetoken.tokenizer;

/**
 * Estima a quantidade de tokens de um texto. Não há tokenizador universal:
 * cada provedor de IA usa o seu. Implementações aqui são aproximações
 * genéricas — para precisão exata, use o tokenizador oficial do provedor.
 */
public interface TokenCounter {

    long countTokens(String text);
}
