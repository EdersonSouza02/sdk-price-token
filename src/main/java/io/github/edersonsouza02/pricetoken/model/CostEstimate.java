package io.github.edersonsouza02.pricetoken.model;

import java.math.BigDecimal;

/**
 * Custo estimado de enviar um prompt para um modelo específico, em um cenário
 * de saída específico.
 */
public record CostEstimate(
        String provider,
        String model,
        String scenarioName,
        long inputTokens,
        long outputTokens,
        BigDecimal inputCost,
        BigDecimal outputCost,
        BigDecimal totalCost
) {
}
