package io.github.edersonsouza02.pricetoken.model;

import java.math.BigDecimal;

/**
 * Resultado de {@code PriceCalculator.analyze(prompt)}: além de comparar o
 * custo do prompt entre os modelos do catálogo, entrega uma sugestão de prompt
 * mais barato e quanto ela economizaria.
 *
 * @param original            comparação de custo do prompt original
 * @param suggestion          prompt sugerido (mais enxuto) e sua economia em tokens
 * @param optimized           comparação de custo do prompt sugerido; igual a {@code original}
 *                            quando não há economia (o SDK não reaproveita o cálculo à toa,
 *                            apenas reutiliza a mesma referência)
 * @param costSavedOnCheapest quanto se economiza no modelo mais barato ao usar o prompt
 *                            sugerido em vez do original ({@code >= 0}); zero quando não há economia
 */
public record PromptCostAnalysis(
        ComparisonResult original,
        PromptSuggestion suggestion,
        ComparisonResult optimized,
        BigDecimal costSavedOnCheapest
) {

    /**
     * {@code true} se o prompt sugerido é mais barato que o original.
     */
    public boolean hasSavings() {
        return suggestion.hasSavings() && costSavedOnCheapest.signum() > 0;
    }
}
