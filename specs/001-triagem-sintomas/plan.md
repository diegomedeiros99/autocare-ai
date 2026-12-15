# Implementation Plan: Triagem de sintomas em uma tela

**Branch**: `001-triagem-sintomas` (trabalho direto na `main`) | **Date**: 2026-12-14 |
**Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/001-triagem-sintomas/spec.md`

## Summary

Uma tela Compose em que o usuário escolhe o modelo, marca uso severo e descreve um sintoma. Uma
classe de domínio `Triagem` executa o fluxo da spec, nesta ordem:

1. Classifica o sintoma no Gemini Decisions (sistema, urgência e `noul` de bloqueio).
2. Encerra quando o sintoma está fora de escopo.
3. Calcula os sinais de alerta e aviso no `ActionMap`.
4. Vetoriza o sintoma com o `gemini-embedding-2` e busca por cosseno na base local
   (`Retriever`), com limiar mínimo calibrado e troca pela variante mais específica do grupo.
5. Gera a resposta ancorada no trecho com o `gemini-3.5-flash-lite` (ADR 0007). Com alerta vermelho não há
   geração: o app mostra a orientação curada do registro.

Os clientes ficam atrás de interfaces do domínio, com implementações OkHttp em `data/` e fakes
nos testes JVM.

## Technical Context

**Language/Version**: Kotlin 2.2.10 (AGP 9.4.1, Kotlin embutido), Java 11

**Primary Dependencies**: Jetpack Compose (BOM 2026.02.01) + Material 3; lifecycle-viewmodel-compose; OkHttp;
kotlinx.serialization-json; kotlinx-coroutines. Testes: JUnit 4, kotlinx-coroutines-test,
OkHttp MockWebServer. Sem Hilt, Room, Navigation (constituição).

**Storage**: nenhum persistente; base técnica somente leitura em
`app/src/main/assets/base_tecnica.json` (17 registros, vetores 768-d), carregada uma vez.

**Testing**: testes unitários JVM em `app/src/test` (`./gradlew testDebugUnitTest`), com foco em
`domain/`. Sem testes de screenshot.

**Target Platform**: Android, minSdk 26, compile/targetSdk 37.

**Project Type**: mobile-app (um módulo `:app`).

**Performance Goals**: resultado completo em até 10 s numa consulta sem novas tentativas, medida no
emulador com a rede do computador (SC-004): até 3 chamadas de rede em sequência. O prazo por
tentativa é 15 s e as novas tentativas (até 3) podem passar da meta; ficam fora dela. Busca local: 17 × 768 multiplicações, desprezível.

**Constraints**: chave só via `BuildConfig.GEMINI_API_KEY`; sem reparo caseiro no alerta
vermelho; resposta só a partir do trecho; online obrigatório.

**Scale/Scope**: 1 tela, ~15 arquivos de produção (estrutura abaixo), 1 script de calibração.

APIs confirmadas via Context7 em 2026-12-14 (detalhes em [research.md](research.md) R1 e R2):

- Geração: `gemini-3.5-flash-lite`, endpoint `v1beta/models/gemini-3.5-flash-lite:generateContent`
  (trocado em 2026-12-15, ADR 0007).
- Embeddings: endpoint `v1beta/models/gemini-embedding-2:embedContent`, com
  `output_dimensionality: 768`. O vetor volta em `embedding.values`.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Princípio | Como o plano cumpre | Status |
|-----------|---------------------|--------|
| I. Segurança Primeiro (v1.1.0) | `ActionMap.alertaVermelho` = `noul >= 0,5` OU `registro.critico` OU sistema em {freios, direcao_suspensao, arrefecimento} com confiança >= 0,6, determinístico em `domain/`; o Flash nunca decide criticidade; com alerta, o Flash não é chamado e a resposta é a orientação curada (R5) | ✅ |
| II. Fonte e Camada | `Respondido` sempre carrega camada + fonte; selo obrigatório na tela; sem registro → `SemInformacao` (sem diagnóstico), com mensagem que sugere procurar uma oficina | ✅ |
| III. Geração ancorada | prompt só com o trecho; marcador `SEM_INFORMACAO`; abaixo do limiar não há geração (FR-017) | ✅ |
| IV. Regra testada com fakes | interfaces em `domain/`; `ActionMapTest`, `RetrieverTest`, `TriagemTest`, parser e loader; fakes à mão | ✅ |
| V. Segredos fora do código | chave só por `BuildConfig.GEMINI_API_KEY`; script de calibração usa variável de ambiente; nada de chave em log | ✅ |
| Stack | Kotlin 2.x, Compose, ViewModel + StateFlow, OkHttp, kotlinx.serialization; sem DI/Room/Navigation; sem `material-icons-extended` (R8) | ✅ |
| Portões | testes verdes + lint antes de commit | ✅ |

**Re-check pós-design (Phase 1)**: sem violações. A classe extra `Triagem` em `domain/` não é
complexidade nova de arquitetura: é onde as regras de ordem do fluxo ficam testáveis (R10).

## Project Structure

### Documentation (this feature)

```text
specs/001-triagem-sintomas/
├── plan.md              # este arquivo
├── research.md          # Phase 0
├── data-model.md        # Phase 1
├── quickstart.md        # Phase 1
├── contracts/
│   ├── interfaces-dominio.md
│   ├── apis-externas.md
│   └── ui-consulta.md
├── checklists/requirements.md
└── tasks.md             # Phase 2 (/speckit-tasks)
```

### Source Code (repository root)

```text
scripts/
├── gerar_embeddings.py            # existente
└── calibrar_similaridade.py       # NOVO, roda antes do Retriever (FR-017)

app/src/main/java/br/com/autocare/
├── MainActivity.kt                # monta dependências à mão e a ViewModel factory
├── domain/
│   ├── Modelos.kt                 # Consulta, Modelo, Camada, RegistroBase, Classificacao, ResultadoTriagem, Resposta…
│   ├── Clientes.kt                # interfaces DecisionsClient, EmbeddingClient, GeminiClient; FalhaHttp
│   ├── LimiarSimilaridade.kt      # LIMIAR_SIMILARIDADE = 0.74 (research.md R4)
│   ├── ActionMap.kt               # FR-005, 006, 007, 010, 010a (limiares)
│   ├── Retriever.kt               # cosseno, limiar, variante por grupo, nota de uso severo
│   └── Triagem.kt                 # orquestração do fluxo
├── data/
│   ├── GeminiHttp.kt              # OkHttpClient, header da chave, timeouts de 15 s, novas tentativas, chave mascarada nos logs
│   ├── DecisionsClientHttp.kt     # + DTOs e parser
│   ├── EmbeddingClientHttp.kt
│   ├── GeminiClientHttp.kt        # prompt ancorado + SEM_INFORMACAO
│   └── BaseTecnicaLoader.kt       # JSON da base → List<RegistroBase> (InputStream)
└── ui/
    ├── ConsultaViewModel.kt       # StateFlow<ConsultaUiState>
    ├── ConsultaScreen.kt          # layout do contrato ui-consulta
    ├── Apresentacao.kt            # regras de exibição FR-014a/FR-014b
    └── theme/                     # Color.kt/Theme.kt: paleta neutra, sem dynamic color

app/src/main/res/
├── values/strings.xml             # todos os textos fixos
└── drawable/ic_*.xml              # ícones Material Symbols importados

app/src/test/java/br/com/autocare/
├── domain/ActionMapTest.kt
├── domain/RetrieverTest.kt
├── domain/TriagemTest.kt          # fakes que contam chamadas
├── data/DecisionsParserTest.kt
├── data/BaseTecnicaLoaderTest.kt
├── data/GeminiHttpTest.kt         # MockWebServer: timeouts e novas tentativas
├── ui/ApresentacaoTest.kt
└── fakes/Fakes.kt
app/src/test/resources/decisions_resposta.json   # cópia do exemplo real
```

**Structure Decision**: módulo único `:app` com os pacotes da constituição (`data/`, `domain/`,
`ui/`). As interfaces dos clientes ficam em `domain/` para o domínio não depender de rede. O
script de calibração fica em `scripts/`, junto do gerador de embeddings, e usa o mesmo SDK Python.

## Ordem de implementação (insumo para /speckit-tasks)

1. **Setup**: dependências no `libs.versions.toml`, com versões confirmadas via Context7; plugin
   de serialization.
2. **Calibração (FR-017)**: `scripts/calibrar_similaridade.py`. Executar, registrar o limiar em
   research.md R4. **Antes do Retriever.**
3. **Domínio**: `Modelos`, `Clientes` → `ActionMap` + teste → `Retriever` + teste (usa o limiar
   calibrado) → `Triagem` + teste com fakes.
4. **Data**: `BaseTecnicaLoader` + teste; `DecisionsClientHttp` + parser test com o JSON real;
   `EmbeddingClientHttp`; `GeminiClientHttp`.
5. **UI**: tema neutro; `ConsultaViewModel`; `ConsultaScreen`; `MainActivity`.
6. **Validação**: quickstart (testes, lint, roteiro manual).

## Divergências Stitch × spec (spec prevalece)

Lista completa em [research.md](research.md) R8:

- A tela "Fora de Escopo" mostra urgência e selo; a spec manda mostrar só a mensagem (FR-015).
- A tela "Uso Severo" mostra o selo Perfil com o Onix selecionado; pela spec o selo é Específica,
  com a nota de uso severo (FR-009a).
- A nota de uso severo da tela tem um intervalo inventado; o texto da nota vem do registro de
  Perfil.
- A confiança aparece como "Alta/Baixa"; a spec pede porcentagem.
- O selo mostra só a camada; a spec pede camada e fonte.
- Os textos de exemplo das telas não vão para o código.

## Complexity Tracking

Sem violações da constituição; seção não aplicável.
