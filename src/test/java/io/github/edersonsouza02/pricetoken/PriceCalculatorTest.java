package io.github.edersonsouza02.pricetoken;

import io.github.edersonsouza02.pricetoken.catalog.PriceCatalog;
import io.github.edersonsouza02.pricetoken.catalog.PriceCatalogLoader;
import io.github.edersonsouza02.pricetoken.model.ComparisonResult;
import io.github.edersonsouza02.pricetoken.model.CostEstimate;
import io.github.edersonsouza02.pricetoken.model.OutputScenario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PriceCalculatorTest {

    private static final long FIXED_INPUT_TOKENS = 1000;

    private PriceCalculator calculator;

    @BeforeEach
    void setUp() {
        PriceCatalog catalog = new PriceCatalog(
                new PriceCatalogLoader(new DefaultResourceLoader()).load("classpath:test-prices.yaml")
        );
        calculator = new PriceCalculator(catalog, text -> FIXED_INPUT_TOKENS);
    }

    @Test
    void calculaCustoExatoParaTokensConhecidos() {
        CostEstimate cost = calculator.calculateCost("fake-provider", "fake-cheap", 1000, 500);

        // input: 1000 tokens * 0.001 / 1000 = 0.001 ; output: 500 * 0.002 / 1000 = 0.001
        assertThat(cost.inputCost()).isEqualByComparingTo("0.001");
        assertThat(cost.outputCost()).isEqualByComparingTo("0.001");
        assertThat(cost.totalCost()).isEqualByComparingTo("0.002");
    }

    @Test
    void lancaExcecaoParaModeloDesconhecido() {
        assertThatThrownBy(() -> calculator.calculateCost("fake-provider", "inexistente", 100, 100))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void compareIdentificaOModeloMaisBaratoEmCadaCenario() {
        ComparisonResult result = calculator.compare("qualquer prompt");

        assertThat(result.inputTokens()).isEqualTo(FIXED_INPUT_TOKENS);
        assertThat(result.byScenario()).containsKeys("pessimistic", "realistic", "verbose");

        result.cheapestByScenario().values().forEach(cheapest ->
                assertThat(cheapest.model()).isEqualTo("fake-cheap"));

        assertThat(result.cheapestOverall().model()).isEqualTo("fake-cheap");
        assertThat(result.primaryScenario()).isEqualTo("realistic");
    }

    @Test
    void compareRespeitaCenariosPersonalizados() {
        List<OutputScenario> scenarios = List.of(new OutputScenario("meu-cenario", 42));

        ComparisonResult result = calculator.compare("prompt", scenarios);

        assertThat(result.byScenario()).containsOnlyKeys("meu-cenario");
        assertThat(result.byScenario().get("meu-cenario"))
                .allMatch(estimate -> estimate.outputTokens() == 42);
    }

    @Test
    void listaDeCustosPorCenarioEstaOrdenadaDoMaisBaratoAoMaisCaro() {
        ComparisonResult result = calculator.compare("prompt");

        List<CostEstimate> realistic = result.byScenario().get("realistic");
        assertThat(realistic).isSortedAccordingTo((a, b) -> a.totalCost().compareTo(b.totalCost()));
    }

    @Test
    void multiplicadoresDeCenarioAfetamTokensDeSaida() {
        ComparisonResult result = calculator.compare("prompt");

        long pessimistic = result.byScenario().get("pessimistic").get(0).outputTokens();
        long realistic = result.byScenario().get("realistic").get(0).outputTokens();
        long verbose = result.byScenario().get("verbose").get(0).outputTokens();

        assertThat(pessimistic).isLessThan(realistic);
        assertThat(realistic).isLessThan(verbose);
    }

    @Test
    void cheapestAmongRestringeAosProvedoresPermitidos() {
        Optional<CostEstimate> result = calculator.cheapestAmong("prompt", Set.of("fake-provider"));

        assertThat(result).isPresent();
        assertThat(result.get().model()).isEqualTo("fake-cheap");
    }

    @Test
    void cheapestAmongRetornaVazioSeProvedorPermitidoNaoEstaNoCatalogo() {
        Optional<CostEstimate> result = calculator.cheapestAmong("prompt", Set.of("provedor-inexistente"));

        assertThat(result).isEmpty();
    }

    @Test
    void cheapestWithinBudgetRetornaOMaisBaratoSeCouberNoOrcamento() {
        Optional<CostEstimate> result = calculator.cheapestWithinBudget("prompt", new BigDecimal("1"));

        assertThat(result).isPresent();
        assertThat(result.get().model()).isEqualTo("fake-cheap");
    }

    @Test
    void cheapestWithinBudgetRetornaVazioSeNemOMaisBaratoCouber() {
        Optional<CostEstimate> result = calculator.cheapestWithinBudget("prompt", new BigDecimal("0.0000001"));

        assertThat(result).isEmpty();
    }

    @Test
    void cheapestWithinBudgetComAllowlistCombinaOsDoisFiltros() {
        Optional<CostEstimate> dentroDoOrcamento = calculator.cheapestWithinBudget(
                "prompt", Set.of("fake-provider"), new BigDecimal("1"));
        Optional<CostEstimate> forceOrcamentoEstourado = calculator.cheapestWithinBudget(
                "prompt", Set.of("fake-provider"), new BigDecimal("0.0000001"));

        assertThat(dentroDoOrcamento).isPresent();
        assertThat(forceOrcamentoEstourado).isEmpty();
    }
}
