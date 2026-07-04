package io.github.edersonsouza02.pricetoken.catalog;

/**
 * Lançada quando o catálogo de preços não pode ser lido ou interpretado
 * (arquivo ausente, YAML malformado, etc.).
 */
public class PriceCatalogLoadException extends RuntimeException {

    public PriceCatalogLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
