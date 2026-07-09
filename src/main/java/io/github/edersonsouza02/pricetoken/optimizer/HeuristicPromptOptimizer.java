package io.github.edersonsouza02.pricetoken.optimizer;

import io.github.edersonsouza02.pricetoken.model.PromptSuggestion;
import io.github.edersonsouza02.pricetoken.tokenizer.TokenCounter;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Otimizador de prompt determinístico e offline: aplica um conjunto fixo de
 * regras de reescrita que reduzem tokens sem mudar a instrução.
 *
 * <p>As regras são conservadoras de propósito — cortam apenas enchimento
 * ("por favor", "gentilmente", "eu gostaria que você"...) e encurtam
 * conectores verbosos ("com o objetivo de" → "para"), preservando os verbos e
 * termos que carregam a intenção. O objetivo não é reescrever o prompt de
 * forma inteligente (isso exigiria uma IA, fora do escopo do SDK), mas eliminar
 * o desperdício óbvio de tokens que praticamente todo prompt tem.
 *
 * <p>Como toda regra reduz ou mantém o tamanho do texto, a sugestão nunca fica
 * maior que o original. Se nenhuma regra se aplicar, a sugestão é o próprio
 * prompt original, sem economia.
 */
public class HeuristicPromptOptimizer implements PromptOptimizer {

    /** Uma regra de reescrita: um padrão a substituir e a descrição do que ela faz. */
    private record Rule(Pattern pattern, String replacement, String description) {

        Rule(String regex, String replacement, String description) {
            this(Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE), replacement, description);
        }
    }

    // \b não funciona bem com acentos em regex Java; usamos fronteiras baseadas em
    // (?<!\p{L}) / (?!\p{L}) para não cortar pedaços no meio de palavras.
    private static final String LB = "(?<!\\p{L})"; // antes: não precedido de letra
    private static final String RB = "(?!\\p{L})";  // depois: não seguido de letra

    private static final List<Rule> RULES = List.of(
            // 1. Gentilezas e enchimento puro (removidos por completo).
            new Rule(LB + "(?:por favor|por gentileza|gentilmente|por obs[eé]quio|se poss[ií]vel|quando puder|desde j[aá]|please|kindly)" + RB,
                    "", "Remove gentilezas/enchimento (\"por favor\", \"gentilmente\", \"please\"...)"),
            new Rule(LB + "(?:muito obrigad[oa]|obrigad[oa]|thank you|thanks)" + RB,
                    "", "Remove agradecimentos (não afetam a resposta da IA)"),

            // 2. Molduras de pedido verbosas (o verbo seguinte já expressa a instrução).
            new Rule(LB + "(?:eu )?(?:gostaria|queria) que voc[eê](?: pudesse)?" + RB,
                    "", "Remove moldura de pedido (\"eu gostaria que você\")"),
            new Rule(LB + "(?:voc[eê] )?poderia(?: por favor)?" + RB,
                    "", "Remove moldura de pedido (\"você poderia\")"),
            new Rule(LB + "seria poss[ií]vel" + RB,
                    "", "Remove moldura de pedido (\"seria possível\")"),

            // 3. Conectores verbosos → forma curta equivalente.
            new Rule(LB + "com (?:o objetivo|a finalidade|o intuito) de" + RB,
                    "para", "Encurta conector verboso → \"para\""),
            new Rule(LB + "(?:a fim de|no sentido de|de modo a|de forma a)" + RB,
                    "para", "Encurta conector verboso → \"para\""),
            new Rule(LB + "in order to" + RB,
                    "to", "Encurta conector verboso (\"in order to\" → \"to\")"),
            new Rule(LB + "due to the fact that" + RB,
                    "because", "Encurta conector verboso (\"due to the fact that\" → \"because\")"),

            // 4. Perífrases de verbo → verbo direto. A variante com artigo (do/da/dos/das)
            //    preserva o artigo (do→o, da→a...); a variante com "de"/sem preposição não.
            new Rule(LB + "fa[cç]a uma an[aá]lise d([oa]s?)" + RB,
                    "analise $1", "Troca perífrase por verbo direto (\"faça uma análise do\" → \"analise o\")"),
            new Rule(LB + "fa[cç]a uma an[aá]lise(?: de)?" + RB,
                    "analise", "Troca perífrase por verbo direto (\"faça uma análise de\" → \"analise\")"),
            new Rule(LB + "fa[cç]a um resumo d([oa]s?)" + RB,
                    "resuma $1", "Troca perífrase por verbo direto (\"faça um resumo do\" → \"resuma o\")"),
            new Rule(LB + "fa[cç]a um resumo(?: de)?" + RB,
                    "resuma", "Troca perífrase por verbo direto (\"faça um resumo de\" → \"resuma\")"),
            new Rule(LB + "fa[cç]a uma lista d([oa]s?)" + RB,
                    "liste $1", "Troca perífrase por verbo direto (\"faça uma lista dos\" → \"liste os\")"),
            new Rule(LB + "fa[cç]a uma lista(?: de)?" + RB,
                    "liste", "Troca perífrase por verbo direto (\"faça uma lista de\" → \"liste\")"),

            // 5. Intensificadores redundantes para uma instrução a uma IA.
            new Rule(LB + "(?:realmente|basicamente|simplesmente)" + RB,
                    "", "Remove intensificador redundante (\"realmente\", \"basicamente\"...)")
    );

    private static final Pattern MULTIPLE_SPACES = Pattern.compile("[^\\S\\n]{2,}");
    private static final Pattern SPACE_BEFORE_PUNCT = Pattern.compile("[^\\S\\n]+([,.;:!?])");
    private static final Pattern BLANK_LINES = Pattern.compile("\\n{3,}");
    // Pontuação órfã deixada pelas remoções: início de texto/linha começando com
    // pontuação, ou pontuações consecutivas ("bugs.!", "isto,,") — mantém a primeira.
    private static final Pattern LEADING_PUNCT = Pattern.compile("(?m)^[\\s,;:.!?]+");
    private static final Pattern REPEATED_PUNCT = Pattern.compile("([,.;:!?])(?:[^\\S\\n]*[,.;:!?])+");

    @Override
    public PromptSuggestion suggest(String prompt, TokenCounter tokenCounter) {
        long originalTokens = tokenCounter.countTokens(prompt);

        if (prompt == null || prompt.isBlank()) {
            return new PromptSuggestion(prompt, prompt, originalTokens, originalTokens, 0, 0.0, List.of());
        }

        String working = prompt;
        List<String> applied = new ArrayList<>();

        for (Rule rule : RULES) {
            String next = rule.pattern().matcher(working).replaceAll(rule.replacement());
            if (!next.equals(working)) {
                applied.add(rule.description());
                working = next;
            }
        }

        String suggested = tidyWhitespace(working);

        // Garante que nunca devolvemos algo maior; se as regras (por algum caso de
        // borda) não ajudaram, mantém o original.
        long suggestedTokens = tokenCounter.countTokens(suggested);
        if (suggested.isBlank() || suggestedTokens >= originalTokens) {
            return new PromptSuggestion(prompt, prompt, originalTokens, originalTokens, 0, 0.0, List.of());
        }

        long saved = originalTokens - suggestedTokens;
        double ratio = originalTokens == 0 ? 0.0 : (double) saved / originalTokens;
        return new PromptSuggestion(prompt, suggested, originalTokens, suggestedTokens, saved, ratio, List.copyOf(applied));
    }

    /** Limpa espaços, linhas em branco e pontuação órfã deixados pelas remoções. */
    private String tidyWhitespace(String text) {
        String result = SPACE_BEFORE_PUNCT.matcher(text).replaceAll("$1");
        result = REPEATED_PUNCT.matcher(result).replaceAll("$1");
        result = LEADING_PUNCT.matcher(result).replaceAll("");
        result = MULTIPLE_SPACES.matcher(result).replaceAll(" ");
        result = BLANK_LINES.matcher(result).replaceAll("\n\n");
        return result.strip();
    }
}
