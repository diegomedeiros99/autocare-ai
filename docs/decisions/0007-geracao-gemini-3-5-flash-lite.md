# ADR 0007: Geração de texto com o Gemini 3.5 Flash-Lite

**Status**: Aceito (substitui o modelo de geração das ADR 0001 e research.md R1) · **Data**:
2026-12-15 · **Origem**: teste no emulador da spec 001 (logcat da etapa GERACAO), research.md R1,
documentação oficial da Gemini API consultada via Context7

## Contexto

A geração da resposta ancorada usava o `gemini-3.8-flash`. No teste no emulador, todas as consultas
sem alerta vermelho falharam na etapa GERACAO. O Decisions e o embedding funcionaram. O logcat
mostrou três causas:

- HTTP 503 `UNAVAILABLE`: "This model is currently experiencing high demand";
- timeouts de cerca de 10 s, porque o `readTimeout` padrão do OkHttp cortava antes do
  `callTimeout` de 20 s;
- HTTP 429 de cota diária: o plano gratuito do `gemini-3.8-flash` permite 20 requisições por dia.

A tarefa de geração é curta: até 4 frases a partir de um único trecho da base, sem raciocínio
profundo. Na conta do usuário, o Gemini 3.5 Flash-Lite tem 15 RPM e 500 RPD.

## Decisão

- **Modelo:** `gemini-3.5-flash-lite` (ID confirmado na página oficial do modelo, versão estável,
  GA em 21/07/2026), na constante `MODELO_GERACAO` de `data/GeminiClientHttp.kt`.
- **Pensamento:** mantém `thinkingLevel: "low"`, aceito pelo modelo (o padrão dele é `minimal`).
- **Troca direta, sem fallback** entre modelos. O `gemini-3.1-flash-lite` era a alternativa caso o
  3.5 não estivesse disponível, e não foi preciso usá-lo.
- **Rede, no mesmo ajuste** (`data/GeminiHttp.kt`, vale para as três APIs):
  - prazo de 15 s por tentativa, tanto no `callTimeout` quanto no `readTimeout`;
  - no máximo 3 novas tentativas, só para HTTP 503, HTTP 429 de limite por minuto e timeout;
  - timeout repetido no máximo 1 vez, porque a tentativa abortada pode consumir cota;
  - 429 de cota diária falha na hora e a tela informa o limite diário;
  - outros 4xx e 5xx falham na hora.
- O prompt, o marcador `SEM_INFORMACAO` e a regra de não gerar texto com alerta vermelho (R5) não
  mudam.

## Consequências

- **Positivas:**
  - Cota diária 25 vezes maior e menor latência esperada (SC-004).
  - Menor custo por consulta.
  - O 429 de cota diária deixa de gastar requisições com novas tentativas.
- **Negativas:**
  - O Flash-Lite é menos capaz que o Flash. Isso pesa pouco numa resposta curta e restrita ao
    trecho, mas a fidelidade ao trecho e o uso de `SEM_INFORMACAO` precisam ser conferidos nos
    casos manuais do quickstart.
  - Sem fallback, uma indisponibilidade do Flash-Lite ainda vira erro na tela; as consultas com
    alerta vermelho continuam funcionando, porque não chamam a geração.
