package io.github.edersonsouza02.pricetoken.catalog;

import io.github.edersonsouza02.pricetoken.model.ModelPrice;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PriceCatalogLoaderTest {

    private final PriceCatalogLoader loader = new PriceCatalogLoader(new DefaultResourceLoader());

    @Test
    void carregaTodosOsModelosDoYaml() {
        List<ModelPrice> prices = loader.load("classpath:test-prices.yaml");

        assertThat(prices).containsExactlyInAnyOrder(
                new ModelPrice("fake-provider", "fake-cheap", new BigDecimal("0.001"), new BigDecimal("0.002")),
                new ModelPrice("fake-provider", "fake-expensive", new BigDecimal("0.01"), new BigDecimal("0.02"))
        );
    }

    @Test
    void lancaExcecaoQuandoArquivoNaoExiste() {
        assertThatThrownBy(() -> loader.load("classpath:nao-existe.yaml"))
                .isInstanceOf(PriceCatalogLoadException.class);
    }

    @Test
    void catalogoIndexaPorProviderEModel() {
        PriceCatalog catalog = new PriceCatalog(loader.load("classpath:test-prices.yaml"));

        assertThat(catalog.find("fake-provider", "fake-cheap")).isPresent();
        assertThat(catalog.find("fake-provider", "inexistente")).isEmpty();
    }
}
