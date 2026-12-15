---

description: "Tarefas da triagem de sintomas em uma tela (spec 001)"
---

# Tasks: Triagem de sintomas em uma tela

**Input**: Design documents from `/specs/001-triagem-sintomas/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Tests**: incluídos. São obrigatórios pela constituição (Princípio IV: toda regra de `domain/`
tem teste unitário com fakes) e listados em `contracts/interfaces-dominio.md`. Escreva o teste
antes da implementação e confirme que ele falha.

**Organization**: tarefas agrupadas por história de usuário (spec.md, US1 a US5).

## Format: `[ID] [P?] [Story] Description`

- **[P]**: pode rodar em paralelo (arquivos diferentes, sem dependência pendente)
- **[Story]**: história de usuário (US1…US5)

## Path Conventions

Módulo único `:app`. Produção em `app/src/main/java/br/com/autocare/{domain,data,ui}/`, testes em
`app/src/test/java/br/com/autocare/`, scripts em `scripts/`. Abreviações abaixo:
`main/` = `app/src/main/java/br/com/autocare/`, `test/` = `app/src/test/java/br/com/autocare/`.

Regras gerais para todas as tarefas:

- Nunca escrever chave de API; a chave vem só de `BuildConfig.GEMINI_API_KEY`.
- O hook `protege_segredos.py` bloqueia qualquer edição cujo texto contenha o nome do arquivo de
  propriedades local. Ao editar `app/build.gradle.kts`, use trechos de `old_string` que não
  contenham esse nome. Não contorne o hook.
- Textos fixos em `app/src/main/res/values/strings.xml`. Nenhum texto de exemplo do Stitch.
- Após mudar `domain/`, rodar `./gradlew testDebugUnitTest`.

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: dependências e insumos de teste.

- [X] T001 Confirmar via Context7 as versões estáveis atuais de OkHttp, kotlinx-serialization-json, kotlinx-coroutines-test e lifecycle-viewmodel-compose, e adicioná-las a `gradle/libs.versions.toml`: bibliotecas `okhttp`, `okhttp-mockwebserver`, `kotlinx-serialization-json`, `kotlinx-coroutines-test`, `androidx-lifecycle-viewmodel-compose` (versão `lifecycleRuntimeKtx`) e plugin `kotlin-serialization` (`org.jetbrains.kotlin.plugin.serialization`, versão `kotlin`). Ver research.md R9.
  - Feito em 2026-12-14: OkHttp 5.5.1; `okhttp-mockwebserver` aponta para `com.squareup.okhttp3:mockwebserver3` 5.5.1 (a coordenada `mockwebserver` é obsoleta e depende de JUnit 4); kotlinx-serialization-json 1.13.0; kotlinx-coroutines-test 1.11.0. Kotlin subiu de 2.2.10 para 2.4.10 (decisão do usuário), porque a serialization 1.13.0 é documentada com 2.4.10.
- [X] T002 Aplicar em `app/build.gradle.kts` o plugin `kotlin-serialization` e as dependências de T001 (`implementation`: okhttp, kotlinx-serialization-json, lifecycle-viewmodel-compose; `testImplementation`: kotlinx-coroutines-test, okhttp-mockwebserver). Também em `build.gradle.kts` da raiz (`apply false`), se o plugin for declarado lá. Seguir a regra do hook acima. Rodar `./gradlew :app:assembleDebug`.
- [X] T003 [P] Copiar `docs/exemplos/decisions_resposta.json` para `app/src/test/resources/decisions_resposta.json` (insumo do teste do parser).

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: calibração do limiar (FR-017), modelos do domínio, interfaces, infraestrutura HTTP e carga da base. Bloqueia todas as histórias.

**⚠️ CRITICAL**: nenhuma história começa antes desta fase. A calibração (T004–T005) vem **antes** de qualquer tarefa do Retriever.

- [X] T004 [P] Criar `scripts/calibrar_similaridade.py`, no estilo de `scripts/gerar_embeddings.py`: SDK `google-genai`, chave pela variável de ambiente `GEMINI_API_KEY`, modelo `gemini-embedding-2`, 768 dimensões. O script deve:
  - ter na própria fonte uma lista de sintomas de teste: ao menos 17 "dentro" (uma paráfrase por registro da base) e ao menos 8 "fora" (temas automotivos sem registro, como ar-condicionado, vidro elétrico, rádio, pneu furado, e 2 não automotivos);
  - vetorizar cada sintoma como `task: search result | query: {sintoma}`;
  - calcular o cosseno contra todos os `embedding` de `app/src/main/assets/base_tecnica.json`;
  - imprimir `dentro|fora`, o sintoma, o id do melhor registro e a similaridade;
  - imprimir no fim o menor valor "dentro", o maior "fora" e um limiar sugerido (ponto médio).
  Não alterar a base. Ver research.md R4.
- [X] T005 Executar `python scripts/calibrar_similaridade.py` (precisa de rede e `GEMINI_API_KEY` no ambiente; se não houver, pedir ao usuário que rode com `! python scripts/calibrar_similaridade.py`). Registrar a saída resumida, o limiar escolhido e a justificativa em `specs/001-triagem-sintomas/research.md` (R4, "Resultado"), e criar `main/domain/LimiarSimilaridade.kt` só com `const val LIMIAR_SIMILARIDADE` = valor escolhido, com comentário apontando para research.md R4. Se as faixas "dentro" e "fora" se sobrepuserem, parar e decidir com o usuário.
- [X] T006 [P] Criar os modelos do domínio em `main/domain/Modelos.kt`, conforme data-model.md:
  - enums `Modelo` (data-model.md `Modelo`, com `valorBase`: `ONIX` → "Onix 1.0 2020-2024", `OUTRO` → nenhum) e `Camada` (data-model.md `Camada`, com rótulo e ordem de preferência);
  - classes `Consulta` (data-model.md `Consulta.modelo`, `Consulta.usoSevero`, `Consulta.sintoma`), `AplicaA`, `RegistroBase` (data-model.md `RegistroBase.camada`, `RegistroBase.aplicaA`, `RegistroBase.sistema`, `RegistroBase.embedding` com 768 posições, `RegistroBase.critico`, `RegistroBase.fonte`), `Classificacao` (data-model.md `Classificacao.sistema`, `Classificacao.confiancaSistema`, `Classificacao.urgencia`, `Classificacao.bloqueioOficina`), `NivelUrgencia`, `Recuperacao` (data-model.md `Recuperacao.melhor`, `Recuperacao.similaridade`, `Recuperacao.escolhido`, `Recuperacao.notaUsoSevero`) e `NotaUsoSevero`;
  - sealed `Resposta` (`Gerada`, `NaoConstaNaBase`, `Seguranca`) e `ResultadoTriagem` (data-model.md `ResultadoTriagem`: `ForaDeEscopo`, `Respondido`, `SemInformacao`, `Erro` com `Etapa`);
  - constantes `LIMIAR_FORA_DE_ESCOPO = 0.6`, `LIMIAR_CONFIANCA = 0.6`, `LIMIAR_BLOQUEIO = 0.5`, `LIMIAR_SISTEMA_CRITICO = 0.6`, `SISTEMAS_CRITICOS = setOf("freios", "direcao_suspensao", "arrefecimento")` e o conjunto das 7 chaves de sistema (data-model.md "Regras (ActionMap)", `Classificacao.sistema`). `LIMIAR_SIMILARIDADE` **não** fica aqui: vem de T005.
- [X] T007 [P] Criar as interfaces `DecisionsClient`, `EmbeddingClient` e `GeminiClient` em `main/domain/Clientes.kt`, exatamente como em contracts/interfaces-dominio.md (funções `suspend`; falha = exceção).
- [X] T008 Criar (depois de T006 e T007) fakes manuais em `test/fakes/Fakes.kt`: `FakeDecisions`, `FakeEmbedding` e `FakeGemini`, com resposta configurável, opção de lançar exceção e contador de chamadas. Criar também um construtor de `RegistroBase` para testes, com vetores pequenos controlados.
- [X] T009 [P] Criar `main/data/GeminiHttp.kt` com o `OkHttpClient` compartilhado (timeout de chamada de 20 s), a base URL `https://generativelanguage.googleapis.com/v1beta`, um interceptor que adiciona `x-goog-api-key` a partir de uma chave recebida no construtor (nunca registrada em log) e `Content-Type: application/json`, e uma instância de `Json { ignoreUnknownKeys = true }`. Incluir também uma função `suspend` de POST JSON que roda em `Dispatchers.IO` e lança exceção em HTTP != 2xx. Ver contracts/apis-externas.md.
- [X] T010 Escrever (depois de T006) `test/data/BaseTecnicaLoaderTest.kt`, carregando o arquivo real `app/src/main/assets/base_tecnica.json` por caminho relativo ao módulo. Conferir:
  - 17 registros;
  - todo `RegistroBase.embedding` com 768 posições (data-model.md `RegistroBase.embedding`);
  - todo grupo com ao menos um registro de camada `generica` (data-model.md `RegistroBase.camada`);
  - `aplica_a` com `null` mapeado para "qualquer" (data-model.md `RegistroBase.aplicaA`);
  - todo `sistema` dentro das 6 chaves, sem `fora_de_escopo` (data-model.md `RegistroBase.sistema`).
- [X] T011 Implementar `main/data/BaseTecnicaLoader.kt`: lê um `InputStream` em UTF-8 e devolve `List<RegistroBase>`, usando DTOs `@Serializable` com nomes snake_case (`aplica_a`, `uso_severo`). Aplicar as validações de data-model.md (`RegistroBase.embedding` com 768 posições; `RegistroBase.sistema` dentro das 6 chaves; grupo sem genérica = exceção). Fazer T010 passar.

**Checkpoint**: limiar calibrado, modelos, interfaces e base carregável. As histórias podem começar.

---

## Phase 3: User Story 1 - Consultar um sintoma e receber orientação com fonte (Priority: P1) 🎯 MVP

**Goal**: modelo + sintoma → sistema com confiança, urgência com probabilidade, resposta ancorada no trecho e selo de camada com fonte. Abaixo do limiar: "não há informação na base" com sugestão de oficina.

**Independent Test**: com fakes, um sintoma não crítico e de alta confiança gera `Respondido` com todos os campos, camada e fonte (SC-002). Na tela, o caso 1 do quickstart.

### Tests for User Story 1 ⚠️

- [X] T012 [P] [US1] Escrever `test/data/DecisionsParserTest.kt` com `app/src/test/resources/decisions_resposta.json`. Conferir:
  - sistema `freios`, confiança 0,9993;
  - urgência "Crítica" com 0,5655 pelo argmax de `probabilities` + `legend`, e não pelo `score` (data-model.md `Classificacao.urgencia`);
  - `bloqueioOficina` = 0,9756, lido de `noul` (data-model.md `Classificacao.bloqueioOficina`);
  - mapas lidos por chave, com chaves de nível em string.
- [X] T013 [P] [US1] Escrever em `test/domain/RetrieverTest.kt` os testes de base:
  - `cosseno` de vetores iguais = 1, ortogonais = 0, com normas diferentes;
  - o melhor registro vem da base inteira;
  - similaridade abaixo do limiar devolve `null`;
  - com `Modelo.OUTRO` e sem uso severo, quando o melhor é o registro de Perfil do grupo, o escolhido é o Genérico (data-model.md `RegistroBase.aplicaA`, "Compatibilidade");
  - a ordem de preferência Específica > Perfil > Genérica é respeitada (data-model.md `Camada`).
- [X] T014 [P] [US1] Escrever em `test/domain/TriagemTest.kt` os casos de US1:
  - classificação comum + registro não crítico → `Respondido`, com camada e fonte do escolhido e `Resposta.Gerada`; `FakeGemini` chamado 1 vez;
  - `FakeGemini` devolvendo `NaoConstaNaBase` → resposta `NaoConstaNaBase`, mantendo camada e fonte;
  - Retriever sem correspondência → `SemInformacao` e `FakeGemini` com 0 chamadas (FR-017);
  - falha em cada etapa → `Erro` com a `Etapa` certa, sem chamadas posteriores.

### Implementation for User Story 1

- [X] T015 [US1] Implementar `cosseno` e `Retriever` em `main/domain/Retriever.kt`:
  - recebe a base e o limiar (`LIMIAR_SIMILARIDADE` de T005);
  - acha o melhor registro na base inteira (data-model.md `Recuperacao.melhor`);
  - devolve `null` quando `Recuperacao.similaridade` < limiar (data-model.md `Recuperacao.similaridade`);
  - troca pelo registro mais específico do mesmo grupo compatível com `Consulta.modelo` e `Consulta.usoSevero`, conforme data-model.md "Compatibilidade" e `Camada`;
  - devolve `Recuperacao` com `notaUsoSevero = null` (a nota entra em US5).
  Fazer T013 passar.
- [X] T016 [US1] Implementar `main/data/DecisionsClientHttp.kt` (implementa `DecisionsClient`):
  - corpo com `gemini-decision-1` e as perguntas `sistema`, `urgencia` e `bloqueio_oficina`, com as mesmas instruções e critérios de `docs/exemplos/decisions_referencia.md`;
  - DTOs da resposta e uma função pura `parseClassificacao(json: String): Classificacao` (urgência por argmax + `legend`; bloqueio por `noul`; `choice` fora das 7 chaves = exceção, conforme data-model.md `Classificacao.sistema`).
  Fazer T012 passar.
- [X] T017 [P] [US1] Implementar `main/data/EmbeddingClientHttp.kt` (implementa `EmbeddingClient`): POST em `/models/gemini-embedding-2:embedContent`, texto `task: search result | query: {sintoma}`, `output_dimensionality: 768`. Ler `embedding.values`; tamanho diferente de 768 é erro. Ver contracts/apis-externas.md §2.
- [X] T018 [P] [US1] Implementar `main/data/GeminiClientHttp.kt` (implementa `GeminiClient`): POST em `/models/gemini-3.5-flash-lite:generateContent` (originalmente `gemini-3.8-flash`; trocado pela ADR 0007).
  - `systemInstruction` (research.md R6): responder em português, só com base no trecho, sem conhecimento externo, sem reparo caseiro em freios, direção ou superaquecimento, e `SEM_INFORMACAO` quando a resposta não estiver no trecho;
  - trecho delimitado com sintoma, causas, orientação e fonte do registro;
  - `thinkingLevel: "low"`;
  - texto lido de `candidates[0].content.parts[*].text`; `SEM_INFORMACAO` vira `Resposta.NaoConstaNaBase`; texto vazio é erro.
  Nome do modelo numa constante.
- [X] T019 [US1] Implementar `Triagem` em `main/domain/Triagem.kt`, com o fluxo base de contracts/interfaces-dominio.md "Orquestração":
  - classificar → vetorizar → recuperar (`null` → `SemInformacao`) → `gemini.responder` → `Respondido`;
  - capturar exceções por etapa em `Erro(etapa)`.
  Deixar pontos claros para os sinais de US2 a US5. Fazer T014 passar.
- [X] T020 [P] [US1] Ajustar o tema em `main/ui/theme/Color.kt` e `main/ui/theme/Theme.kt`: paleta neutra clara de research.md R8, com dynamic color desligado. Definir cores nomeadas para o alerta (vermelho `#BA1A1A` / `#FFDAD6` / `#93000A`) e para o aviso (amarelo `#945400` / `#FFF0C2` / `#4D2800`), usadas só nesses blocos.
- [X] T021 [P] [US1] Importar os ícones Material Symbols como Vector Drawables em `app/src/main/res/drawable/`: `ic_directions_car.xml`, `ic_info.xml`, `ic_search.xml`, `ic_menu_book.xml`, `ic_warning.xml`, `ic_emergency.xml`. Não usar `material-icons-extended`.
- [X] T022 [P] [US1] Adicionar a `app/src/main/res/values/strings.xml` os textos fixos de US1: título, rótulos "Onix 1.0 2020-2024", "Outro", "Uso severo", campo "Sintoma", "Consultar", "Urgência", nomes legíveis dos sistemas (contracts/ui-consulta.md), a mensagem "Não há essa informação na base técnica. Procure uma oficina para avaliar o veículo." (research.md R6; usada em `NaoConstaNaBase` e `SemInformacao`), mensagem de erro e "Tentar de novo".
- [X] T023 [US1] Implementar `main/ui/ConsultaViewModel.kt`:
  - `StateFlow<ConsultaUiState>` conforme data-model.md "Estado da tela" (`ConsultaUiState.carregando` verdadeiro do início ao fim de `triagem.consultar`; `ConsultaUiState.podeConsultar` = `!carregando && sintoma.isNotBlank()`; `ConsultaUiState.resultado` substituído a cada consulta);
  - eventos: escolher modelo, alternar uso severo, editar sintoma, consultar (lança `triagem.consultar` em `viewModelScope`; ignora o toque se já estiver carregando) e tentar de novo.
- [X] T024 [US1] Implementar `main/ui/ConsultaScreen.kt` conforme contracts/ui-consulta.md:
  - blocos 1, 3, 4 (indicador enquanto data-model.md `ConsultaUiState.carregando`), 7 (7a chips, 7b urgência, 7c resposta `Gerada` / `NaoConstaNaBase` / `SemInformacao`, 7e selo com camada e fonte) e 8 (erro com "Tentar de novo");
  - layout das telas claras do Stitch: cards com borda, chips, botão de largura total.
  Sem diálogo de ajuda ainda (US5).
- [X] T025 [US1] Atualizar `main/MainActivity.kt` para montar as dependências à mão:
  - carregar a base de `assets/base_tecnica.json` com `BaseTecnicaLoader`;
  - criar `GeminiHttp(BuildConfig.GEMINI_API_KEY)`, os três clientes, `Retriever(base, LIMIAR_SIMILARIDADE)` e `Triagem`;
  - criar `ConsultaViewModel` via `viewModelFactory { initializer { … } }` e exibir `ConsultaScreen`.
  Apagar `ExampleUnitTest`/`ExampleInstrumentedTest` só se estiverem sem uso.
- [X] T026 [US1] Rodar `./gradlew testDebugUnitTest` e `./gradlew :app:assembleDebug`; corrigir falhas.

**Checkpoint**: MVP funcional. Consulta com resposta, selo e fonte; sem correspondência na base, "não há informação" com sugestão de oficina.

---

## Phase 4: User Story 2 - Alerta vermelho para sintoma crítico (Priority: P1)

**Goal**: `noul >= 0,5`, registro crítico ou sistema crítico (freios, direcao_suspensao, arrefecimento) com confiança >= 0,6 → alerta vermelho (constituição v1.1.0). Nesse caso não há chamada ao Gemini Flash-Lite; a resposta é a orientação curada com as causas (research.md R5).

**Independent Test**: com fakes, cada um dos três sinais sozinho ativa o alerta; o caso 0,12/0,88 não ativa; com alerta, `FakeGemini` tem 0 chamadas (SC-001).

### Tests for User Story 2 ⚠️

- [X] T027 [P] [US2] Escrever `test/domain/ActionMapTest.kt` (parte de alerta), usando data-model.md `Classificacao.bloqueioOficina`, `Classificacao.sistema`, `Classificacao.confiancaSistema` e `RegistroBase.critico`. Nos casos de `noul`, usar sistema não crítico (ex.: `motor_ignicao`):
  - `noul` 0,98 → alerta;
  - `noul` 0,50 → alerta (limite inclusivo);
  - `noul` 0,12 com `confidence` 0,88 → sem alerta;
  - `noul` 0,20 + registro `critico = true` → alerta;
  - registro nulo + `noul` 0,20 → sem alerta;
  - `freios` 0,90 + `noul` 0,20 + registro nulo → alerta (sinal do sistema);
  - `arrefecimento` 0,60 → alerta; `direcao_suspensao` 0,59 + registro não crítico → sem alerta;
  - `eletrica_bateria` 0,95 + `noul` 0,10 + registro não crítico → sem alerta.
- [X] T028 [P] [US2] Acrescentar a `test/domain/TriagemTest.kt` os casos de alerta:
  - alerta por `noul` → `Respondido(alertaVermelho = true)` com `Resposta.Seguranca` contendo a `orientacao` e as `causas` do escolhido, e `FakeGemini` com 0 chamadas;
  - alerta só pelo registro crítico → mesmo resultado;
  - alerta só pelo sistema (`freios` 0,90, `noul` 0,40) e Retriever sem correspondência → `SemInformacao(alertaVermelho = true)` e `FakeGemini` com 0 chamadas;
  - erro na busca depois de alerta por `noul` → `Erro(BUSCA)` com `alertaVermelho = true` preservado.

### Implementation for User Story 2

- [X] T029 [US2] Implementar `ActionMap.alertaPorClassificacao` e `ActionMap.alertaVermelho` em `main/domain/ActionMap.kt`, conforme data-model.md "Regras (ActionMap)": `noul >= LIMIAR_BLOQUEIO || (Classificacao.sistema in SISTEMAS_CRITICOS && Classificacao.confiancaSistema >= LIMIAR_SISTEMA_CRITICO)`, OU `registro?.critico == true`. Nunca usar o `confidence` de `bloqueio_oficina`. Fazer T027 passar.
- [X] T030 [US2] Integrar o alerta em `main/domain/Triagem.kt`: sinal da classificação calculado logo após o Decisions; sinal final após a recuperação; com alerta → `Resposta.Seguranca` sem chamar `gemini`; preservar o sinal em `Erro` e `SemInformacao`. Fazer T028 passar.
- [X] T031 [P] [US2] Adicionar a `app/src/main/res/values/strings.xml` o texto fixo do alerta (encaminhamento à oficina, sem instrução de reparo) e o rótulo "Possíveis causas".
- [X] T032 [US2] Em `main/ui/ConsultaScreen.kt`:
  - bloco 2: alerta vermelho no topo, com `ic_emergency` e cores de alerta;
  - faixa de urgência (7b) com fundo vermelho claro quando houver alerta (substituído em 2026-12-15 pela FR-014a: com alerta, a faixa não aparece);
  - resposta `Seguranca` mostrando orientação + causas + selo;
  - `SemInformacao` com alerta: bloco 2 + mensagem de "não há informação" com sugestão de oficina.
  O vermelho só aparece nesses elementos.
- [X] T033 [US2] Rodar `./gradlew testDebugUnitTest`.
- [X] T033a [US2] Regras de exibição (2026-12-15, caso "barulho estranho"), em `main/ui/Apresentacao.kt` com `test/ui/ApresentacaoTest.kt`: FR-014a (com alerta vermelho, sem faixa de urgência) e FR-014b (`fora_de_escopo` que segue o fluxo → chip "Sistema não identificado"). Aplicadas em `main/ui/ConsultaScreen.kt` (7a, 7b). Commit `e94a3c3`.

**Checkpoint**: Princípio I garantido e coberto por teste.

---

## Phase 5: User Story 3 - Pergunta fora do domínio (Priority: P2)

**Goal**: `fora_de_escopo` com confiança >= 0,6 encerra o fluxo só com a mensagem de fora do domínio, sem outras chamadas.

**Independent Test**: com fakes, `fora_de_escopo` 0,85 → `ForaDeEscopo` com `FakeEmbedding` e `FakeGemini` em 0 chamadas (SC-003); 0,60 encerra; 0,40 segue.

### Tests for User Story 3 ⚠️

- [X] T034 [P] [US3] Acrescentar a `test/domain/ActionMapTest.kt`, para `encerraForaDeEscopo` (data-model.md `Classificacao.confiancaSistema`):
  - `fora_de_escopo` 0,85 → encerra;
  - 0,60 → encerra (limite inclusivo);
  - 0,40 → não encerra;
  - `freios` 0,95 → não encerra.
- [X] T035 [P] [US3] Acrescentar a `test/domain/TriagemTest.kt`:
  - `fora_de_escopo` 0,85 → `ForaDeEscopo`, com 0 chamadas em `FakeEmbedding` e `FakeGemini`;
  - `fora_de_escopo` 0,85 + `noul` 0,90 → `ForaDeEscopo` (o fora de escopo prevalece sobre o alerta), com 0 chamadas em `FakeEmbedding` e `FakeGemini`;
  - `fora_de_escopo` 0,40 → segue o fluxo até `Respondido`.

### Implementation for User Story 3

- [X] T036 [US3] Implementar `ActionMap.encerraForaDeEscopo` em `main/domain/ActionMap.kt` e a saída antecipada em `main/domain/Triagem.kt`, logo após a classificação. Fazer T034 e T035 passarem.
- [X] T037 [P] [US3] Adicionar a `app/src/main/res/values/strings.xml` a mensagem fixa de fora do domínio.
- [X] T038 [US3] Em `main/ui/ConsultaScreen.kt`, bloco 6: com `ForaDeEscopo`, mostrar só a mensagem, sem urgência, alertas, selo ou resposta (FR-015; a tela do Stitch diverge, a spec prevalece).
- [X] T039 [US3] Rodar `./gradlew testDebugUnitTest`.

**Checkpoint**: perguntas fora do domínio não geram custo nem resposta.

---

## Phase 6: User Story 4 - Aviso amarelo para classificação incerta (Priority: P2)

**Goal**: confiança do sistema < 0,6 → aviso amarelo pedindo detalhes, e o fluxo continua.

**Independent Test**: com fakes, confiança 0,45 → `Respondido(avisoAmarelo = true)` com resposta; 0,45 + `noul` 0,90 → os dois sinais.

### Tests for User Story 4 ⚠️

- [X] T040 [P] [US4] Acrescentar a `test/domain/ActionMapTest.kt`, para `avisoAmarelo` (data-model.md `Classificacao.confiancaSistema`):
  - 0,45 → aviso;
  - 0,60 → sem aviso;
  - `fora_de_escopo` 0,40 → aviso.
- [X] T041 [P] [US4] Acrescentar a `test/domain/TriagemTest.kt`:
  - confiança 0,45 → `avisoAmarelo = true` e `FakeGemini` chamado;
  - 0,45 + `noul` 0,90 → aviso e alerta juntos;
  - aviso preservado em `SemInformacao` e `Erro`.

### Implementation for User Story 4

- [X] T042 [US4] Implementar `ActionMap.avisoAmarelo` em `main/domain/ActionMap.kt` e propagar o sinal em `main/domain/Triagem.kt` para `Respondido`, `SemInformacao` e `Erro`. Fazer T040 e T041 passarem.
- [X] T043 [P] [US4] Adicionar a `app/src/main/res/values/strings.xml` o texto fixo do aviso: pedir detalhes de quando ocorre, ruído e luz no painel.
- [X] T044 [US4] Em `main/ui/ConsultaScreen.kt`, bloco 5: aviso amarelo com `ic_warning` e cores de aviso, mostrado junto com o resultado e com o alerta vermelho quando os dois estiverem ativos.
- [X] T045 [US4] Rodar `./gradlew testDebugUnitTest`.

**Checkpoint**: consultas incertas pedem mais detalhes sem bloquear o usuário.

---

## Phase 7: User Story 5 - Resposta adaptada ao modelo e ao uso severo (Priority: P2)

**Goal**: variante Específica/Perfil/Genérica conforme modelo e uso severo; nota de uso severo (FR-009a); ícone de ajuda com as 5 condições.

**Independent Test**: com a base real, a tabela de `troca_oleo` do data-model.md é reproduzida nas 4 combinações (SC-005); um grupo sem Perfil não tem nota.

### Tests for User Story 5 ⚠️

- [X] T046 [P] [US5] Acrescentar a `test/domain/RetrieverTest.kt`, com registros reais do grupo `troca_oleo` carregados por `BaseTecnicaLoader`, a tabela de data-model.md "Compatibilidade":
  - OUTRO/não → lubrificacao-02;
  - OUTRO/sim → lubrificacao-04, sem nota;
  - ONIX/não → lubrificacao-05;
  - ONIX/sim → lubrificacao-05 com nota de lubrificacao-04 (data-model.md `Recuperacao.notaUsoSevero`, `NotaUsoSevero`).
  Acrescentar também o caso de grupo sem Perfil com uso severo → sem nota. Forçar o melhor registro com o vetor do próprio registro como consulta.

### Implementation for User Story 5

- [X] T047 [US5] Implementar a nota de uso severo em `main/domain/Retriever.kt` (FR-009a, research.md R7): quando `usoSevero` está marcado, o escolhido não é Perfil e o grupo tem variante Perfil compatível, preencher `NotaUsoSevero` com a `orientacao` e a `fonte` dessa variante. O registro escolhido não muda. Propagar a nota em `Respondido` em `main/domain/Triagem.kt`. Fazer T046 passar.
- [X] T048 [P] [US5] Adicionar a `app/src/main/res/values/strings.xml` o título do diálogo de ajuda, as 5 condições da spec (anda e para no trânsito; trajetos de até 6 km; terra ou areia; táxi ou similar; carro parado por mais de 2 dias) e o rótulo da nota de uso severo.
- [X] T049 [US5] Em `main/ui/ConsultaViewModel.kt` e `main/ui/ConsultaScreen.kt`:
  - ícone `ic_info` ao lado de "Uso severo", que abre um diálogo com a lista (data-model.md `ConsultaUiState.ajudaAberta`);
  - bloco 7d: nota de uso severo com texto e fonte, entre a resposta e o selo (layout do Stitch; selo conforme a spec, não "Perfil" com Onix).
- [X] T050 [US5] Rodar `./gradlew testDebugUnitTest`.

**Checkpoint**: todas as histórias funcionais.

---

## Phase 8: Polish & Cross-Cutting Concerns

- [X] T051 [P] Conferir com `grep` que `app/src/main` não contém textos de exemplo das telas do Stitch (ex.: "v2.4", "Dexos 1 Gen 3", "5.000 km", "pare o veículo imediatamente") nem nenhuma chave literal; corrigir o que aparecer.
- [X] T052 Rodar `./gradlew :app:lintDebug` e corrigir erros novos.
- [X] T053 Executar o roteiro de `specs/001-triagem-sintomas/quickstart.md` (testes, build e os 10 casos manuais no aparelho, que o usuário executa), anotando o tempo dos casos 1 a 7 (SC-004).
  - Resultado (2026-12-15, emulador): os 10 casos passaram. Tempos SC-004 (meta ≤ 10 s): caso 1: 6 s; casos 2 a 7: 1 s cada.
- [X] T054 [P] Atualizar `CLAUDE.md` (seção Stack/Pacotes) com as classes novas (`Triagem`, interfaces em `domain/`) e o limiar calibrado, se for útil para sessões futuras.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: sem dependências.
- **Foundational (Phase 2)**: depende do Setup; T005 depende de T004 e cria `LimiarSimilaridade.kt`; T006 não depende do limiar; T008 depende de T006 e T007; T010 depende de T006; T011 depende de T006 e T010.
- **US1 (Phase 3)**: depende da Phase 2 inteira. T015 (Retriever) depende de T005 (calibração).
- **US2–US5 (Phases 4–7)**: dependem de US1, porque estendem `Triagem`, `ActionMap` e `ConsultaScreen`. Entre si são independentes na lógica, mas editam os mesmos arquivos: execute-as em sequência (US2 → US3 → US4 → US5).
- **Polish (Phase 8)**: depois de todas as histórias.

### Within Each User Story

- Testes primeiro, falhando; depois a implementação.
- Domínio → data → UI.
- `./gradlew testDebugUnitTest` ao fim de cada fase que toca `domain/`.

### Parallel Opportunities

- Phase 1: T003 em paralelo com T001/T002.
- Phase 2: T004, T006, T007 e T009 em paralelo (arquivos diferentes); T008 e T010 em paralelo depois de T006/T007.
- US1: testes T012, T013 e T014 em paralelo; T017 e T018 em paralelo; T020, T021 e T022 em paralelo.
- US2 a US5: o teste de `ActionMapTest` e o de `TriagemTest` de cada fase em paralelo; strings.xml em paralelo com o domínio.

---

## Parallel Example: User Story 1

```text
# Testes de US1 juntos:
Task: "DecisionsParserTest em test/data/DecisionsParserTest.kt"
Task: "Testes de base do Retriever em test/domain/RetrieverTest.kt"
Task: "Casos de US1 em test/domain/TriagemTest.kt"

# Clientes HTTP juntos (após T009):
Task: "EmbeddingClientHttp em main/data/EmbeddingClientHttp.kt"
Task: "GeminiClientHttp em main/data/GeminiClientHttp.kt"

# Recursos de UI juntos:
Task: "Tema neutro em main/ui/theme/"
Task: "Ícones em res/drawable/"
Task: "Textos em res/values/strings.xml"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1 + Phase 2 (incluindo a calibração).
2. Phase 3 (US1).
3. **Parar e validar**: testes verdes e caso 1 do quickstart no aparelho.

**Atenção**: o MVP sozinho ainda não cumpre o Princípio I (o alerta vermelho só chega em US2).
Não distribuir o app antes de concluir a Phase 4; US1 + US2 é o mínimo entregável.

### Incremental Delivery

1. Setup + Foundational → base pronta.
2. US1 → resposta com fonte (demonstrável).
3. US2 → segurança (primeiro entregável real).
4. US3 → fora do domínio.
5. US4 → aviso amarelo.
6. US5 → variantes e uso severo.
7. Polish → lint, quickstart.

---

## Notes

- [P] = arquivos diferentes, sem dependência pendente.
- Commits na `main` ao fim de cada fase ou grupo lógico, com testes verdes.
- Nenhuma tarefa lê ou edita o arquivo de propriedades local.
