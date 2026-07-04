package io.github.edersonsouza02.pricetoken.catalog;

import io.github.edersonsouza02.pricetoken.model.ModelPrice;

import java.util.List;
import java.util.Optional;

/**
 * Catálogo em memória com os preços de todos os modelos conhecidos pelo SDK.
 */
public class PriceCatalog {

    private final List<ModelPrice> prices;

    public PriceCatalog(List<ModelPrice> prices) {
        if (prices == null || prices.isEmpty()) {
            throw new IllegalArgumentException("O catálogo de preços não pode ser vazio");
        }
        this.prices = List.copyOf(prices);
    }

    public List<ModelPrice> all() {
        return prices;
    }

    public Optional<ModelPrice> find(String provider, String model) {
        return prices.stream()
                .filter(p -> p.provider().equalsIgnoreCase(provider) && p.model().equalsIgnoreCase(model))
                .findFirst();
    }
}
