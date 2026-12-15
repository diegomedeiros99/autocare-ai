# Contrato: interfaces do domínio

Pacote `br.com.autocare.domain`. Assinaturas indicativas (Kotlin); a implementação define os
detalhes. Todas as funções de rede são `suspend` e lançam exceção em falha (HTTP != 2xx, timeout,
JSON inválido); quem trata é `Triagem`.

## Clientes externos (implementados em `data/`, falsificados em `app/src/test`)

```kotlin
interface DecisionsClient {
    /** Uma única chamada com as perguntas sistema, urgencia e bloqueio_oficina. */
    suspend fun classificar(sintoma: String): Classificacao
}

interface EmbeddingClient {
    /** Vetor de 768 dimensões de "task: search result | query: {sintoma}". */
    suspend fun vetorizarConsulta(sintoma: String): FloatArray
}

interface GeminiClient {
    /** Resposta ancorada no trecho; devolve Resposta.NaoConstaNaBase se o modelo
     *  responder o marcador SEM_INFORMACAO. */
    suspend fun responder(sintoma: String, trecho: RegistroBase): Resposta
}
```

O prefixo da consulta é aplicado dentro do `EmbeddingClient` real; o domínio passa o sintoma cru.

## Regras puras

```kotlin
object ActionMap {
    fun encerraForaDeEscopo(c: Classificacao): Boolean
    fun avisoAmarelo(c: Classificacao): Boolean
    /** noul >= 0,5 OU sistema crítico com confiança >= 0,6 (sinais da classificação). */
    fun alertaPorClassificacao(c: Classificacao): Boolean
    /** alertaPorClassificacao OU registro?.critico == true. */
    fun alertaVermelho(c: Classificacao, registro: RegistroBase?): Boolean
}

class Retriever(base: List<RegistroBase>, limiar: Double) {
    /** null quando a melhor similaridade fica abaixo do limiar. */
    fun recuperar(vetorConsulta: FloatArray, modelo: Modelo, usoSevero: Boolean): Recuperacao?
}

fun cosseno(a: FloatArray, b: FloatArray): Double
```

## Orquestração

```kotlin
class Triagem(
    decisions: DecisionsClient,
    embedding: EmbeddingClient,
    gemini: GeminiClient,
    retriever: Retriever,
) {
    suspend fun consultar(consulta: Consulta): ResultadoTriagem
}
```

Ordem garantida em `consultar` (spec, Fluxo):

1. `decisions.classificar` → falha: `Erro(CLASSIFICACAO)` sem mais chamadas.
2. `ActionMap.encerraForaDeEscopo` → `ForaDeEscopo` sem mais chamadas (FR-005, SC-003). Prevalece
   sobre qualquer sinal de alerta, inclusive `noul` >= 0,5.
3. Calcula o aviso amarelo e o alerta pela classificação (`noul` e sistema crítico com
   confiança >= 0,6, FR-006 e FR-010a).
4. `embedding.vetorizarConsulta` + `retriever.recuperar` → `null`: `SemInformacao` sem chamar
   `gemini` (FR-017). Falha: `Erro(BUSCA)` preservando os sinais já calculados.
5. `ActionMap.alertaVermelho` com a classificação e o registro escolhido (FR-006, FR-010,
   FR-010a).
6. Alerta vermelho → `Resposta.Seguranca(orientacao, causas)` sem chamar `gemini` (R5).
   Senão → `gemini.responder(sintoma, escolhido)`; falha: `Erro(GERACAO)`.
7. Devolve `Respondido` com classificação, sinais, registro (camada + fonte), nota de uso severo
   e resposta.

## Testes obrigatórios (constituição, Princípio IV)

- `ActionMapTest`: limites inclusivos (0,6 e 0,5), `noul` vs `confidence` (0,12/0,88), basta um
  dos três sinais, sistema crítico (freios, direcao_suspensao, arrefecimento) com 0,60 ativa e
  com 0,59 não, sistema não crítico com confiança alta não ativa, fora de escopo com confiança
  baixa não encerra.
- `RetrieverTest`: cosseno; tabela de variantes de `troca_oleo` (data-model, SC-005); nota de uso
  severo; limiar; grupo sem Perfil sem nota.
- `TriagemTest` (fakes que contam chamadas): fora de escopo chama só o Decisions, mesmo com
  `noul` >= 0,5; sem correspondência não chama o Gemini; sistema `freios` 0,90 + `noul` 0,40 +
  sem correspondência → `SemInformacao` com alerta vermelho; alerta vermelho não chama o Gemini
  e não traz texto gerado; erros por etapa preservam alertas.
- `DecisionsParserTest`: lê `docs/exemplos/decisions_resposta.json` (cópia em
  `app/src/test/resources`) e confere sistema, urgência "Crítica" 0,5655 e `noul` 0,9756.
- `BaseTecnicaLoaderTest`: carrega o JSON real; 17 registros; 768 dimensões; todo grupo tem
  Genérica; `sistema` dentro das 6 chaves.
