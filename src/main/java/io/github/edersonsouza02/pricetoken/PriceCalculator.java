package io.github.edersonsouza02.pricetoken;

import io.github.edersonsouza02.pricetoken.catalog.PriceCatalog;
import io.github.edersonsouza02.pricetoken.model.ComparisonResult;
import io.github.edersonsouza02.pricetoken.model.CostEstimate;
import io.github.edersonsouza02.pricetoken.model.ModelPrice;
import io.github.edersonsouza02.pricetoken.model.OutputScenario;
import io.github.edersonsouza02.pricetoken.model.PromptCostAnalysis;
import io.github.edersonsouza02.pricetoken.model.PromptSuggestion;
import io.github.edersonsouza02.pricetoken.model.ScenarioConfig;
import io.github.edersonsouza02.pricetoken.model.TokenEstimate;
import io.github.edersonsouza02.pricetoken.optimizer.HeuristicPromptOptimizer;
import io.github.edersonsouza02.pricetoken.optimizer.PromptOptimizer;
import io.github.edersonsouza02.pricetoken.tokenizer.TokenCounter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Serviço principal do SDK: estima tokens de um prompt e compara o custo de
 * enviá-lo para cada modelo do catálogo, em diferentes cenários de tamanho de resposta.
 *
 * <p>Este SDK apenas calcula e compara custos — ele não envia o prompt para
 * nenhuma IA.
 */
public class PriceCalculator {

    private static final int COST_SCALE = 8;

    private final PriceCatalog catalog;
    private final TokenCounter tokenCounter;
    private final ScenarioConfig scenarioConfig;
    private final PromptOptimizer promptOptimizer;

    public PriceCalculator(PriceCatalog catalog, TokenCounter tokenCounter) {
        this(catalog, tokenCounter, ScenarioConfig.defaults());
    }

    public PriceCalculator(PriceCatalog catalog, TokenCounter tokenCounter, ScenarioConfig scenarioConfig) {
        this(catalog, tokenCounter, scenarioConfig, new HeuristicPromptOptimizer());
    }

    public PriceCalculator(PriceCatalog catalog, TokenCounter tokenCounter, ScenarioConfig scenarioConfig,
                           PromptOptimizer promptOptimizer) {
        this.catalog = catalog;
        this.tokenCounter = tokenCounter;
        this.scenarioConfig = scenarioConfig;
        this.promptOptimizer = promptOptimizer;
    }

    /**
     * Estima os tokens de entrada de um prompt (aproximação, não exata).
     */
    public TokenEstimate estimateTokens(String prompt) {
        return new TokenEstimate(tokenCounter.countTokens(prompt));
    }

    /**
     * Compara o custo do prompt em todos os modelos do catálogo, usando os
     * três cenários automáticos de saída (pessimista/realista/verboso).
     */
    public ComparisonResult compare(String prompt) {
        long inputTokens = tokenCounter.countTokens(prompt);
        return compare(inputTokens, defaultScenarios(inputTokens));
    }

    /**
     * Compara o custo do prompt usando cenários de saída informados pelo
     * chamador (quando ele já sabe, aproximadamente, quantos tokens a resposta deve ter).
     */
    public ComparisonResult compare(String prompt, List<OutputScenario> scenarios) {
        long inputTokens = tokenCounter.countTokens(prompt);
        return compare(inputTokens, scenarios);
    }

    /**
     * Sugere uma versão mais enxuta do prompt — mesma instrução, menos tokens
     * (e, portanto, mais barata). A reescrita é <b>determinística e offline</b>
     * (nenhuma chamada a IA): remove gentilezas/enchimento e encurta construções
     * verbosas. Se nada puder ser cortado com segurança, devolve o próprio
     * prompt sem economia (veja {@link PromptSuggestion#hasSavings()}).
     */
    public PromptSuggestion suggestCheaperPrompt(String prompt) {
        return promptOptimizer.suggest(prompt, tokenCounter);
    }

    /**
     * Faz as duas coisas de uma vez: compara o custo do prompt entre os modelos
     * do catálogo <b>e</b> sugere um prompt equivalente mais barato, já com a
     * comparação de custo da versão sugerida e quanto se economiza no modelo
     * mais barato.
     *
     * <p>É o ponto de entrada recomendado quando você quer, na mesma resposta,
     * mostrar ao usuário "quanto custa" e "como custar menos".
     */
    public PromptCostAnalysis analyze(String prompt) {
        ComparisonResult original = compare(prompt);
        PromptSuggestion suggestion = promptOptimizer.suggest(prompt, tokenCounter);

        if (!suggestion.hasSavings()) {
            return new PromptCostAnalysis(original, suggestion, original, BigDecimal.ZERO);
        }

        ComparisonResult optimized = compare(suggestion.suggestedPrompt());
        BigDecimal saved = original.cheapestOverall().totalCost()
                .subtract(optimized.cheapestOverall().totalCost())
                .max(BigDecimal.ZERO);
        return new PromptCostAnalysis(original, suggestion, optimized, saved);
    }

    /**
     * Calcula o custo de um modelo específico do catálogo para uma
     * quantidade exata de tokens de entrada/saída (quando já se conhece os dois valores).
     */
    public CostEstimate calculateCost(String provider, String model, long inputTokens, long outputTokens) {
        ModelPrice price = catalog.find(provider, model)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Modelo não encontrado no catálogo: " + provider + "/" + model));
        return calculateCost(price, inputTokens, new OutputScenario("custom", outputTokens));
    }

    /**
     * Modelo mais barato do catálogo, restrito a um conjunto de provedores
     * permitidos (ex.: allowlist de compliance/qualidade), no cenário
     * primário configurado. Vazio se nenhum provedor permitido estiver no catálogo.
     */
    public Optional<CostEstimate> cheapestAmong(String prompt, Set<String> allowedProviders) {
        ComparisonResult result = compare(prompt);
        List<CostEstimate> ranked = result.byScenario().get(result.primaryScenario());
        return ranked.stream()
                .filter(estimate -> allowedProviders.contains(estimate.provider()))
                .findFirst();
    }

    /**
     * Modelo mais barato do catálogo (qualquer provedor) no cenário primário
     * configurado, desde que o custo total não ultrapasse {@code maxTotalCost}.
     * Vazio se nem o mais barato couber no orçamento.
     */
    public Optional<CostEstimate> cheapestWithinBudget(String prompt, BigDecimal maxTotalCost) {
        ComparisonResult result = compare(prompt);
        CostEstimate cheapest = result.cheapestOverall();
        return cheapest.totalCost().compareTo(maxTotalCost) <= 0 ? Optional.of(cheapest) : Optional.empty();
    }

    /**
     * Combina {@link #cheapestAmong(String, Set)} e um teto de orçamento:
     * modelo mais barato dentre os provedores permitidos, desde que caiba em
     * {@code maxTotalCost}. Vazio se nenhum provedor permitido estiver no
     * catálogo, ou se nem o mais barato deles couber no orçamento.
     */
    public Optional<CostEstimate> cheapestWithinBudget(String prompt, Set<String> allowedProviders, BigDecimal maxTotalCost) {
        return cheapestAmong(prompt, allowedProviders)
                .filter(estimate -> estimate.totalCost().compareTo(maxTotalCost) <= 0);
    }

    private ComparisonResult compare(long inputTokens, List<OutputScenario> scenarios) {
        Map<String, List<CostEstimate>> byScenario = new LinkedHashMap<>();
        Map<String, CostEstimate> cheapestByScenario = new LinkedHashMap<>();

        for (OutputScenario scenario : scenarios) {
            List<CostEstimate> estimates = catalog.all().stream()
                    .map(price -> calculateCost(price, inputTokens, scenario))
                    .sorted(Comparator.comparing(CostEstimate::totalCost))
                    .toList();
            byScenario.put(scenario.name(), estimates);
            cheapestByScenario.put(scenario.name(), estimates.get(0));
        }

        String primary = scenarioConfig.primaryScenario();
        CostEstimate cheapestOverall = cheapestByScenario.containsKey(primary)
                ? cheapestByScenario.get(primary)
                : cheapestByScenario.values().iterator().next();

        return new ComparisonResult(inputTokens, byScenario, cheapestByScenario, primary, cheapestOverall);
    }

    private CostEstimate calculateCost(ModelPrice price, long inputTokens, OutputScenario scenario) {
        BigDecimal inputCost = price.inputPricePer1k()
                .multiply(BigDecimal.valueOf(inputTokens))
                .divide(BigDecimal.valueOf(1000), COST_SCALE, RoundingMode.HALF_UP);
        BigDecimal outputCost = price.outputPricePer1k()
                .multiply(BigDecimal.valueOf(scenario.outputTokens()))
                .divide(BigDecimal.valueOf(1000), COST_SCALE, RoundingMode.HALF_UP);

        return new CostEstimate(
                price.provider(),
                price.model(),
                scenario.name(),
                inputTokens,
                scenario.outputTokens(),
                inputCost,
                outputCost,
                inputCost.add(outputCost)
        );
    }

    private List<OutputScenario> defaultScenarios(long inputTokens) {
        return List.of(
                new OutputScenario("pessimistic", scaled(inputTokens, scenarioConfig.pessimisticMultiplier())),
                new OutputScenario("realistic", scaled(inputTokens, scenarioConfig.realisticMultiplier())),
                new OutputScenario("verbose", scaled(inputTokens, scenarioConfig.verboseMultiplier()))
        );
    }

    private long scaled(long inputTokens, double multiplier) {
        return Math.max(1, Math.round(inputTokens * multiplier));
    }
}
