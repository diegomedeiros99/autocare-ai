# Contrato: APIs externas (Gemini)

Base: `https://generativelanguage.googleapis.com/v1beta`. Headers em todas:
`x-goog-api-key: <BuildConfig.GEMINI_API_KEY>` e `Content-Type: application/json`.
Fontes: [research.md](../research.md) R1 a R3.

## 1. Decisions: `POST /decisions`

Corpo e resposta: ver `docs/exemplos/decisions_referencia.md` (perguntas `sistema`, `urgencia`,
`bloqueio_oficina`, modelo `gemini-decision-1`). Campos lidos:

| Campo                                   | Uso                                 |
|-----------------------------------------|-------------------------------------|
| `answers.sistema.choice`                | sistema                             |
| `answers.sistema.confidence`            | confiança (FR-005, FR-007)          |
| `answers.urgencia.probabilities`/`legend` | nível mais provável (FR-014)      |
| `answers.bloqueio_oficina.noul`         | alerta vermelho (FR-006)            |

Ignorados: `answers.urgencia.score`, `answers.bloqueio_oficina.confidence`, `usage`.
O JSON é lido com `ignoreUnknownKeys = true`.

## 2. Embeddings: `POST /models/gemini-embedding-2:embedContent`

Requisição:

```json
{
  "content": { "parts": [ { "text": "task: search result | query: <sintoma>" } ] },
  "output_dimensionality": 768
}
```

Resposta lida: `embedding.values` (array de 768 números). Tamanho diferente de 768 = erro.

## 3. Geração: `POST /models/gemini-3.8-flash:generateContent`

Requisição:

```json
{
  "systemInstruction": { "parts": [ { "text": "<regras de ancoragem, R6>" } ] },
  "contents": [ { "role": "user", "parts": [ { "text": "<TRECHO>...</TRECHO>\nPergunta: <sintoma>" } ] } ],
  "generationConfig": { "thinkingConfig": { "thinkingLevel": "low" } }
}
```

Resposta lida: concatenação de `candidates[0].content.parts[*].text`. Texto igual (após `trim`)
a `SEM_INFORMACAO` → `Resposta.NaoConstaNaBase`. Sem candidato ou texto vazio = erro.

O trecho contém só campos do registro escolhido: sintoma, causas, orientação e fonte.

## Erros e timeouts

- OkHttp com timeout de chamada de 20 s por requisição.
- HTTP != 2xx, timeout ou JSON fora do contrato → exceção tratada em `Triagem` (Erro por etapa).
- A chave nunca é registrada em log.
