package io.github.edersonsouza.pricetoken.model;

/**
 * Estimativa de tokens de entrada de um prompt, calculada por aproximação
 * (não é a contagem exata de nenhum tokenizador específico de provedor).
 */
public record TokenEstimate(long inputTokens) {
}
