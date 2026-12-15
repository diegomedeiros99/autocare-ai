# ADR 0003: Limiares calibrados com dados reais

**Status**: Aceito (limiar de similaridade pendente da medição da T005) · **Data**: 2026-12-14 ·
**Origem**: spec 001 (FR-005, FR-006, FR-007, FR-010a, FR-017, SC-007), research.md R3 e R4,
`notebooks/01_decisions.ipynb`, `docs/exemplos/decisions_referencia.md`

## Contexto

O Gemini Decisions devolve probabilidades. O app precisa de cortes fixos para decidir fora de
escopo, aviso amarelo e alerta vermelho. Os campos enganam: no `noul`, o `confidence` é
`max(noul, 1 − noul)` e não a probabilidade de "sim". A busca por cosseno sempre acha algum
registro "melhor", então sem um mínimo um sintoma sem relação com a base receberia um trecho
irrelevante.

Dados reais do notebook (5 consultas ao `gemini-decision-1`):

| Sintoma | sistema (confiança) | `noul` | `confidence` do noul |
|---------|---------------------|--------|----------------------|
| pedal do freio baixo e chiado metálico | freios (0,999) | 0,976 | 0,976 |
| quando devo trocar o óleo? | lubrificacao (0,999) | 0,124 | 0,876 |
| meu carro está fazendo um barulho estranho | fora_de_escopo (0,380) | 0,284 | 0,716 |
| receita de bolo de cenoura | fora_de_escopo (1,000) | 0,021 | 0,979 |
| ponteiro da temperatura subindo no trânsito | arrefecimento (0,995) | 0,721 | 0,721 |

## Decisão

- **Confiança do sistema, limite 0,6 (inclusivo):**
  - `fora_de_escopo` com confiança >= 0,6 encerra a consulta.
  - Confiança < 0,6, inclusive em `fora_de_escopo`, mostra o aviso amarelo e o fluxo continua.
  - Nos dados, os casos claros ficam acima de 0,99. O caso vago ("barulho estranho") ficou em
    0,38 como `fora_de_escopo`, e encerrar a consulta ali seria um erro: o usuário está falando
    do carro.
- **Bloqueio de oficina, `noul` >= 0,5 (inclusivo):** usar sempre o campo `noul`, nunca o
  `confidence`. Na pergunta sobre óleo, o `confidence` de 0,876 dispararia um alerta falso,
  enquanto o `noul` de 0,124 está correto. Os dois casos de risco real ficaram com `noul` de
  0,976 e 0,721.
- **Sistema crítico, 0,6:** o mesmo corte vale para o 3º sinal do alerta vermelho (ADR 0005).
- **Similaridade mínima, medida por script:** `scripts/calibrar_similaridade.py` roda sintomas de
  teste de dentro e de fora da base e imprime a similaridade do melhor registro de cada um. O
  limiar fica entre o pior caso de dentro e o melhor caso de fora. O valor e a justificativa vão
  para research.md R4 e para `LIMIAR_SIMILARIDADE` em `domain/`. Se as faixas se sobrepuserem, a
  decisão volta ao usuário.
- Todos os limiares são constantes nomeadas em `domain/`, cobertas por testes de limite.

## Consequências

- **Positivas:**
  - Cortes explicáveis e ligados a dados observados.
  - O erro mais perigoso (usar `confidence` como P(sim)) fica bloqueado por teste.
- **Negativas:**
  - 5 amostras são pouco, e os limiares de 0,6 e 0,5 devem ser revistos com mais consultas
    reais.
  - O limiar de similaridade depende do modelo de embedding: trocar de modelo exige revetorizar a
    base e recalibrar.
- **Pendência:** o valor de `LIMIAR_SIMILARIDADE` será registrado quando a T005 rodar.
