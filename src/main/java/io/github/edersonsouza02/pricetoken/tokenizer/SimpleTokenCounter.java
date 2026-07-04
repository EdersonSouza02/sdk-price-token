package io.github.edersonsouza02.pricetoken.tokenizer;

/**
 * Aproximação genérica de contagem de tokens, sem dependência de nenhum
 * tokenizador específico de provedor.
 *
 * <p>Combina duas heurísticas e usa a maior delas, pois cada uma subestima
 * em casos diferentes (texto com pontuação densa vs. texto com palavras longas):
 * <ul>
 *   <li>~4 caracteres por token (regra prática usada por vários provedores);</li>
 *   <li>~1,3 tokens por palavra.</li>
 * </ul>
 *
 * <p>Erro esperado: 20–30% frente ao tokenizador real. Suficiente para
 * comparar ordens de grandeza de custo entre provedores, não para faturamento exato.
 */
public class SimpleTokenCounter implements TokenCounter {

    private static final double CHARS_PER_TOKEN = 4.0;
    private static final double TOKENS_PER_WORD = 1.3;

    @Override
    public long countTokens(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }

        long byChars = Math.round(Math.ceil(text.length() / CHARS_PER_TOKEN));

        long wordCount = text.trim().split("\\s+").length;
        long byWords = Math.round(Math.ceil(wordCount * TOKENS_PER_WORD));

        return Math.max(byChars, byWords);
    }
}
