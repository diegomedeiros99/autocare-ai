# Gemini Decisions API — referência (modelo `gemini-decision-1`)

> **Fontes:**
> 1. Documentação oficial "Create decision" do Google AI Studio,
>    <https://aistudio.google.com/api-reference/decisions/create-decision>,
>    obtida via MCP Context7 (biblioteca `/llmstxt/aistudio_google_llms_txt`) em 2026-12-14.
>    Usada para endpoint, headers e corpo da requisição.
> 2. Resposta real registrada em `notebooks/01_decisions.ipynb` (caso
>    "pedal do freio baixo e chiado metálico"), salva em
>    [`decisions_resposta.json`](decisions_resposta.json). Usada para o formato da resposta.
>
> Nenhuma chamada à API foi feita para produzir este documento.

## Endpoint

```
POST https://generativelanguage.googleapis.com/v1beta/decisions
```

A API está na versão `v1beta`. Nos SDKs oficiais (Python, JS, Java, Go) o cliente precisa ser
configurado com `apiVersion = "v1beta"` e a chamada é `client.decisions.create(...)`.

## Headers

| Header           | Valor                | Observação                                      |
|------------------|----------------------|-------------------------------------------------|
| `x-goog-api-key` | chave da Gemini API  | No app: só via `BuildConfig.GEMINI_API_KEY`.    |
| `Content-Type`   | `application/json`   |                                                 |

## Corpo da requisição

| Campo       | Tipo   | Obrigatório | Descrição                                              |
|-------------|--------|-------------|--------------------------------------------------------|
| `model`     | string | sim         | Modelo de decisão, ex.: `gemini-decision-1`.           |
| `input`     | string | sim         | Texto a ser analisado.                                 |
| `questions` | object | sim         | Mapa `id_da_pergunta → definição da pergunta`.         |

Cada pergunta em `questions`:

| Campo          | Tipo            | Obrigatório   | Descrição                                                                 |
|----------------|-----------------|---------------|---------------------------------------------------------------------------|
| `type`         | string          | sim           | `"noul"`, `"choice"` ou `"score"`.                                        |
| `instructions` | string          | sim           | Instrução de como responder à pergunta.                                   |
| `criteria`     | object ou array | conforme tipo | `choice`: mapa `id_da_opcao → descrição`. `score`: lista ordenada de níveis (do menor para o maior). `noul`: não usa. |

### Exemplo (perguntas do projeto, como em `notebooks/01_decisions.ipynb`)

```json
{
  "model": "gemini-decision-1",
  "input": "pedal do freio baixo e chiado metálico",
  "questions": {
    "sistema": {
      "type": "choice",
      "instructions": "Qual sistema do veículo o sintoma descreve?",
      "criteria": {
        "freios": "pastilhas, discos, pedal, fluido de freio",
        "arrefecimento": "temperatura, radiador, ventoinha, líquido de arrefecimento",
        "lubrificacao": "óleo do motor, pressão de óleo, vazamento de óleo",
        "motor_ignicao": "partida, falhas, engasgos, luz da injeção, marcha lenta",
        "direcao_suspensao": "direção, amortecedores, batidas em buracos, carro puxando",
        "eletrica_bateria": "bateria, alternador, faróis, fusíveis",
        "fora_de_escopo": "texto que não é sobre manutenção de veículos"
      }
    },
    "urgencia": {
      "type": "score",
      "instructions": "Quão urgente é procurar atendimento?",
      "criteria": ["Baixa", "Média", "Alta", "Crítica"]
    },
    "bloqueio_oficina": {
      "type": "noul",
      "instructions": "O sintoma exige levar o carro a um mecânico, sem tentativa de reparo caseiro, por risco à segurança?"
    }
  }
}
```

Equivalente em curl (apenas referência, **não executado**):

```sh
curl -X POST https://generativelanguage.googleapis.com/v1beta/decisions \
  -H "x-goog-api-key: $GEMINI_API_KEY" \
  -H "Content-Type: application/json" \
  -d @corpo.json
```

## Resposta (200)

Resposta real para a requisição acima (íntegra em
[`decisions_resposta.json`](decisions_resposta.json)):

```json
{
  "answers": {
    "bloqueio_oficina": {
      "confidence": 0.975618338080129,
      "noul": 0.975618338080129,
      "type": "noul"
    },
    "urgencia": {
      "confidence": 0.5654558894400373,
      "legend": { "0": "Baixa", "1": "Média", "2": "Alta", "3": "Crítica" },
      "probabilities": {
        "1": 0.04172908972623977,
        "0": 0.004348515392628852,
        "3": 0.5654558894400373,
        "2": 0.3884665054410942
      },
      "score": 2.51502976892854,
      "type": "score"
    },
    "sistema": {
      "choice": "freios",
      "confidence": 0.9993021280295865,
      "probabilities": {
        "direcao_suspensao": 0.00023735381668536041,
        "eletrica_bateria": 0.00009644532692833468,
        "lubrificacao": 0.00006700684436708684,
        "arrefecimento": 0.00007313784043648588,
        "fora_de_escopo": 0.00007927794554833751,
        "freios": 0.9993021280295865,
        "motor_ignicao": 0.00014465019644777823
      },
      "type": "choice"
    }
  },
  "usage": {
    "input_tokens_by_modality": [{ "modality": "text", "tokens": 362 }],
    "total_input_tokens": 362,
    "total_output_tokens": 0,
    "total_tokens": 362
  }
}
```

### Campos de nível superior

| Campo     | Tipo   | Descrição                                   |
|-----------|--------|---------------------------------------------|
| `answers` | object | Mapa `id_da_pergunta → resposta`.           |
| `usage`   | object | Contagem de tokens da chamada (ver abaixo). |

### `choice` (ex.: `sistema`)

| Campo           | Tipo   | Descrição                                                                 |
|-----------------|--------|---------------------------------------------------------------------------|
| `type`          | string | `"choice"`.                                                               |
| `choice`        | string | ID da opção escolhida (chave de `criteria`).                              |
| `confidence`    | number | Probabilidade da opção escolhida (igual a `probabilities[choice]`).       |
| `probabilities` | object | Probabilidade de **cada** opção, `id_da_opcao → número`; soma ≈ 1.        |

### `score` (ex.: `urgencia`)

| Campo           | Tipo   | Descrição                                                                                     |
|-----------------|--------|-----------------------------------------------------------------------------------------------|
| `type`          | string | `"score"`.                                                                                    |
| `score`         | number | **Valor esperado** na escala 0..N-1 (aqui 0 a 3): Σ nível × probabilidade. Não é inteiro.     |
| `legend`        | object | Índice do nível (string `"0"`…`"3"`) → texto do critério, na ordem de `criteria`.             |
| `probabilities` | object | Índice do nível → probabilidade; soma ≈ 1.                                                    |
| `confidence`    | number | Probabilidade do nível mais provável (o máximo de `probabilities`).                           |

Conferência com o exemplo: 0×0,0043 + 1×0,0417 + 2×0,3885 + 3×0,5655 ≈ 2,515 = `score`.
O nível mais provável é `"3"` (Crítica, 0,5655), que é o `confidence`.

### `noul` (ex.: `bloqueio_oficina`)

| Campo        | Tipo   | Descrição                                                                               |
|--------------|--------|-----------------------------------------------------------------------------------------|
| `type`       | string | `"noul"`.                                                                               |
| `noul`       | number | Probabilidade de **sim** (P(true)).                                                     |
| `confidence` | number | Confiança na resposta mais provável: `max(noul, 1 − noul)`.                             |

No caso do freio, `noul` = `confidence` = 0,9756. Em outro caso do notebook
("quando devo trocar o óleo?") veio `noul` = 0,1237 e `confidence` = 0,8763. Por isso
`confidence` **não** é P(true): para decidir "sim/não" use `noul`.

### `usage`

| Campo                     | Tipo   | Descrição                                               |
|---------------------------|--------|---------------------------------------------------------|
| `input_tokens_by_modality`| array  | `{ modality, tokens }` por modalidade (aqui só `text`). |
| `total_input_tokens`      | number | Tokens de entrada (aqui 362).                           |
| `total_output_tokens`     | number | **0**: a API devolve probabilidades, não gera texto.    |
| `total_tokens`            | number | Entrada + saída (aqui 362).                             |

## Observações para o parser em `data/`

- Os mapas (`answers`, `probabilities`, `legend`) **não têm ordem garantida**: no notebook
  as chaves aparecem em ordens diferentes a cada chamada. Leia por chave, nunca por posição.
- As chaves de `legend`/`probabilities` do `score` são **strings** (`"0"`, `"1"`…), não inteiros.
- Para `urgencia`, decidir entre o nível mais provável (argmax de `probabilities`) e o
  valor esperado (`score`). Os dois podem divergir: no caso do freio, argmax = Crítica (3),
  `score` = 2,52.

## Divergência da documentação consultada

O trecho obtido pelo Context7 estava **incompleto** em relação à resposta real. Ele
descrevia apenas `type` + `noul` | `choice` | `score` por resposta e omitia:

- `confidence` nos três tipos;
- `probabilities` por opção em `choice` (o trecho dava a entender que só vinha o ID
  escolhido);
- `legend` e `probabilities` em `score`, e o fato de `score` ser um valor esperado de 0 a 3;
- o objeto `usage` (com `total_output_tokens = 0`).

A versão anterior deste documento trazia uma resposta de exemplo montada a partir desse
trecho. Ela foi substituída pela resposta real do notebook.

Também não aparecem em nenhuma das duas fontes: limites (número de perguntas, tamanho do
`input`), códigos de erro e cotas.
