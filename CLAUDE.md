# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

# AutoCare AI

## Contexto de negócio
App Android de triagem de sintomas automotivos. O usuário descreve um sintoma; o app classifica (Gemini Decisions), busca na base técnica (RAG) e responde citando a fonte.

## Stack e arquitetura
Kotlin, Jetpack Compose, ViewModel + StateFlow, OkHttp, kotlinx.serialization. MVVM simples. Sem Hilt, Room ou Navigation.
Pacotes (sob `br.com.autocare`):
- `domain/`: `Triagem` (orquestra classificar → buscar → responder), `ActionMap` (alerta vermelho, aviso amarelo, fora de escopo), `Retriever` (cosseno + troca de variante + nota de uso severo), `Modelos.kt`, interfaces `DecisionsClient`/`EmbeddingClient`/`GeminiClient` em `Clientes.kt`, `LIMIAR_SIMILARIDADE = 0.74` (calibrado, research.md R4).
- `data/`: `GeminiHttp` (timeouts, novas tentativas, chave mascarada nos logs), clientes HTTP das 3 APIs, `BaseTecnicaLoader`.
- `ui/`: `ConsultaScreen`, `ConsultaViewModel`, `Apresentacao` (regras de exibição testáveis).
Dependências montadas à mão em `MainActivity`. Fakes dos clientes em `app/src/test/.../fakes/Fakes.kt`.
Modelos: `gemini-decision-1`, `gemini-embedding-2` (768 dim.), `gemini-3.5-flash-lite` (ADR 0007).

Versões e dependências ficam em `gradle/libs.versions.toml`; adicione bibliotecas lá e referencie via `libs.*`. minSdk 26, compileSdk/targetSdk 37, Java 11.

## Padrões
Nomes em português para o domínio (sintoma, sistema, urgencia).
Toda regra nova em `domain/` ganha teste em `app/src/test`.
Ao aplicar a skill testing-setup: sem Hilt (fakes passados à mão pelas interfaces), sem testes de tela por screenshot (o plugin é depreciado no AGP 9.4.1) e foco em testes unitários JVM do `domain/`.

## Restrições
- Nunca sugerir reparo caseiro em freios, direção ou superaquecimento.
- Toda resposta cita a camada (Específica, Perfil, Genérica).
- Nunca ler ou editar local\.properties. Nada de bibliotecas depreciadas.
- A chave da API vem só de `BuildConfig.GEMINI_API_KEY` (gerada em `app/build.gradle.kts`); nunca escrever chave no código.

## Comandos
No Windows, use `gradlew.bat` (PowerShell) ou `./gradlew` (Git Bash).

```bash
./gradlew :app:assembleDebug              # build debug
./gradlew testDebugUnitTest               # testes unitários (JVM)
./gradlew testDebugUnitTest --tests "br.com.autocare.domain.ActionMapTest"   # uma classe
./gradlew testDebugUnitTest --tests "br.com.autocare.domain.TriagemTest.*fora*"  # métodos por padrão
./gradlew :app:connectedDebugAndroidTest  # testes instrumentados (precisa de dispositivo)
./gradlew :app:lintDebug                  # Android Lint
```

## Hooks do projeto
- `.claude/hooks/protege_segredos.py` (PreToolUse) bloqueia qualquer chamada de ferramenta cujo input contenha o nome do arquivo de propriedades local ou a extensão de arquivos env (ponto + `env`), inclusive escritas cujo conteúdo cite esses nomes. Não contornar. Ao citar esses nomes em texto escrito por ferramenta, escape o ponto (`local\.properties`).
- `.claude/hooks/log_prompts.py` (UserPromptSubmit) anexa cada prompt a `docs/prompt_history.txt`.

## Fluxo Spec Kit
Skills `speckit-*` (specify → clarify → plan → tasks → analyze → implement), com scripts em `.specify/scripts/powershell/`. A constituição (`.specify/memory/constitution.md`, v1.1.0) define os 5 princípios inegociáveis, a stack e os portões de qualidade; consulte-a antes de planejar features.

## Comportamento
Ser direto. Após mudar `domain/`, rodar `./gradlew testDebugUnitTest`.
