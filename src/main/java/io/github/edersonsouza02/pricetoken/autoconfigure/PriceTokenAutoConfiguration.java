package io.github.edersonsouza02.pricetoken.autoconfigure;

import io.github.edersonsouza02.pricetoken.PriceCalculator;
import io.github.edersonsouza02.pricetoken.catalog.PriceCatalog;
import io.github.edersonsouza02.pricetoken.catalog.PriceCatalogLoader;
import io.github.edersonsouza02.pricetoken.config.PriceTokenProperties;
import io.github.edersonsouza02.pricetoken.model.ScenarioConfig;
import io.github.edersonsouza02.pricetoken.optimizer.HeuristicPromptOptimizer;
import io.github.edersonsouza02.pricetoken.optimizer.PromptOptimizer;
import io.github.edersonsouza02.pricetoken.tokenizer.SimpleTokenCounter;
import io.github.edersonsouza02.pricetoken.tokenizer.TokenCounter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ResourceLoader;

/**
 * Auto-configuração do Price Token SDK: qualquer aplicação Spring Boot que
 * tenha esta dependência no classpath ganha automaticamente um bean
 * {@link PriceCalculator} pronto para uso, carregado a partir de
 * {@code prices.yaml} (ou do local configurado em {@code price-token.catalog-location}).
 *
 * <p>Qualquer bean aqui pode ser substituído pelo app consumidor declarando
 * o seu próprio (todos os {@code @Bean} são {@code @ConditionalOnMissingBean}).
 */
@AutoConfiguration
@EnableConfigurationProperties(PriceTokenProperties.class)
public class PriceTokenAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public PriceCatalogLoader priceCatalogLoader(ResourceLoader resourceLoader) {
        return new PriceCatalogLoader(resourceLoader);
    }

    @Bean
    @ConditionalOnMissingBean
    public PriceCatalog priceCatalog(PriceCatalogLoader loader, PriceTokenProperties properties) {
        return new PriceCatalog(loader.load(properties.catalogLocation()));
    }

    @Bean
    @ConditionalOnMissingBean
    public TokenCounter tokenCounter() {
        return new SimpleTokenCounter();
    }

    @Bean
    @ConditionalOnMissingBean
    public PromptOptimizer promptOptimizer() {
        return new HeuristicPromptOptimizer();
    }

    @Bean
    @ConditionalOnMissingBean
    public PriceCalculator priceCalculator(PriceCatalog catalog, TokenCounter tokenCounter,
                                           PromptOptimizer promptOptimizer, PriceTokenProperties properties) {
        PriceTokenProperties.Scenario scenario = properties.scenario();
        ScenarioConfig scenarioConfig = new ScenarioConfig(
                scenario.pessimisticMultiplier(),
                scenario.realisticMultiplier(),
                scenario.verboseMultiplier(),
                scenario.primaryScenario()
        );
        return new PriceCalculator(catalog, tokenCounter, scenarioConfig, promptOptimizer);
    }
}
