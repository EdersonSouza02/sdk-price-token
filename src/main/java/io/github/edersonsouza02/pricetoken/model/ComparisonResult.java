package io.github.edersonsouza02.pricetoken.model;

import java.util.List;
import java.util.Map;

/**
 * Resultado da comparação de custo de um prompt entre todos os modelos do
 * catálogo, agrupado por cenário de saída (pessimista/realista/verboso).
 *
 * @param inputTokens      tokens de entrada estimados para o prompt
 * @param byScenario       nome do cenário -> lista de custos, ordenada do mais barato ao mais caro
 * @param cheapestByScenario nome do cenário -> modelo mais barato naquele cenário
 * @param primaryScenario  nome do cenário usado para decidir o {@link #cheapestOverall()}
 * @param cheapestOverall  modelo mais barato no cenário primário
 */
public record ComparisonResult(
        long inputTokens,
        Map<String, List<CostEstimate>> byScenario,
        Map<String, CostEstimate> cheapestByScenario,
        String primaryScenario,
        CostEstimate cheapestOverall
) {
}
