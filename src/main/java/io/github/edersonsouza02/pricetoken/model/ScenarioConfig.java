package io.github.edersonsouza02.pricetoken.model;

/**
 * Define como os cenários de saída padrão são gerados a partir dos tokens de
 * entrada, já que o tamanho da resposta é desconhecido antes da execução do prompt.
 *
 * @param pessimisticMultiplier multiplicador aplicado aos tokens de entrada para o cenário "pessimista" (resposta curta)
 * @param realisticMultiplier   multiplicador para o cenário "realista"
 * @param verboseMultiplier     multiplicador para o cenário "verboso" (resposta longa)
 * @param primaryScenario       nome do cenário usado para decidir o provedor mais barato "geral"
 */
public record ScenarioConfig(
        double pessimisticMultiplier,
        double realisticMultiplier,
        double verboseMultiplier,
        String primaryScenario
) {

    public static ScenarioConfig defaults() {
        return new ScenarioConfig(0.5, 1.5, 3.0, "realistic");
    }
}
