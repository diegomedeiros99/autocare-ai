# ADR 0001: Fluxo híbrido: Gemini Decisions na triagem, RAG e Gemini Flash na resposta

**Status**: Aceito · **Data**: 2026-12-14 · **Origem**: spec 001 (FR-004 a FR-017),
research.md R1 a R3 e R10, constituição v1.1.0 (Princípios I e III)

## Contexto

O app precisa decidir rápido e de forma verificável se um sintoma é do domínio, qual sistema
envolve, qual a urgência e se exige oficina. Também precisa explicar o sintoma ao usuário com base
num conteúdo técnico confiável. Um único modelo generativo faria as duas coisas, mas a decisão
de segurança ficaria dependente de texto livre, que não é determinístico nem testável. A
constituição proíbe que o modelo generativo decida a criticidade (Princípio I) e exige geração
ancorada na base (Princípio III).

## Decisão

Separar o fluxo em duas etapas:

- **System One, a triagem:** uma única chamada ao Gemini Decisions (`gemini-decision-1`) com três
  perguntas:
  - `sistema` (choice);
  - `urgencia` (score);
  - `bloqueio_oficina` (noul).

  A resposta traz probabilidades, não texto (`total_output_tokens = 0`). Regras determinísticas
  em `domain/` (`ActionMap`) transformam essas probabilidades em fora de escopo, alerta vermelho
  e aviso amarelo.
- **System Two, a resposta:** RAG.
  1. O sintoma é vetorizado com o `gemini-embedding-2`.
  2. O Retriever busca por cosseno na base técnica local e troca o registro pela variante mais
     específica do grupo.
  3. O `gemini-3.5-flash-lite` (ADR 0007; antes `gemini-3.8-flash`) responde só com base no
     trecho recuperado. Se a resposta não estiver no trecho, o modelo devolve o marcador
     `SEM_INFORMACAO`.
- A classe de domínio `Triagem` orquestra a ordem das etapas. Os três clientes ficam atrás de
  interfaces, com fakes nos testes.

## Consequências

- **Positivas:**
  - Decisões de segurança e de escopo determinísticas e testáveis na JVM.
  - Fora de escopo encerra a consulta depois de uma só chamada (SC-003).
  - A geração fica restrita ao trecho, com selo de camada e fonte.
- **Negativas:**
  - Até três chamadas de rede em sequência, num limite total de 10 s (SC-004).
  - Dependência de três APIs do Gemini, sendo o Decisions `v1beta`.
  - As perguntas do Decisions precisam ficar sincronizadas com as chaves de `sistema` da base.
- **Neutras:** com alerta vermelho, a etapa de geração é pulada (ver ADR 0005).
