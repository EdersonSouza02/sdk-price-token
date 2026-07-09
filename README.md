# Price Token SDK

SDK Java para **Spring Boot** que estima o custo de enviar um prompt para
diferentes provedores de IA (Claude, GPT, Gemini, etc.), diz qual deles seria
mais barato e ainda **sugere um prompt equivalente que gasta menos tokens** —
tudo **antes** de você enviar a chamada de verdade.

> **Escopo atual (MVP):** o SDK só **calcula/compara custos** e sugere prompts
> mais enxutos por heurística. Ele não faz nenhuma chamada às APIs das IAs.
> Ver [Roadmap](#roadmap).

---

## Índice

- [Por que este SDK existe](#por-que-este-sdk-existe)
- [Como funciona](#como-funciona)
  - [1. Contagem de tokens](#1-contagem-de-tokens)
  - [2. Cenários de saída](#2-cenários-de-saída)
  - [3. Cálculo de custo](#3-cálculo-de-custo)
- [Instalação](#instalação)
- [Uso](#uso)
  - [Como Spring Boot Starter (recomendado)](#como-spring-boot-starter-recomendado)
  - [Sugerindo um prompt mais barato](#sugerindo-um-prompt-mais-barato)
  - [Escolhendo o provedor automaticamente (guardrails)](#escolhendo-o-provedor-automaticamente-guardrails)
  - [Uso standalone (sem Spring)](#uso-standalone-sem-spring)
- [Configuração](#configuração)
- [Mantendo os preços atualizados](#mantendo-os-preços-atualizados)
- [Arquitetura do projeto](#arquitetura-do-projeto)
- [Decisões de design e limitações conhecidas](#decisões-de-design-e-limitações-conhecidas)
- [Rodando localmente](#rodando-localmente)
- [Roadmap](#roadmap)

---

## Por que este SDK existe

Times que usam mais de um provedor de IA (Claude, GPT, Gemini...) costumam
escolher qual chamar de forma arbitrária, ou fixam um único provedor por
conveniência. Este SDK dá uma resposta objetiva, em código, para a pergunta:
**"para este prompt específico, qual provedor sai mais barato?"**

## Como funciona

O fluxo é sempre o mesmo:

```
prompt (String)
   │
   ▼
1. Conta tokens de entrada (aproximação)
   │
   ▼
2. Gera cenários de tokens de saída (pessimista / realista / verboso)
   │
   ▼
3. Calcula o custo em cada modelo do catálogo, para cada cenário
   │
   ▼
ComparisonResult → "modelo X é o mais barato no cenário realista"
```

### 1. Contagem de tokens

Não existe tokenizador universal — Claude, GPT e Gemini tokenizam texto de
formas diferentes. Implementar o tokenizador exato de cada provedor
significaria embutir (ou baixar) bibliotecas pesadas e específicas de cada um.

Para o MVP, o SDK usa uma **aproximação genérica** ([`SimpleTokenCounter`](src/main/java/io/github/edersonsouza02/pricetoken/tokenizer/SimpleTokenCounter.java)):

```
tokens = max( ceil(caracteres / 4), ceil(palavras * 1.3) )
```

Usamos o **maior** dos dois porque cada heurística falha em um cenário
diferente: texto com pontuação/símbolos densos penaliza a contagem por
caracteres; texto com poucas palavras longas penaliza a contagem por palavras.
Combinando as duas, o erro fica na faixa de **20–30%** frente ao tokenizador
real — impreciso para faturamento exato, mas suficiente para comparar ordens
de grandeza de custo entre provedores, que é o objetivo deste SDK.

A contagem é abstraída pela interface [`TokenCounter`](src/main/java/io/github/edersonsouza02/pricetoken/tokenizer/TokenCounter.java),
o que permite plugar um tokenizador oficial de cada provedor futuramente (ou
já hoje, no seu próprio projeto) sem alterar o restante do SDK — basta
registrar seu próprio bean `TokenCounter` (veja [Configuração](#configuração)).

### 2. Cenários de saída

O número de tokens da **resposta** só é conhecido depois que a IA responde —
mas o custo de output normalmente pesa mais que o de input. Em vez de
adivinhar um único valor (impreciso) ou exigir que o dev sempre informe um
valor exato (pouco prático), o SDK calcula **três cenários automaticamente**,
como múltiplos dos tokens de entrada:

| Cenário       | Multiplicador padrão | Ideia                              |
|---------------|----------------------|-------------------------------------|
| `pessimistic` | `0.5x`                | resposta mais curta que o prompt   |
| `realistic`   | `1.5x`                | resposta um pouco maior que o prompt |
| `verbose`     | `3.0x`                | resposta bem mais longa (explicações, código, etc.) |

O cenário `realistic` é o usado por padrão para decidir "qual é o mais
barato no geral" (`ComparisonResult.cheapestOverall()`), mas os três ficam
disponíveis para você mostrar ao usuário o intervalo de custo esperado.

Os multiplicadores e o cenário primário são configuráveis (veja
[Configuração](#configuração)). Se você já sabe, ou consegue estimar melhor,
quantos tokens a resposta deve ter, também é possível passar cenários
customizados diretamente:

```java
List<OutputScenario> scenarios = List.of(new OutputScenario("meu-cenario", 600));
ComparisonResult result = priceCalculator.compare(prompt, scenarios);
```

### 3. Cálculo de custo

```
custo = (tokens_entrada / 1000 * preço_entrada_por_1k)
      + (tokens_saída   / 1000 * preço_saída_por_1k)
```

Os preços são armazenados e calculados com `BigDecimal` (nunca `double`) —
custo é dinheiro, e ponto flutuante binário introduz erro de arredondamento
que se acumula em escala. A divisão usa `RoundingMode.HALF_UP` com 8 casas
decimais, precisão suficiente para valores de fração de centavo por token.

---

## Instalação

> Versão atual (`0.2.0-SNAPSHOT`) publicada no repositório de snapshots do
> Maven Central (Sonatype Central Portal). SNAPSHOT = build de piloto, pode
> mudar sem aviso; ainda não há release estável (`0.1.0`) — veja [Roadmap](#roadmap).
> Repositórios de snapshot não aparecem no buscador do Maven Central nem em
> `mavenCentral()` sozinho — é preciso declarar a URL abaixo explicitamente.

**Gradle (Kotlin DSL)**
```kotlin
repositories {
    mavenCentral()
    maven { url = uri("https://central.sonatype.com/repository/maven-snapshots/") }
}

dependencies {
    implementation("io.github.edersonsouza02:price-token-sdk:0.2.0-SNAPSHOT")
}
```

**Gradle (Groovy DSL)**
```groovy
repositories {
    mavenCentral()
    maven { url = 'https://central.sonatype.com/repository/maven-snapshots/' }
}

dependencies {
    implementation 'io.github.edersonsouza02:price-token-sdk:0.2.0-SNAPSHOT'
}
```

**Maven**
```xml
<repositories>
    <repository>
        <id>central-portal-snapshots</id>
        <url>https://central.sonatype.com/repository/maven-snapshots/</url>
        <releases><enabled>false</enabled></releases>
        <snapshots><enabled>true</enabled></snapshots>
    </repository>
</repositories>

<dependency>
    <groupId>io.github.edersonsouza02</groupId>
    <artifactId>price-token-sdk</artifactId>
    <version>0.2.0-SNAPSHOT</version>
</dependency>
```

## Uso

### Como Spring Boot Starter (recomendado)

O SDK é uma biblioteca de **auto-configuração**: basta ter a dependência no
classpath de um app Spring Boot para ganhar um bean `PriceCalculator` pronto,
sem escrever nenhuma configuração:

```java
@RestController
@RequiredArgsConstructor // ou construtor manual
class PromptController {

    private final PriceCalculator priceCalculator;

    @PostMapping("/compare")
    public ComparisonResult compare(@RequestBody String prompt) {
        return priceCalculator.compare(prompt);
    }
}
```

Exemplo de resposta (simplificado):

```json
{
  "inputTokens": 42,
  "primaryScenario": "realistic",
  "cheapestOverall": {
    "provider": "google",
    "model": "gemini-1.5-flash",
    "scenarioName": "realistic",
    "inputTokens": 42,
    "outputTokens": 63,
    "totalCost": 0.00002205
  }
}
```

### Sugerindo um prompt mais barato

Além de dizer *qual provedor* é mais barato, o SDK também sugere *como escrever
o prompt* para gastar menos tokens — mesma instrução, menos desperdício. Use
`analyze()` para receber, de uma vez, a comparação de custo **e** a sugestão:

```java
PromptCostAnalysis analysis = priceCalculator.analyze(
        "Por favor, gentilmente faça uma análise deste código e encontre bugs. Obrigado!");

analysis.suggestion().suggestedPrompt();   // "analise deste código e encontre bugs."
analysis.suggestion().tokensSaved();        // quantos tokens a menos
analysis.suggestion().appliedRules();       // o que foi cortado (para mostrar ao usuário)
analysis.costSavedOnCheapest();             // quanto se economiza no modelo mais barato
analysis.hasSavings();                       // false se não deu pra encurtar
```

Se você só quer a sugestão (sem a comparação de custo), use
`priceCalculator.suggestCheaperPrompt(prompt)`, que devolve o mesmo
`PromptSuggestion`.

**Como a reescrita funciona — e por que é offline.** Fiel ao escopo do SDK
(nunca chamar uma IA), o otimizador padrão
([`HeuristicPromptOptimizer`](src/main/java/io/github/edersonsouza02/pricetoken/optimizer/HeuristicPromptOptimizer.java))
é **determinístico**: aplica regras conservadoras de reescrita que reduzem
tokens sem mudar a intenção —

- remove gentilezas/enchimento ("por favor", "gentilmente", "obrigado", "please");
- remove molduras de pedido ("eu gostaria que você", "você poderia");
- encurta conectores verbosos ("com o objetivo de" → "para");
- troca perífrases por verbos diretos ("faça uma análise do" → "analise o");
- normaliza espaços e pontuação sobrando.

Ele **não** reescreve o prompt de forma "inteligente" (isso exigiria uma IA);
o objetivo é eliminar o desperdício óbvio de tokens que quase todo prompt tem.
A sugestão **nunca** fica maior que o original — se nenhuma regra se aplicar,
`hasSavings()` é `false` e o prompt volta intacto.

Assim como o `TokenCounter`, o otimizador é uma interface
([`PromptOptimizer`](src/main/java/io/github/edersonsouza02/pricetoken/optimizer/PromptOptimizer.java))
plugável: registre seu próprio bean `PromptOptimizer` (por exemplo, um que
chame um modelo barato para reescrever o prompt) para substituir a heurística
padrão — veja [Configuração](#configuração).

### Escolhendo o provedor automaticamente (guardrails)

Além de `compare()` (que devolve a comparação completa), o SDK tem métodos
prontos para as duas decisões mais comuns antes de chamar uma IA de verdade —
**sem precisar escrever esse filtro/comparação na sua aplicação**:

```java
// Só entre os provedores permitidos (allowlist de compliance/qualidade)
Optional<CostEstimate> cheapest = priceCalculator.cheapestAmong(
        prompt, Set.of("anthropic", "openai"));

// Qualquer provedor, mas só se couber num teto de orçamento
Optional<CostEstimate> withinBudget = priceCalculator.cheapestWithinBudget(
        prompt, new BigDecimal("0.01"));

// Os dois filtros combinados
Optional<CostEstimate> pick = priceCalculator.cheapestWithinBudget(
                prompt, Set.of("anthropic", "openai"), new BigDecimal("0.01"))
        .orElseThrow(() -> new IllegalStateException("Nenhum provedor permitido cabe no orçamento"));
```

Todos retornam `Optional.empty()` (em vez de lançar exceção) quando não há
candidato válido — nenhum provedor da allowlist está no catálogo, ou nem o
mais barato cabe no orçamento — para você decidir o que fazer (bloquear,
logar, cair para um fallback, etc.) sem `try/catch`.

### Uso standalone (sem Spring)

O core (`PriceCalculator`, `PriceCatalog`, `TokenCounter`) não depende de
nenhuma classe do Spring — apenas o módulo de `autoconfigure` depende. É
possível usar o SDK em qualquer aplicação Java puro:

```java
ResourceLoader resourceLoader = new DefaultResourceLoader();
PriceCatalogLoader loader = new PriceCatalogLoader(resourceLoader);
PriceCatalog catalog = new PriceCatalog(loader.load("classpath:prices.yaml"));

PriceCalculator calculator = new PriceCalculator(catalog, new SimpleTokenCounter());

ComparisonResult result = calculator.compare("Analise este código e encontre bugs");
System.out.println(result.cheapestOverall());
```

## Configuração

Todas as propriedades são opcionais — os defaults cobrem o uso comum.

```yaml
price-token:
  catalog-location: classpath:prices.yaml   # ou file:/etc/myapp/prices.yaml
  scenario:
    pessimistic-multiplier: 0.5
    realistic-multiplier: 1.5
    verbose-multiplier: 3.0
    primary-scenario: realistic
```

Qualquer bean da auto-configuração pode ser substituído — todos são
`@ConditionalOnMissingBean`. Por exemplo, para plugar seu próprio contador de
tokens (mais preciso que a aproximação padrão):

```java
@Bean
TokenCounter tokenCounter() {
    return new MeuTokenCounterPreciso();
}
```

## Mantendo os preços atualizados

Preços de IA mudam com frequência e o SDK **não** faz chamadas de rede para
buscar preços atualizados (decisão deliberada para o MVP — veja
[Decisões de design](#decisões-de-design-e-limitações-conhecidas)). O catálogo
vem de um arquivo YAML, carregado uma vez na inicialização.

**Arquivo padrão:** [`src/main/resources/prices.yaml`](src/main/resources/prices.yaml),
embutido no SDK como fallback. Os valores lá são **ilustrativos** e podem estar desatualizados.

**Como sobrescrever no seu projeto:**

1. Crie o seu próprio `prices.yaml` (mesmo schema do arquivo padrão, veja
   abaixo) e aponte para ele:
   ```yaml
   price-token:
     catalog-location: classpath:meu-prices.yaml
   ```
   ou, para um arquivo fora do classpath (ex.: atualizado por um job separado):
   ```yaml
   price-token:
     catalog-location: file:/etc/myapp/prices.yaml
   ```

2. Schema esperado:
   ```yaml
   version: "1.0"
   lastUpdated: "2026-07-04"
   providers:
     - name: anthropic
       models:
         - name: claude-opus-4-1
           inputPricePer1k: 0.015
           outputPricePer1k: 0.075
   ```

3. Automatize a atualização como preferir — por exemplo, um job de CI que
   roda periodicamente, busca os preços atuais nas páginas oficiais de cada
   provedor e commita o `prices.yaml` atualizado no seu repositório.

## Arquitetura do projeto

```
io.github.edersonsouza02.pricetoken
├── PriceCalculator          serviço principal (facade do SDK)
├── model/                   records imutáveis (ModelPrice, CostEstimate,
│                            ComparisonResult, OutputScenario, ScenarioConfig...)
├── catalog/                 carregamento e indexação do catálogo de preços
│   ├── PriceCatalog
│   ├── PriceCatalogLoader
│   └── PriceCatalogLoadException
├── tokenizer/                contagem de tokens
│   ├── TokenCounter          (interface, para plugar outras implementações)
│   └── SimpleTokenCounter    (aproximação padrão)
├── optimizer/                sugestão de prompt mais barato
│   ├── PromptOptimizer       (interface, plugável)
│   └── HeuristicPromptOptimizer  (regras determinísticas offline)
├── config/
│   └── PriceTokenProperties  (@ConfigurationProperties)
└── autoconfigure/
    └── PriceTokenAutoConfiguration  (registra os beans no Spring Boot)
```

Apenas o pacote `autoconfigure` (e `config`, por causa de `@ConfigurationProperties`)
depende de Spring. `PriceCalculator`, `catalog`, `tokenizer` e `optimizer` são
Java puro e podem ser reutilizados fora de um contexto Spring.

## Decisões de design e limitações conhecidas

Registrado aqui para não se perder no meio do código — cada escolha teve um
trade-off explícito:

- **`BigDecimal` em vez de `double`** para todo valor monetário. Ponto
  flutuante binário não representa exatamente frações decimais (`0.1 + 0.2 !=
  0.3`); em cálculo de custo isso é inaceitável mesmo em pequena escala.

- **Contagem de tokens por aproximação, não pelo tokenizador real de cada
  provedor.** Trade-off deliberado: precisão de ~20–30% em troca de zero
  dependências pesadas e específicas de cada IA. Suficiente para *comparar*
  provedores; **não** é fonte de verdade para faturamento. Ver `TokenCounter`
  para plugar uma implementação mais precisa quando isso importar.

- **Preços vêm de um YAML estático, sem chamada de rede.** Simplicidade e
  previsibilidade (sem latência extra, sem ponto de falha externo) em troca
  de exigir atualização manual/via CI. Ver [Mantendo os preços
  atualizados](#mantendo-os-preços-atualizados).

- **Tokens de saída são desconhecidos antes da execução**, por isso o SDK
  nunca dá "o" custo — ele dá uma faixa de cenários (pessimista/realista/verboso).
  Tratar isso como um único número seria enganoso.

- **O SDK não faz a chamada real à IA.** Escopo do MVP é só cálculo/comparação
  (ver [Roadmap](#roadmap)) — evita ter que gerenciar credenciais e SDKs de
  múltiplos provedores antes de validar que a parte de cálculo é útil.

- **Latência e qualidade de resposta não entram no cálculo.** O SDK responde
  "qual é mais barato", não "qual é melhor". Combinar isso em um único score
  exigiria dados de benchmark próprios ou históricos, que não existem neste
  estágio.

## Rodando localmente

Pré-requisito: JDK 25 (o wrapper do Gradle cuida do resto).

```bash
./gradlew build          # compila e roda os testes
./gradlew test            # só os testes
./gradlew publishToMavenLocal   # publica em ~/.m2 para testar em outro projeto
```

## Roadmap

- [ ] Tokenizadores precisos por provedor (plugáveis via `TokenCounter`)
- [x] Sugestão de prompt mais barato (heurística offline, plugável via `PromptOptimizer`)
- [ ] Otimizador de prompt baseado em IA (reescrita mais agressiva, opt-in)
- [ ] Execução real do prompt no provedor mais barato (não só cálculo)
- [ ] Métrica de latência histórica por provedor, combinada em um score
- [ ] Sincronização opcional de preços via API externa (com cache/fallback local)
- [x] Publicação como SNAPSHOT no Maven Central (piloto)
- [ ] Release estável (`0.1.0`, sem `-SNAPSHOT`) no Maven Central
