package io.github.edersonsouza02.pricetoken.tokenizer;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SimpleTokenCounterTest {

    private final SimpleTokenCounter counter = new SimpleTokenCounter();

    @Test
    void retornaZeroParaTextoNuloOuVazio() {
        assertThat(counter.countTokens(null)).isZero();
        assertThat(counter.countTokens("")).isZero();
        assertThat(counter.countTokens("   ")).isZero();
    }

    @Test
    void usaAproximacaoPorCaracteresQuandoMaiorQuePorPalavras() {
        // 40 caracteres, poucas palavras longas -> heurística de caracteres domina
        String text = "supercalifragilisticexpialidocious!!!!!";
        long tokens = counter.countTokens(text);

        assertThat(tokens).isEqualTo((long) Math.ceil(text.length() / 4.0));
    }

    @Test
    void usaAproximacaoPorPalavrasQuandoMaiorQuePorCaracteres() {
        // muitas palavras curtas -> heurística de palavras domina
        String text = "a a a a a a a a a a";
        long words = 10;
        long tokens = counter.countTokens(text);

        assertThat(tokens).isEqualTo((long) Math.ceil(words * 1.3));
    }

    @Test
    void resultadoCresceComOTamanhoDoTexto() {
        long curto = counter.countTokens("Analise este código.");
        long longo = counter.countTokens("Analise este código e encontre todos os bugs, "
                + "explique cada um em detalhes e sugira correções para cada caso.");

        assertThat(longo).isGreaterThan(curto);
    }
}
