package io.github.edersonsouza02.pricetoken.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades expostas para o app consumidor customizar o SDK via
 * {@code application.yml}/{@code application.properties}, prefixo {@code price-token}.
 *
 * <pre>{@code
 * price-token:
 *   catalog-location: file:/etc/myapp/prices.yaml
 *   scenario:
 *     pessimistic-multiplier: 0.5
 *     realistic-multiplier: 1.5
 *     verbose-multiplier: 3.0
 *     primary-scenario: realistic
 * }</pre>
 */
@ConfigurationProperties(prefix = "price-token")
public record PriceTokenProperties(String catalogLocation, Scenario scenario) {

    public PriceTokenProperties {
        if (catalogLocation == null || catalogLocation.isBlank()) {
            catalogLocation = "classpath:prices.yaml";
        }
        if (scenario == null) {
            scenario = Scenario.defaults();
        }
    }

    /**
     * Multiplicadores aplicados aos tokens de entrada para gerar os cenários
     * automáticos de saída, já que o tamanho da resposta é desconhecido
     * antes da execução do prompt.
     */
    public record Scenario(
            Double pessimisticMultiplier,
            Double realisticMultiplier,
            Double verboseMultiplier,
            String primaryScenario
    ) {

        public Scenario {
            if (pessimisticMultiplier == null) {
                pessimisticMultiplier = 0.5;
            }
            if (realisticMultiplier == null) {
                realisticMultiplier = 1.5;
            }
            if (verboseMultiplier == null) {
                verboseMultiplier = 3.0;
            }
            if (primaryScenario == null || primaryScenario.isBlank()) {
                primaryScenario = "realistic";
            }
        }

        static Scenario defaults() {
            return new Scenario(null, null, null, null);
        }
    }
}
