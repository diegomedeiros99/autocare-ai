# ADR 0004: Sem chunking e sem banco vetorial: embeddings pré-computados no JSON e cosseno no app

**Status**: Aceito · **Data**: 2026-12-14 · **Origem**: research.md R2, plan.md (Technical
Context), `scripts/gerar_embeddings.py`, constituição v1.1.0 (Stack: sem Room)

## Contexto

A base técnica é pequena e curada: 17 registros curtos, cada um já uma unidade de sentido
(sintoma, causas, orientação, fonte). O app é Android, de uma tela, sem backend próprio. A
constituição proíbe Room e bibliotecas desnecessárias. Um banco vetorial, local ou remoto, ou uma
etapa de chunking acrescentariam infraestrutura sem ganho com esse volume.

## Decisão

- **Sem chunking:** cada registro é um documento inteiro. O texto vetorizado é
  `title: {sistema} | text: {sintoma}. Causas: {causas}`, no formato de documento do
  `gemini-embedding-2`.
- **Embeddings pré-computados:** `scripts/gerar_embeddings.py` gera vetores de 768 dimensões com o
  `gemini-embedding-2` e os grava no próprio `base_tecnica.json`, que vai empacotado em `assets/`.
- **Consulta no app:**
  - O sintoma é vetorizado na hora com o mesmo modelo e 768 dimensões, no formato
    `task: search result | query: {sintoma}`.
  - O endpoint é `v1beta/models/gemini-embedding-2:embedContent`, confirmado via Context7.
- **Busca:** cosseno completo contra todos os registros, em memória. O `-2` já normaliza
  dimensões menores que 3072, mas o cálculo divide pelas normas para não depender disso.

## Consequências

- **Positivas:**
  - Zero infraestrutura de busca; 17 × 768 multiplicações por consulta é um custo desprezível.
  - A busca é testável na JVM com vetores fixos.
  - A base é versionada no git junto com os vetores.
- **Negativas:**
  - Qualquer alteração de texto na base exige rodar o script de novo.
  - Trocar de modelo de embedding exige revetorizar tudo, porque os espaços do `-001` e do `-2`
    são incompatíveis, e recalibrar o limiar (ADR 0003).
  - Uma chamada de rede por consulta só para o vetor.
- **Revisão:** se a base passar de alguns milhares de registros ou de documentos longos,
  reavaliar o chunking e um índice vetorial.
