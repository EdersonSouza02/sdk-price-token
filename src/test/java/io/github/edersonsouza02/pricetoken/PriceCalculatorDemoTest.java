package io.github.edersonsouza02.pricetoken;

import io.github.edersonsouza02.pricetoken.catalog.PriceCatalog;
import io.github.edersonsouza02.pricetoken.catalog.PriceCatalogLoader;
import io.github.edersonsouza02.pricetoken.model.ComparisonResult;
import io.github.edersonsouza02.pricetoken.model.CostEstimate;
import io.github.edersonsouza02.pricetoken.tokenizer.SimpleTokenCounter;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Não testa uma regra específica — serve como exemplo executável de uso real
 * do SDK com o catálogo padrão ({@code prices.yaml}), para inspecionar a
 * saída no console.
 */
class PriceCalculatorDemoTest {

    @Test
    void mostraComparacaoDeCustoParaUmPromptReal() {
        PriceCatalog catalog = new PriceCatalog(
                new PriceCatalogLoader(new DefaultResourceLoader()).load("classpath:prices.yaml")
        );
        PriceCalculator calculator = new PriceCalculator(catalog, new SimpleTokenCounter());

        String prompt = """
                Analise este código Java e encontre possíveis bugs de concorrência,
                explicando cada um e sugerindo uma correção.
                """;

        ComparisonResult result = calculator.compare(prompt);

        System.out.println("Tokens de entrada estimados: " + result.inputTokens());
        System.out.println();

        result.byScenario().forEach((scenario, estimates) -> {
            System.out.println("Cenário: " + scenario);
            for (CostEstimate estimate : estimates) {
                System.out.printf(
                        "  %-12s %-20s output=%-6d total=$%s%n",
                        estimate.provider(), estimate.model(), estimate.outputTokens(), estimate.totalCost()
                );
            }
            System.out.println();
        });

        System.out.println("Mais barato no cenário '" + result.primaryScenario() + "': "
                + result.cheapestOverall().provider() + "/" + result.cheapestOverall().model()
                + " ($" + result.cheapestOverall().totalCost() + ")");

        assertThat(result.cheapestOverall()).isNotNull();
    }
}
