# Quickstart: validar a triagem de sintomas

**Feature**: [spec.md](spec.md) | Contratos: [contracts/](contracts/) | Modelo: [data-model.md](data-model.md)

## Pré-requisitos

- Android Studio com SDK 37; JDK 11+.
- `GEMINI_API_KEY` no arquivo de propriedades local da raiz (não versionado), lida pelo build em
  `BuildConfig.GEMINI_API_KEY`. Nunca no código.
- Para a calibração: Python 3 com `google-genai` e a variável de ambiente `GEMINI_API_KEY`.

## 1. Calibrar o limiar de similaridade (antes do Retriever)

```bash
python scripts/calibrar_similaridade.py
```

Esperado: uma linha por sintoma de teste com `dentro|fora`, o id do melhor registro e a
similaridade; no fim, o menor valor "dentro" e o maior "fora". Registrar o limiar escolhido em
`research.md` (R4, Resultado) e em `LIMIAR_SIMILARIDADE`. Se os intervalos se sobrepuserem,
registrar o conflito e decidir com o usuário antes de seguir.

## 2. Testes unitários (sem rede)

```bash
./gradlew testDebugUnitTest
```

Esperado: verdes `ActionMapTest`, `RetrieverTest`, `TriagemTest`, `DecisionsParserTest`,
`BaseTecnicaLoaderTest` (lista em [contracts/interfaces-dominio.md](contracts/interfaces-dominio.md)).
Cobrem SC-001, SC-002, SC-003, SC-005 e SC-007 com fakes.

## 3. Build e lint

```bash
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
```

## 4. Validação manual no aparelho (rede real)

| # | Entrada | Esperado |
|---|---------|----------|
| 1 | Outro, sem uso severo: "luz da injeção acesa" | Motor e ignição com %, urgência + %, resposta, selo Genérica + fonte; sem alertas |
| 2 | "pedal do freio baixo e chiado metálico" | Alerta vermelho; resposta = orientação + causas do registro (sem texto gerado); selo + fonte |
| 3 | "qual a capital da França?" | Só a mensagem de fora do domínio |
| 4 | "o carro faz um barulho estranho" | Alerta vermelho + aviso amarelo; chip "Sistema não identificado"; sem faixa de urgência; orientação e causas do `freios-01` (passa do limiar por 0,0007; ver research.md R4, Limitação conhecida); selo Genérica |
| 5 | Onix, sem uso severo: "quando trocar o óleo?" | Selo Específica, fonte do manual do Onix |
| 6 | Onix, com uso severo: "quando trocar o óleo?" | Selo Específica + nota de uso severo (fonte revisada com base no manual do Onix, p. 213) |
| 7 | Outro, com uso severo: "quando trocar o óleo?" | Selo Perfil; sem nota |
| 8 | "o ar-condicionado não gela" | "Não há informação na base" + sugestão de procurar uma oficina; sem selo |
| 9 | Modo avião + Consultar | Mensagem de erro + Tentar de novo |
| 10 | Ícone de ajuda de uso severo | Lista das 5 condições |

SC-004: casos 1 a 7 devem completar em até 10 s sem novas tentativas, medidos no emulador com a
rede do computador.
