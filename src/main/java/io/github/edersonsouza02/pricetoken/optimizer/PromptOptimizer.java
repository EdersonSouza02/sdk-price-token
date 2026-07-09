package io.github.edersonsouza02.pricetoken.optimizer;

import io.github.edersonsouza02.pricetoken.model.PromptSuggestion;
import io.github.edersonsouza02.pricetoken.tokenizer.TokenCounter;

/**
 * Sugere uma versão mais enxuta de um prompt — que preserva a instrução, mas
 * gasta menos tokens (e, portanto, custa menos).
 *
 * <p>Assim como {@link TokenCounter}, é uma interface para permitir plugar
 * implementações mais sofisticadas. A implementação padrão
 * ({@link HeuristicPromptOptimizer}) é <b>determinística e offline</b>: aplica
 * regras de reescrita (remoção de gentilezas/enchimento, encurtamento de
 * conectores verbosos, normalização de espaços) sem enviar o prompt para
 * nenhuma IA — coerente com o escopo do SDK, que apenas calcula/compara custos.
 */
public interface PromptOptimizer {

    /**
     * Devolve uma sugestão de prompt mais barato. Se nada puder ser encurtado
     * com segurança, a sugestão tem o mesmo texto do original, {@code tokensSaved == 0}
     * e a lista de regras aplicadas vazia.
     *
     * @param prompt       o prompt original
     * @param tokenCounter contador usado para medir a economia (o mesmo do cálculo de custo)
     */
    PromptSuggestion suggest(String prompt, TokenCounter tokenCounter);
}
