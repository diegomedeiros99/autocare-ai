# AutoCare AI

App Android de triagem de sintomas automotivos. O usuário descreve o que o carro está apresentando; o app classifica o sintoma com o Gemini Decisions (sistema e urgência), busca o trecho mais próximo numa base técnica por similaridade de embeddings (RAG) e gera uma resposta curta que cita a fonte e a camada (Específica, Perfil ou Genérica). Sintomas graves (freios, direção, superaquecimento) disparam um alerta vermelho, sem sugestão de reparo caseiro.

## Telas do app

<table>
  <tr>
    <td align="center"><img src="docs/imagens/tela-onix-especifica.png" width="220" alt="Resposta da camada Específica para o Onix"><br>Resposta da camada Específica (manual do Onix)</td>
    <td align="center"><img src="docs/imagens/tela-uso-severo.png" width="220" alt="Resposta com nota de uso severo"><br>Uso severo ligado: nota extra com a fonte</td>
    <td align="center"><img src="docs/imagens/tela-alerta-freio.png" width="220" alt="Alerta vermelho de freio"><br>Alerta vermelho: sintoma de freio</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/imagens/tela-aviso-amarelo.png" width="220" alt="Aviso amarelo pedindo mais detalhes"><br>Aviso amarelo: sintoma vago, pede detalhes</td>
    <td align="center"><img src="docs/imagens/tela-fora-escopo.png" width="220" alt="Pergunta fora de escopo"><br>Pergunta fora de escopo</td>
    <td></td>
  </tr>
</table>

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

<img src="docs/imagens/relatorio-testes.png" width="600" alt="Relatório dos testes unitários: 87 testes, 0 falhas"><br>
Relatório dos testes unitários: 87 testes, 0 falhas.

## Limitação conhecida

A calibração do limiar de similaridade não incluiu frases vagas. Para "barulho estranho", o app recupera o registro `freios-01` com similaridade 0,7407, só 0,0007 acima do limiar de 0,74. Por isso mostra "Sistema não identificado" com conteúdo de freio (tela do aviso amarelo acima). O resultado é seguro, porque encaminha à oficina, mas a correspondência é fraca. Detalhes e trabalho futuro na seção R4 de [`specs/001-triagem-sintomas/research.md`](specs/001-triagem-sintomas/research.md).

## Vídeo de apresentação

[Assista no YouTube](https://youtu.be/TSzJyPN_NeA)
