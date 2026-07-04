package io.github.edersonsouza02.pricetoken.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.github.edersonsouza02.pricetoken.model.ModelPrice;
import io.github.edersonsouza02.pricetoken.model.PriceCatalogDocument;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Lê o arquivo {@code prices.yaml} (ou outro local configurado) e converte
 * para a lista de {@link ModelPrice} usada pelo restante do SDK.
 */
public class PriceCatalogLoader {

    private final ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());
    private final ResourceLoader resourceLoader;

    public PriceCatalogLoader(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
    }

    /**
     * Carrega o catálogo a partir de um local aceito pelo Spring
     * ({@code classpath:prices.yaml}, {@code file:/etc/prices.yaml}, etc.).
     */
    public List<ModelPrice> load(String location) {
        Resource resource = resourceLoader.getResource(location);
        try (InputStream in = resource.getInputStream()) {
            PriceCatalogDocument document = yamlMapper.readValue(in, PriceCatalogDocument.class);
            return toModelPrices(document);
        } catch (IOException e) {
            throw new PriceCatalogLoadException("Falha ao carregar catálogo de preços de '" + location + "'", e);
        }
    }

    private List<ModelPrice> toModelPrices(PriceCatalogDocument document) {
        List<ModelPrice> prices = new ArrayList<>();
        for (PriceCatalogDocument.ProviderDocument provider : document.providers()) {
            for (PriceCatalogDocument.ModelDocument model : provider.models()) {
                prices.add(new ModelPrice(
                        provider.name(),
                        model.name(),
                        model.inputPricePer1k(),
                        model.outputPricePer1k()
                ));
            }
        }
        return List.copyOf(prices);
    }
}
