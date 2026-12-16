# AutoCare AI

App Android de triagem de sintomas automotivos. O usuário descreve o que o carro está apresentando; o app classifica o sintoma com o Gemini Decisions (sistema e urgência), busca o trecho mais próximo numa base técnica por similaridade de embeddings (RAG) e gera uma resposta curta que cita a fonte e a camada (Específica, Perfil ou Genérica). Sintomas graves (freios, direção, superaquecimento) disparam um alerta vermelho, sem sugestão de reparo caseiro.

## Onde está cada conceito da disciplina

| Conceito da disciplina | Onde está no repositório |
|---|---|
| SDD (Spec-Driven Development) | `.specify/` (constituição, templates, scripts) e `specs/001-triagem-sintomas/` (spec, plan, tasks) |
| ADRs | `docs/decisions/` |
| Harness | `CLAUDE.md` |
| Hooks | `.claude/settings.json`, `.claude/hooks/` e `docs/prompt_history.txt` |
| Skills | `.claude/skills/` |
| MCP (Stitch e Context7) | `docs/exemplos/`, além das citações em `specs/001-triagem-sintomas/plan.md` e nos ADRs |
| RAG | `app/src/main/assets/base_tecnica.json` e `scripts/` |
| JEV / Decisions | `notebooks/` |

## Como rodar

1. Abra o projeto no Android Studio.
2. No arquivo de propriedades locais do Gradle, na raiz do projeto (o mesmo que guarda o caminho do SDK e não vai para o Git), adicione a linha:

   ```
   GEMINI_API_KEY=sua_chave_aqui
   ```

3. Rode o app num emulador ou dispositivo, ou gere o APK:

   ```bash
   ./gradlew :app:assembleDebug
   ```

## Como rodar os testes

```bash
./gradlew testDebugUnitTest                # testes unitários (JVM)
./gradlew :app:connectedDebugAndroidTest   # testes instrumentados (precisa de dispositivo)
```

No Windows (PowerShell), use `gradlew.bat` no lugar de `./gradlew`.

## Vídeo de apresentação

[Assista no YouTube](https://youtu.be/TSzJyPN_NeA)
