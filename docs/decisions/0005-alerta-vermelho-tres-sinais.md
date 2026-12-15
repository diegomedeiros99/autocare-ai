# ADR 0005: Alerta vermelho com três sinais e sem geração de texto

**Status**: Aceito · **Data**: 2026-12-14 · **Origem**: emenda 1.1.0 da constituição (Princípio I),
spec 001 (FR-006, FR-010, FR-010a, FR-012, SC-001), research.md R5

## Contexto

A constituição v1.0.0 definia a criticidade só por dois sinais: a tag `critico` do registro
recuperado e `noul` >= 0,5. O primeiro `/speckit-analyze` da spec 001 mostrou um furo nessa
regra. Um sintoma de freio classificado como `freios` com confiança alta, mas com `noul` < 0,5 e
sem registro acima do limiar de similaridade, terminava sem alerta e sem encaminhamento à oficina.
Isso contraria o 2º item do Princípio I, segundo o qual freios, direção e superaquecimento são
críticos "no mínimo".

Havia também uma decisão separada sobre o que mostrar com o alerta. A FR-012 exige que nenhuma
sugestão de reparo caseiro apareça, seja qual for o texto gerado. Filtrar texto gerado não é
verificável por teste.

## Decisão

- **Três sinais, basta um:** a emenda 1.1.0 da constituição (2026-12-14, MINOR) define que o
  alerta vermelho dispara com qualquer um destes:
  1. `critico = true` no registro escolhido;
  2. `noul` de `bloqueio_oficina` >= 0,5, nunca o `confidence`;
  3. sistema classificado em `freios`, `direcao_suspensao` ou `arrefecimento` com
     confiança >= 0,6.
- **Onde vive a regra:** `ActionMap.alertaPorClassificacao` (sinais 2 e 3) e
  `ActionMap.alertaVermelho` (mais o sinal 1), em `domain/`, determinísticos e cobertos por testes
  de limite. O modelo generativo nunca decide a criticidade.
- **Exceção:** o fora de escopo com confiança >= 0,6 prevalece sobre os sinais e encerra a
  consulta antes (FR-005).
- **Sem geração com alerta:** com alerta vermelho, o Gemini Flash não é chamado. A tela mostra:
  - o texto fixo do app que encaminha à oficina;
  - a `orientacao` curada e as `causas` do registro escolhido, com selo e fonte.

  Sem registro (similaridade abaixo do mínimo), a tela mostra o encaminhamento e a mensagem de que
  não há informação na base. As 17 orientações atuais foram conferidas: todas encaminham à
  oficina.

## Consequências

- **Positivas:**
  - Nenhum caminho de freio, direção ou superaquecimento termina sem encaminhamento.
  - A garantia de "nenhum reparo caseiro" é verificável: com alerta, o fake do Gemini tem zero
    chamadas (SC-001).
  - O caso mais urgente fica mais rápido, com uma chamada de rede a menos.
- **Negativas:**
  - A pergunta específica do usuário não é respondida quando há alerta.
  - Perguntas de manutenção rotineira desses sistemas também disparam o alerta quando
    classificadas com confiança >= 0,6. Exemplo: "quando trocar o fluido de freio?". O custo
    disso é encaminhar a mais, aceito pela constituição.
- **Manutenção:** a qualidade das `orientacao` da base vira requisito de segurança. Todo registro
  novo de sistema crítico precisa de orientação que encaminhe à oficina.
