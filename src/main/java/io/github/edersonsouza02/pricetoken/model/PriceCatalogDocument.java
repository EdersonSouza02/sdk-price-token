package io.github.edersonsouza02.pricetoken.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Estrutura bruta do arquivo {@code prices.yaml}, usada apenas para
 * desserialização via Jackson. É convertida para {@link ModelPrice} depois de carregada.
 */
public record PriceCatalogDocument(
        String version,
        String lastUpdated,
        List<ProviderDocument> providers
) {

    public record ProviderDocument(String name, List<ModelDocument> models) {
    }

    public record ModelDocument(String name, BigDecimal inputPricePer1k, BigDecimal outputPricePer1k) {
    }
}
