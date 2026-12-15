# Research: Triagem de sintomas em uma tela

**Feature**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md) | **Data**: 2026-12-14

Fontes externas consultadas via MCP Context7 (biblioteca `/websites/ai_google_dev_gemini-api`,
documentação oficial em ai.google.dev, consultada em 2026-12-14) e via MCP Stitch (projeto
"AutoCare AI Diagnostic Assistant", 5 telas em tema claro).

## R1. Modelo Gemini Flash-Lite para geração de texto

- **Decision** (revista em 2026-12-15, [ADR 0007](../../docs/decisions/0007-geracao-gemini-3-5-flash-lite.md)):
  `gemini-3.5-flash-lite`, endpoint
  `POST https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent`,
  header `x-goog-api-key`. Usar `systemInstruction` para as regras de ancoragem e
  `generationConfig.thinkingConfig.thinkingLevel = "low"` (aceito pelo modelo; o padrão dele é
  `minimal`).
- **Rationale**: a tarefa é curta e ancorada num trecho, sem raciocínio profundo, o caso de uso
  que a documentação indica para o Flash-Lite ("low-cost, high-volume tasks"). ID confirmado via
  Context7 nas páginas oficiais "Gemini 3.5 Flash-Lite" (versão estável `gemini-3.5-flash-lite`,
  GA em 21/07/2026) e "Thinking" (níveis `minimal`, `low`, `medium`, `high`).
- **Histórico**: a decisão inicial (2026-12-14) era o `gemini-3.8-flash`. No teste no emulador
  ele devolveu HTTP 503 (alta demanda) e esgotou a cota gratuita de 20 requisições por dia
  (HTTP 429). Na conta do usuário, o 3.5 Flash-Lite tem 15 RPM e 500 RPD.
- **Alternatives considered**: `gemini-3.8-flash` (acima); `gemini-3.1-flash-lite` (alternativa
  indicada pelo usuário caso o 3.5 não estivesse disponível; não foi necessária). Sem fallback
  automático entre modelos. O nome fica numa constante única em `data/` para troca fácil.

## R2. Endpoint REST de embeddings

- **Decision**:
  `POST https://generativelanguage.googleapis.com/v1beta/models/gemini-embedding-2:embedContent`
  com corpo `{"content":{"parts":[{"text":"task: search result | query: {sintoma}"}]},
  "output_dimensionality":768}`; o vetor vem em `embedding.values`.
- **Rationale**: confirmado na página Embeddings. O `gemini-embedding-2` não aceita `task_type`:
  a tarefa vai no texto, com o prefixo de consulta "task: search result | query:". Os documentos
  da base foram vetorizados por `scripts/gerar_embeddings.py` com o mesmo modelo, 768 dimensões e
  o formato de documento "title: {sistema} | text: {sintoma}. Causas: ...", então estão no mesmo
  espaço.
- **Normalização**: o `-2` normaliza automaticamente dimensões menores que 3072. Mesmo assim o
  Retriever calcula o cosseno completo (divide pelas normas): custa pouco e não depende dessa
  garantia.
- **Alternatives considered**: `gemini-embedding-001` (espaço incompatível com a base; exigiria
  revetorizar); SDK Java `com.google.genai` (dependência extra; o projeto já padroniza OkHttp).

## R3. Gemini Decisions

- **Decision**: `POST https://generativelanguage.googleapis.com/v1beta/decisions`, modelo
  `gemini-decision-1`, perguntas `sistema` (choice), `urgencia` (score) e `bloqueio_oficina`
  (noul) numa única chamada, exatamente como em `docs/exemplos/decisions_referencia.md`.
- **Parsing**: ler mapas por chave (ordem não garantida); chaves de `legend`/`probabilities` do
  score são strings. Urgência exibida = argmax de `probabilities` mapeado por `legend`, nunca
  `score`. Bloqueio = campo `noul`, nunca `confidence`. Validado contra
  `docs/exemplos/decisions_resposta.json` num teste com o JSON real.

## R4. Limiar mínimo de similaridade (FR-017)

- **Decision**: o valor é medido antes de implementar o Retriever, pela tarefa de calibração:
  `scripts/calibrar_similaridade.py` roda sintomas de teste dentro da base (paráfrases dos 17
  registros) e fora dela (temas automotivos sem registro, como ar-condicionado, vidro elétrico,
  som do rádio), gera o embedding de consulta com o mesmo formato do app e imprime a similaridade
  do melhor registro de cada um. O limiar fica entre o pior caso "dentro" e o melhor caso "fora";
  valor e justificativa são registrados neste arquivo (seção R4, "Resultado") e numa constante
  `LIMIAR_SIMILARIDADE` em `domain/`.
- **Rationale**: decisão do usuário (P2 = C): número vem de medição, não de chute.
- **Até a calibração**: o Retriever recebe o limiar por parâmetro; os testes usam valores fixos.
- **Resultado** (2026-12-15, `scripts/calibrar_similaridade.py`, 17 sintomas "dentro" e 10
  "fora"): **`LIMIAR_SIMILARIDADE = 0.74`**.

  | Grupo de teste | Faixa de similaridade do melhor registro | Extremo |
  |----------------|------------------------------------------|---------|
  | dentro (17)    | 0,7801 a 0,8534                          | menor: "a água do radiador some e não vejo vazamento" → arrefecimento-02, 0,7801 |
  | fora (10)      | 0,5613 a 0,6964                          | maior: "o farol do carro está queimado" → eletrica_bateria-02, 0,6964 |

  | Tipo   | Sintoma de teste                                        | Melhor registro      | Similaridade |
  |--------|---------------------------------------------------------|----------------------|--------------|
  | dentro | chiado agudo quando piso no freio                       | freios-01            | 0,7998 |
  | dentro | o pedal do freio está afundando e mole                  | freios-02            | 0,7931 |
  | dentro | o volante treme quando eu freio                         | freios-03            | 0,7950 |
  | dentro | o marcador de temperatura do motor está subindo muito   | arrefecimento-01     | 0,8025 |
  | dentro | a água do radiador some e não vejo vazamento            | arrefecimento-02     | 0,7801 |
  | dentro | acendeu a luz do óleo no painel                         | lubrificacao-01      | 0,7895 |
  | dentro | passou do prazo de trocar o óleo                        | lubrificacao-04 (esperado lubrificacao-02) | 0,8011 |
  | dentro | tem mancha de óleo no chão da garagem embaixo do carro  | lubrificacao-03      | 0,7843 |
  | dentro | troca de óleo atrasada e eu rodo muito em trânsito pesado | lubrificacao-04    | 0,8004 |
  | dentro | passou do prazo de trocar o óleo do meu Onix            | lubrificacao-05      | 0,8192 |
  | dentro | de manhã cedo o carro custa a pegar                     | motor_ignicao-01     | 0,8050 |
  | dentro | o motor engasga quando eu acelero                       | motor_ignicao-02     | 0,8337 |
  | dentro | luz da injeção acendeu no painel                        | motor_ignicao-03     | 0,8000 |
  | dentro | barulho de pancada na suspensão ao passar em buraco     | direcao_suspensao-01 | 0,8239 |
  | dentro | o carro está puxando para a direita                     | direcao_suspensao-02 | 0,8134 |
  | dentro | o motor de partida gira bem devagar ao dar a partida    | eletrica_bateria-01  | 0,8534 |
  | dentro | a luz da bateria acende com o carro andando             | eletrica_bateria-02  | 0,8307 |
  | fora   | o ar-condicionado não está gelando                      | arrefecimento-01     | 0,6709 |
  | fora   | o vidro elétrico da porta travou                        | eletrica_bateria-01  | 0,6416 |
  | fora   | o rádio do carro está sem som                           | freios-01            | 0,6372 |
  | fora   | o pneu furou na estrada                                 | direcao_suspensao-01 | 0,6562 |
  | fora   | a trava elétrica das portas não funciona                | eletrica_bateria-01  | 0,6436 |
  | fora   | o limpador de para-brisa parou de funcionar             | freios-01            | 0,6154 |
  | fora   | o farol do carro está queimado                          | eletrica_bateria-02  | 0,6964 |
  | fora   | a buzina não toca                                       | direcao_suspensao-01 | 0,6411 |
  | fora   | qual a receita de bolo de cenoura                       | lubrificacao-05      | 0,5613 |
  | fora   | como vai estar a previsão do tempo amanhã               | motor_ignicao-01     | 0,5700 |

  - **Justificativa**: as faixas não se sobrepõem (menor "dentro" 0,7801 > maior "fora"
    0,6964). O ponto médio é 0,7383, arredondado para 0,74 por decisão do usuário. A margem fica
    em cerca de 0,04 para cada lado.
  - **Observação**: o caso "passou do prazo de trocar o óleo" recuperou lubrificacao-04 (Perfil)
    em vez de lubrificacao-02 (Genérica). As duas são variantes do mesmo grupo `troca_oleo`. Isso
    não é erro de recuperação: o Retriever troca o melhor registro pela variante compatível do
    grupo conforme modelo e uso severo (ADR 0002, data-model.md "Compatibilidade"), e com
    OUTRO/sem uso severo o escolhido volta a ser lubrificacao-02.
  - Constante em `app/src/main/java/br/com/autocare/domain/LimiarSimilaridade.kt`.

- **Limitação conhecida (2026-12-15)**: a calibração não incluiu frases vagas. O caso
  "barulho estranho" (Outro, sem uso severo) foi classificado `fora_de_escopo` 0,4886 (seguiu o
  fluxo), com `noul` 0,4255, e recuperou freios-01 com similaridade **0,7407**, só 0,0007 acima
  do limiar. Como freios-01 é `critico`, o alerta vermelho disparou pela tag do registro. O
  resultado é seguro (encaminha à oficina, Princípio I), mas a correspondência é fraca. Decisão
  do usuário: manter a regra e o limiar 0,74, ajustar só a exibição (spec FR-014a e FR-014b).
- **Trabalho futuro**: acrescentar ao `scripts/calibrar_similaridade.py` um grupo de frases
  vagas (ex.: "barulho estranho", "o carro está esquisito", "fazendo um som diferente"), medir
  onde caem em relação ao limiar e decidir se o limiar ou o tratamento desses casos muda.

## R5. Conteúdo da resposta com alerta vermelho (FR-012)

- **Decision**: com alerta vermelho ativo, o app **não chama** o Gemini Flash-Lite. A resposta exibida
  é montada de forma determinística: texto fixo de encaminhamento à oficina (string do app) +
  `orientacao` do registro escolhido + `causas` do registro, com selo e fonte.
- **Rationale**: FR-012 exige que nenhuma sugestão de reparo caseiro apareça "independentemente
  do que o texto gerado disser". Filtrar texto gerado não é verificável por teste; não gerar é.
  As `orientacao` da base são curadas e todas encaminham à oficina (conferido nos 17 registros).
  Atende também ao Princípio III (só conteúdo da base) e reduz latência no caso mais urgente.
- **Alternatives considered**: (a) chamar o Flash com instrução "não sugira reparo": depende do
  modelo obedecer, não testável; (b) chamar e filtrar palavras-chave: frágil.

## R6. Ancoragem e "sem informação" no Gemini Flash-Lite (FR-011)

- **Decision**: `systemInstruction` com as regras (responder em português, só com base no trecho,
  sem conhecimento externo, sem reparo caseiro em freios/direção/superaquecimento); o trecho vai
  no `contents` delimitado (sintoma, causas, orientação, fonte do registro) junto com a pergunta.
  Se a resposta não estiver no trecho, o modelo deve devolver exatamente `SEM_INFORMACAO`; o app
  troca esse marcador pela mensagem fixa "Não há essa informação na base técnica. Procure uma
  oficina para avaliar o veículo." (string do app; Princípio II), mantendo o selo do registro
  consultado. A mesma mensagem vale para `SemInformacao` (FR-017), sem selo.
- **Rationale**: o marcador torna o caso "sem informação" detectável e testável no app, em vez de
  depender da redação do modelo.

## R7. Nota de uso severo (FR-009a)

- **Decision**: quando uso severo está marcado, o registro escolhido não é de Perfil e o grupo tem
  variante de Perfil compatível, a nota exibe a `orientacao` dessa variante (que é a lista de
  condições de uso severo) com a `fonte` dela. Nenhum texto é inventado.
- **Divergência com o Stitch**: a tela "Uso Severo" mostra selo "Perfil" com Onix selecionado e
  uma nota com "5.000 km ou 6 meses". A spec prevalece: com Onix o selo é "Específica", e o texto
  da nota vem do registro de Perfil (o manual não traz intervalo diferente para uso severo).

## R8. Referência visual (Stitch)

- **Decision**: seguir só o layout das telas em tema claro: barra superior com ícone e título;
  card do formulário (chips de modelo, switch "Uso severo" com ícone de ajuda, campo de sintoma,
  botão Consultar de largura total); banners de alerta (vermelho) e aviso (amarelo) como cards
  com ícone; card de resultado com chips (sistema, confiança), faixa de urgência com
  probabilidade, bloco de resposta, nota de uso severo e rodapé com selo da camada e fonte.
- **Paleta**: neutra, tirada dos tokens do Stitch: superfície `#F9F9FA`, cards `#FFFFFF`, borda
  `#C6C6C7`, texto `#1A1C1D`/`#454748`, primário neutro `#1A1C1D`. Vermelho só no alerta
  crítico (`#BA1A1A` / container `#FFDAD6` / texto `#93000A`); amarelo só no aviso (`#945400` /
  container `#FFF0C2` / texto `#4D2800`). O tema dinâmico (Material You) é desligado para manter
  essas cores.
- **Tipografia**: fonte do sistema com a escala do Material 3. As fontes do Stitch (Blinker,
  Geist) não entram: exigiriam arquivos de fonte ou fontes baixáveis só por estética.
- **Ícones**: poucos vetores (info, warning, emergency, menu_book, directions_car, search)
  importados como Vector Drawables do Material Symbols. Não usar
  `material-icons-extended` (sem manutenção; constituição proíbe biblioteca depreciada).
- **Textos**: nenhum texto de exemplo das telas vai para o código. Rótulos fixos vêm da spec
  ("Uso severo", "Consultar", condições de uso severo); o conteúdo vem da base e das APIs.
- **Divergências em que a spec prevalece**:
  - "Fora de Escopo" mostra urgência e selo → FR-015: só a mensagem de fora do domínio.
  - "Uso Severo" mostra selo Perfil com Onix → FR-009/009a: Específica + nota.
  - Chips de confiança "Alta/Baixa" e "Sistema: Indefinido", "Urgência: Indeterminada" →
    FR-014: nome do sistema com porcentagem e nível mais provável com probabilidade.
  - Selo mostra só a camada → FR-014: camada **e** fonte.
  - Alerta crítico com "pare imediatamente e acione guincho" genérico → texto fixo próprio do app
    (encaminhamento à oficina) + orientação do registro (R5).
  - Badge de versão "v2.4" no topo → não entra.

## R9. Dependências novas

- **Decision**: adicionar em `gradle/libs.versions.toml`: OkHttp; kotlinx-serialization-json +
  plugin `org.jetbrains.kotlin.plugin.serialization` (versão = `kotlin`);
  `androidx.lifecycle:lifecycle-viewmodel-compose` (versão = `lifecycleRuntimeKtx`);
  `kotlinx-coroutines-test` (só testes); `okhttp` `mockwebserver` (só testes dos clientes).
  Versões estáveis atuais confirmadas via Context7 na tarefa de setup.
- **Rationale**: stack fixada na constituição. Sem Hilt: `ConsultaViewModel` é criado por
  `viewModelFactory { initializer { ... } }` com as dependências montadas à mão em `MainActivity`.

## R10. Onde ficam as interfaces

- **Decision**: interfaces dos clientes (`DecisionsClient`, `EmbeddingClient`, `GeminiClient`) em
  `domain/`; implementações OkHttp em `data/`. A orquestração do fluxo (FR-004 a FR-017) fica numa
  classe de domínio `Triagem`, que recebe as interfaces e o `Retriever`.
- **Rationale**: o domínio não depende de rede nem de Android; o fluxo inteiro (ordem das
  chamadas, "nenhuma outra chamada" de FR-005/SC-003, alertas) é testável na JVM com fakes. O
  `ConsultaViewModel` só converte `ResultadoTriagem` em estado de tela.
