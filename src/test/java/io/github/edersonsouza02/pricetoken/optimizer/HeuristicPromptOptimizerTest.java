package io.github.edersonsouza02.pricetoken.optimizer;

import io.github.edersonsouza02.pricetoken.model.PromptSuggestion;
import io.github.edersonsouza02.pricetoken.tokenizer.SimpleTokenCounter;
import io.github.edersonsouza02.pricetoken.tokenizer.TokenCounter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HeuristicPromptOptimizerTest {

    private final HeuristicPromptOptimizer optimizer = new HeuristicPromptOptimizer();
    private final TokenCounter tokenCounter = new SimpleTokenCounter();

    @Test
    void removeGentilezasEEnchimento() {
        PromptSuggestion suggestion = optimizer.suggest(
                "Por favor, gentilmente analise este código e encontre bugs. Obrigado!", tokenCounter);

        assertThat(suggestion.suggestedPrompt())
                .doesNotContainIgnoringCase("por favor")
                .doesNotContainIgnoringCase("gentilmente")
                .doesNotContainIgnoringCase("obrigado")
                .containsIgnoringCase("analise este código");
        assertThat(suggestion.hasSavings()).isTrue();
        assertThat(suggestion.suggestedTokens()).isLessThan(suggestion.originalTokens());
        assertThat(suggestion.appliedRules()).isNotEmpty();
    }

    @Test
    void encurtaConectoresVerbosos() {
        PromptSuggestion suggestion = optimizer.suggest(
                "Leia o texto com o objetivo de extrair as datas.", tokenCounter);

        assertThat(suggestion.suggestedPrompt())
                .containsIgnoringCase("para extrair")
                .doesNotContainIgnoringCase("com o objetivo de");
    }

    @Test
    void trocaPerifrasePorVerboDireto() {
        PromptSuggestion suggestion = optimizer.suggest(
                "Faça uma análise do relatório trimestral.", tokenCounter);

        assertThat(suggestion.suggestedPrompt()).containsIgnoringCase("analise o relatório");
        assertThat(suggestion.suggestedPrompt()).doesNotContainIgnoringCase("faça uma análise");
    }

    @Test
    void naoDeixaEspacoAntesDePontuacaoAoRemoverPalavras() {
        PromptSuggestion suggestion = optimizer.suggest(
                "Analise isto, por favor, e responda.", tokenCounter);

        assertThat(suggestion.suggestedPrompt()).doesNotContain(" ,");
        assertThat(suggestion.suggestedPrompt()).doesNotContain("  ");
    }

    @Test
    void promptJaEnxutoNaoTemEconomia() {
        String prompt = "Liste os três maiores rios do Brasil.";
        PromptSuggestion suggestion = optimizer.suggest(prompt, tokenCounter);

        assertThat(suggestion.hasSavings()).isFalse();
        assertThat(suggestion.suggestedPrompt()).isEqualTo(prompt);
        assertThat(suggestion.tokensSaved()).isZero();
        assertThat(suggestion.appliedRules()).isEmpty();
    }

    @Test
    void naoQuebraComPromptNuloOuVazio() {
        assertThat(optimizer.suggest(null, tokenCounter).hasSavings()).isFalse();
        assertThat(optimizer.suggest("   ", tokenCounter).hasSavings()).isFalse();
    }

    @Test
    void nuncaSugerePromptComMaisTokensQueOOriginal() {
        String prompt = "Por favor, você poderia, com o objetivo de me ajudar, "
                + "gentilmente fazer uma análise deste texto? Muito obrigado!";
        PromptSuggestion suggestion = optimizer.suggest(prompt, tokenCounter);

        assertThat(suggestion.suggestedTokens()).isLessThanOrEqualTo(suggestion.originalTokens());
        assertThat(suggestion.savingsRatio()).isBetween(0.0, 1.0);
    }
}
