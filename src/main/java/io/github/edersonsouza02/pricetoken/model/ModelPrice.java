package io.github.edersonsouza02.pricetoken.model;

import java.math.BigDecimal;

/**
 * Preço de um modelo específico de um provedor de IA, por 1.000 tokens.
 */
public record ModelPrice(
        String provider,
        String model,
        BigDecimal inputPricePer1k,
        BigDecimal outputPricePer1k
) {
}
