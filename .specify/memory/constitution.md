# AutoCare AI Constitution

## Core Principles

### I. Segurança Primeiro (INEGOCIÁVEL)

- Sintoma classificado como crítico MUST resultar em encaminhamento para oficina.
- São críticos, no mínimo, sintomas nos sistemas de freios, direção e superaquecimento do motor;
  a lista só cresce por emenda a esta constituição.
- O app MUST NOT sugerir reparo caseiro, improviso ou "dá para rodar assim" para sintoma crítico,
  nem quando o modelo generativo ou a base técnica o fizerem; a regra de domínio prevalece.
- A decisão de criticidade MUST viver em `domain/` (ex.: ActionMap), ser determinística e não
  depender só da saída do modelo.
- A regra de criticidade combina três sinais, e basta um deles para o alerta vermelho: a tag
  `critico` do registro recuperado; o campo `noul` de `bloqueio_oficina` do Gemini Decisions
  (>= 0,5); e o sistema classificado em `freios`, `direcao_suspensao` ou `arrefecimento` com
  confiança >= 0,6. O modelo generativo (Gemini Flash) nunca decide a criticidade.

Justificativa: um conselho errado em freio ou direção pode causar acidente; o custo de
encaminhar a mais é baixo, o de encaminhar a menos é inaceitável.

### II. Resposta Rastreável: Fonte e Camada (INEGOCIÁVEL)

- Toda resposta exibida ao usuário MUST citar a fonte (registro da base técnica) e a camada
  de onde veio: Específica (modelo), Perfil (perfil de veículo) ou Genérica.
- Resposta sem fonte identificável MUST NOT ser exibida como diagnóstico; o app informa que não
  há base suficiente e sugere oficina.

Justificativa: o usuário precisa saber o quanto a orientação vale para o carro dele.

### III. Geração Ancorada na Base Técnica (INEGOCIÁVEL)

- A IA generativa MUST responder apenas com base nos trechos recuperados pelo Retriever (RAG).
- O prompt MUST conter os trechos recuperados e instruir o modelo a recusar o que não estiver
  neles; conhecimento geral do modelo MUST NOT ser apresentado como orientação.
- Se a recuperação não trouxer trechos relevantes, o app MUST NOT chamar a geração livre:
  responde que não encontrou informação e aplica o Princípio I quando couber.

Justificativa: evita alucinação em tema de segurança e mantém o Princípio II verificável.

### IV. Regra de Domínio Testada com Fakes (INEGOCIÁVEL)

- Toda regra nova ou alterada em `domain/` MUST ganhar teste unitário JVM em `app/src/test`.
- Clientes externos (Decisions, Embedding, Gemini) MUST ficar atrás de interfaces; os testes
  usam fakes passados à mão, sem rede, sem Hilt e sem frameworks de injeção.
- `./gradlew testDebugUnitTest` MUST passar antes de qualquer commit que toque `domain/`.
- Os Princípios I a III MUST ter testes que os exercitem (ex.: sintoma de freio nunca gera
  reparo caseiro; resposta sempre traz camada; sem trechos, sem geração).

Justificativa: as garantias de segurança só valem se forem verificadas automaticamente.

### V. Segredos Fora do Código (INEGOCIÁVEL)

- A chave de API MUST ser lida apenas de `BuildConfig.GEMINI_API_KEY`, gerado em
  `app/build.gradle.kts` a partir de configuração local não versionada.
- Nenhuma chave, token ou credencial MUST aparecer em código-fonte, testes, documentação,
  histórico do git ou base técnica.
- Arquivos de configuração local com segredos MUST NOT ser lidos, editados ou commitados por
  ferramentas automatizadas; os hooks do projeto que os protegem MUST NOT ser contornados.

Justificativa: chave vazada em APK ou repositório é comprometida para sempre.

## Stack e Restrições Técnicas

- Linguagem e UI: Kotlin 2.x e Jetpack Compose.
- Arquitetura: MVVM simples com ViewModel e StateFlow. Pacotes sob `br.com.autocare`:
  `data/` (clientes de API), `domain/` (ActionMap, Retriever, regras), `ui/`.
- Rede e serialização: OkHttp e kotlinx.serialization.
- Proibidos: Hilt (ou outro framework de DI), Room, Navigation e qualquer biblioteca depreciada.
  Adotar um deles exige emenda a esta constituição.
- Dependências declaradas em `gradle/libs.versions.toml` e referenciadas via `libs.*`.
- Plataforma: minSdk 26, compileSdk/targetSdk 37, Java 11.
- Nomes do domínio em português (sintoma, sistema, urgencia).

## Fluxo de Desenvolvimento e Portões de Qualidade

- Features seguem o fluxo Spec Kit: specify → clarify → plan → tasks → analyze → implement.
- O "Constitution Check" do plano MUST verificar explicitamente os cinco princípios; qualquer
  violação bloqueia a feature até ser removida ou aprovada por emenda.
- Portões antes do commit: `./gradlew testDebugUnitTest` verde; `./gradlew :app:lintDebug` sem
  erros novos quando houver mudança em UI ou build.
- Foco de testes: unitários JVM do `domain/`; testes de tela por screenshot não são usados.
- Alterações na base técnica (`app/src/main/assets/base_tecnica.json`) MUST preservar fonte e
  camada de cada registro. Preservar significa: a fonte e a camada de um registro MUST NOT ser
  removidas nem ficar vazias. Revisar o texto da fonte é permitido desde que a revisão mantenha a
  referência original (documento e página) e fique registrada na mensagem do commit.

## Governance

- Esta constituição prevalece sobre outras práticas do projeto; `CLAUDE.md` é o guia de
  execução no dia a dia e MUST permanecer coerente com ela.
- Emendas: alteração documentada neste arquivo, com Sync Impact Report, revisão do impacto nos
  artefatos Spec Kit em andamento e atualização de versão e data.
- Versionamento semântico: MAJOR para remoção ou redefinição incompatível de princípio; MINOR
  para princípio ou seção nova ou ampliação material; PATCH para redação e esclarecimentos.
- Conformidade: toda revisão de código e todo `/speckit-analyze` MUST checar os princípios;
  complexidade além da stack definida MUST ser justificada no plano.
- Registro de emendas:
  - 1.1.1 (2026-12-15), PATCH: esclarece "preservar fonte e camada" da base técnica (nunca
    remover nem deixar vazias; revisar o texto da fonte é permitido mantendo documento e página
    de origem e registrando no commit). Motivo: o `/speckit-analyze` da spec 001 apontou como
    possível violação a revisão da fonte de `lubrificacao-04` (commit `1c1a46b`), que manteve a
    referência ao manual do Onix, p. 213. Impacto: nenhum artefato da spec 001 muda de regra.
  - 1.1.0 (2026-12-14), MINOR: Princípio I ganha o 3º sinal de criticidade (sistema em
    `freios`, `direcao_suspensao` ou `arrefecimento` com confiança >= 0,6). Motivo: o
    `/speckit-analyze` da spec 001 mostrou que um sintoma de freio com `noul` < 0,5 e sem
    registro recuperado terminava sem encaminhamento à oficina, contrariando o 2º item do
    Princípio I. Impacto: spec, plano, data-model, contratos e tarefas da spec 001 atualizados.
  - 1.0.0 (2026-12-14): ratificação.

**Version**: 1.1.1 | **Ratified**: 2026-12-14 | **Last Amended**: 2026-12-15
