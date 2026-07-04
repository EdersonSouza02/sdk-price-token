package io.github.edersonsouza02.pricetoken.model;

/**
 * Um cenário de tamanho de resposta (ex.: pessimista, realista, verboso),
 * usado porque o número de tokens de saída é desconhecido antes de executar o prompt.
 */
public record OutputScenario(String name, long outputTokens) {
}
