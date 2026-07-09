package io.github.edersonsouza02.pricetoken.model;

import java.util.List;

/**
 * Sugestão de um prompt equivalente porém mais econômico em tokens.
 *
 * <p>Não altera a <i>intenção</i> do prompt — apenas remove enchimento
 * (gentilezas, redundâncias) e encurta construções verbosas, o que reduz o
 * número de tokens de entrada e, consequentemente, o custo.
 *
 * @param originalPrompt   prompt informado pelo chamador
 * @param suggestedPrompt  versão reescrita, mais enxuta (igual ao original se nada pôde ser cortado)
 * @param originalTokens   tokens estimados do prompt original
 * @param suggestedTokens  tokens estimados do prompt sugerido
 * @param tokensSaved      {@code originalTokens - suggestedTokens} (nunca negativo)
 * @param savingsRatio     fração de tokens economizada (0.0 a 1.0); 0 quando não há economia
 * @param appliedRules     descrição legível de cada regra que efetivamente alterou o texto
 */
public record PromptSuggestion(
        String originalPrompt,
        String suggestedPrompt,
        long originalTokens,
        long suggestedTokens,
        long tokensSaved,
        double savingsRatio,
        List<String> appliedRules
) {

    /**
     * {@code true} se o otimizador conseguiu economizar ao menos um token.
     */
    public boolean hasSavings() {
        return tokensSaved > 0;
    }
}
