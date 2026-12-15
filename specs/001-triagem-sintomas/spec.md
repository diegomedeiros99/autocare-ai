# Feature Specification: Triagem de sintomas em uma tela

**Feature Branch**: `001-triagem-sintomas` (trabalho direto na `main`)

**Created**: 2026-12-14

**Status**: Draft

**Input**: User description: "AutoCare AI. Uma tela. O usuário escolhe o modelo (\"Onix 1.0
2020-2024\" ou \"Outro\"), marca \"uso severo\" se quiser (com um ícone de ajuda que lista as
condições de uso severo do manual), digita um sintoma e toca em Consultar. Fluxo: classificação
(sistema, urgência, bloqueio_oficina) numa única chamada; fora de escopo encerra; noul >= 0,5 gera
alerta vermelho; confiança do sistema < 0,6 gera aviso amarelo; busca por similaridade na base
técnica com troca pela variante mais específica; registro crítico também gera alerta vermelho;
resposta gerada só a partir do trecho recuperado. A tela mostra sistema e confiança, urgência,
alertas, resposta e selo da camada com a fonte. No alerta vermelho, nenhuma sugestão de reparo
caseiro."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Consultar um sintoma e receber orientação com fonte (Priority: P1)

O motorista abre o app, escolhe o modelo do carro ("Onix 1.0 2020-2024" ou "Outro"), digita o
sintoma (ex.: "a luz da injeção acendeu") e toca em Consultar. O app mostra o sistema afetado com
a confiança, a urgência mais provável com a probabilidade, uma resposta baseada só na base técnica
e um selo com a camada (Específica, Perfil ou Genérica) e a fonte do trecho usado.

**Why this priority**: é o valor central do app; sem isso não há produto.

**Independent Test**: com os serviços externos substituídos por respostas fixas, digitar um
sintoma não crítico e de alta confiança e conferir que todos os campos da tela aparecem
preenchidos, com selo de camada e fonte.

**Acceptance Scenarios**:

1. **Given** modelo "Outro" e uso severo desmarcado, **When** o usuário consulta "luz da injeção
   acesa" e a classificação devolve sistema `motor_ignicao` com confiança 0,92, `noul` 0,10,
   **Then** a tela mostra "Motor e ignição — 92%", a urgência mais provável com a probabilidade,
   a resposta e o selo "Genérica" com a fonte do registro, sem alertas.
2. **Given** a classificação de urgência com probabilidades {Baixa 0,00; Média 0,04; Alta 0,39;
   Crítica 0,57}, **When** o resultado é exibido, **Then** a urgência mostrada é "Crítica — 57%"
   (nível mais provável), e não o valor esperado.
3. **Given** o trecho recuperado não contém a resposta ao que foi perguntado, **When** a resposta
   é gerada, **Then** o app informa que não há essa informação na base e sugere procurar uma
   oficina, ainda mostrando o selo do registro consultado.

---

### User Story 2 - Alerta vermelho para sintoma crítico (Priority: P1)

Quando o sintoma envolve risco à segurança, o app mostra um alerta vermelho mandando levar o carro
à oficina e não exibe nenhuma sugestão de reparo caseiro.

**Why this priority**: é o Princípio I da constituição (segurança primeiro); inegociável.

**Independent Test**: com respostas fixas, provocar cada um dos três sinais separadamente
(`noul`, registro crítico, sistema crítico) e conferir que o alerta aparece e que nenhuma resposta
é gerada.

**Acceptance Scenarios**:

1. **Given** a classificação devolve `bloqueio_oficina` com `noul` 0,98, **When** a consulta
   termina, **Then** aparece o alerta vermelho.
2. **Given** `noul` 0,12 com `confidence` 0,88 (a confiança é alta, mas P(sim) é baixa),
   **When** a consulta termina e o registro recuperado não é crítico, **Then** não aparece alerta
   vermelho (a decisão usa `noul`, nunca `confidence`).
3. **Given** `noul` 0,20 e o registro recuperado tem `critico = true` (ex.: "Pedal do freio
   baixo"), **When** a consulta termina, **Then** aparece o alerta vermelho.
4. **Given** alerta vermelho ativo, **When** a resposta é exibida, **Then** nenhuma resposta é
   gerada: aparecem o encaminhamento à oficina e a orientação curada e as causas do registro
   escolhido, com selo e fonte; nada de instrução de reparo caseiro.
5. **Given** `noul` exatamente 0,50, **When** a consulta termina, **Then** aparece o alerta
   vermelho (limite inclusivo).
6. **Given** sistema `freios` com confiança 0,90, `noul` 0,40 e nenhum registro acima do limiar
   de similaridade, **When** a consulta termina, **Then** aparece o alerta vermelho (sinal do
   sistema) junto com a mensagem de que não há informação na base.
7. **Given** sistema `arrefecimento` com confiança exatamente 0,60 e `noul` 0,10, **When** a
   consulta termina, **Then** aparece o alerta vermelho (limite inclusivo); com confiança 0,59 e
   registro não crítico, não aparece.

---

### User Story 3 - Pergunta fora do domínio (Priority: P2)

Se o usuário pergunta algo que não é manutenção de veículo (ex.: "qual a capital da França?") e a
classificação tem confiança, o app diz que a pergunta está fora do domínio e para por aí.

**Why this priority**: evita respostas sem base e gasto desnecessário com serviços externos.

**Independent Test**: com respostas fixas, classificar como `fora_de_escopo` com confiança 0,85
e conferir a mensagem e que nenhum outro serviço externo foi chamado.

**Acceptance Scenarios**:

1. **Given** sistema `fora_de_escopo` com confiança 0,85, **When** a consulta termina, **Then**
   a tela mostra a mensagem de fora do domínio e nenhuma busca, nenhuma geração de resposta e
   nenhum alerta acontecem.
2. **Given** sistema `fora_de_escopo` com confiança 0,40, **When** a consulta termina, **Then**
   o fluxo não é encerrado: aparece o aviso amarelo e a busca e a resposta seguem normalmente.
3. **Given** sistema `fora_de_escopo` com confiança exatamente 0,60, **When** a consulta
   termina, **Then** o fluxo é encerrado (limite inclusivo).
4. **Given** sistema `fora_de_escopo` com confiança 0,85 e `noul` 0,90, **When** a consulta
   termina, **Then** o fora de escopo prevalece: só a mensagem de fora do domínio, sem alerta
   vermelho e sem outras chamadas.

---

### User Story 4 - Aviso amarelo para classificação incerta (Priority: P2)

Quando a classificação do sistema tem confiança baixa, o app mostra um aviso amarelo pedindo mais
detalhes (quando ocorre, se há ruído, se acendeu luz no painel) e ainda assim entrega a resposta.

**Why this priority**: melhora a qualidade da próxima consulta sem bloquear o usuário.

**Independent Test**: com respostas fixas, classificar com confiança 0,45 e conferir o aviso e
a resposta exibidos juntos.

**Acceptance Scenarios**:

1. **Given** sistema `freios` com confiança 0,45, **When** a consulta termina, **Then** aparece
   o aviso amarelo com o pedido de detalhes e a resposta também é exibida.
2. **Given** confiança 0,45 e `noul` 0,90, **When** a consulta termina, **Then** aparecem o
   alerta vermelho e o aviso amarelo juntos.

---

### User Story 5 - Resposta adaptada ao modelo e ao uso severo (Priority: P2)

O usuário que dirige um Onix 1.0 2020-2024, ou que marca uso severo, recebe a orientação mais
específica disponível na base para o seu caso. Um ícone de ajuda ao lado de "uso severo" lista as
condições do manual: anda e para no trânsito, trajetos de até 6 km, terra ou areia, táxi ou
similar, carro parado por mais de 2 dias.

**Why this priority**: diferencial do produto (camadas), mas a US1 já entrega valor com a camada
genérica.

**Independent Test**: com a busca devolvendo o grupo "troca de óleo", alternar modelo e uso severo
e conferir qual registro e qual selo aparecem.

**Acceptance Scenarios**:

1. **Given** modelo "Onix 1.0 2020-2024", **When** o melhor registro pertence ao grupo "troca de
   óleo", **Then** a resposta usa o registro de camada Específica do Onix e o selo mostra
   "Específica" com a fonte do manual.
2. **Given** modelo "Outro" e uso severo marcado, **When** o melhor registro pertence ao grupo
   "troca de óleo", **Then** a resposta usa o registro de camada Perfil (uso severo).
3. **Given** modelo "Outro" e uso severo desmarcado, **When** o melhor registro é o de uso
   severo do grupo "troca de óleo", **Then** a resposta é trocada pelo registro Genérico do
   grupo, pois o de Perfil não é compatível.
4. **Given** modelo "Onix 1.0 2020-2024" e uso severo marcado, **When** o melhor registro pertence
   ao grupo "troca de óleo", **Then** a resposta usa o registro Específico do Onix (selo
   "Específica") e, junto, aparece uma nota curta com as condições de uso severo tiradas da
   variante de Perfil do grupo, com a fonte dela (revisada com base no manual, p. 213); o registro principal não é
   trocado.
5. **Given** uso severo marcado e um grupo sem variante de Perfil (ex.: "Pedal do freio baixo"),
   **When** a consulta termina, **Then** nenhuma nota de uso severo aparece.
6. **Given** a tela aberta, **When** o usuário toca no ícone de ajuda de uso severo, **Then**
   aparece a lista das cinco condições.

---

### Edge Cases

- Sintoma vazio ou só com espaços: o botão Consultar fica desabilitado; nenhum serviço é chamado.
- Falha de rede ou erro de um serviço externo em qualquer etapa: o app mostra mensagem de erro
  amigável e permite tentar de novo; não exibe resultado parcial como se fosse completo.
- Se a classificação falhar, nenhuma etapa seguinte é executada.
- Se a classificação deu certo mas a busca ou a geração falhar, os alertas já calculados
  (inclusive o vermelho) continuam visíveis junto com a mensagem de erro.
- Grupo sem nenhuma variante compatível com o modelo e o uso severo: não ocorre, porque todo grupo
  tem um registro Genérico, compatível com qualquer escolha (ver Assumptions). Isso é validado ao
  carregar a base; grupo sem Genérica é erro de carga.
- Similaridade máxima abaixo do mínimo (sintoma sem correspondência real na base, ex.: "o
  ar-condicionado não gela"): o app responde que não há informação na base e sugere procurar
  uma oficina, sem gerar resposta e sem selo de registro (Princípios II e III); os alertas da
  classificação continuam valendo. O valor do mínimo é definido no plano por calibração
  (ver FR-017).
- `fora_de_escopo` com confiança >= 0,6 e sinal de alerta (ex.: `noul` >= 0,5): o fora de escopo
  prevalece; a consulta encerra só com a mensagem de fora do domínio (FR-005, FR-015).
- Usuário toca em Consultar várias vezes: só uma consulta em andamento por vez; o botão fica
  desabilitado enquanto ela corre.
- Nova consulta substitui completamente o resultado anterior (alertas inclusive).

## Requirements *(mandatory)*

### Functional Requirements

**Entrada**

- **FR-001**: A tela MUST oferecer a escolha de modelo entre "Onix 1.0 2020-2024" e "Outro",
  com "Outro" pré-selecionado.
- **FR-002**: A tela MUST oferecer a opção "uso severo", desmarcada por padrão, com um ícone de
  ajuda que lista as cinco condições: anda e para no trânsito; trajetos de até 6 km; terra ou
  areia; táxi ou similar; carro parado por mais de 2 dias.
- **FR-003**: A tela MUST ter um campo de texto para o sintoma e um botão Consultar, desabilitado
  quando o sintoma está vazio ou quando há uma consulta em andamento.

**Fluxo (nesta ordem)**

- **FR-004**: Ao consultar, o sistema MUST classificar o sintoma numa única chamada ao serviço de
  classificação, obtendo três respostas: sistema (escolha entre as categorias da base mais
  `fora_de_escopo`), urgência (escala Baixa, Média, Alta, Crítica) e bloqueio de oficina
  (probabilidade de "sim").
- **FR-005**: Se o sistema classificado for `fora_de_escopo` com confiança >= 0,6, o app MUST
  mostrar a mensagem de fora do domínio e encerrar a consulta sem nenhuma outra chamada a serviço
  externo. Essa regra prevalece sobre os sinais de alerta (FR-006, FR-010a).
- **FR-006**: Se a probabilidade de "sim" de bloqueio de oficina (`noul`) for >= 0,5, o app MUST
  ativar o alerta vermelho. A decisão MUST usar `noul` e MUST NOT usar o campo `confidence`.
- **FR-007**: Se a confiança do sistema for < 0,6 (inclusive `fora_de_escopo` com confiança
  baixa), o app MUST mostrar o aviso amarelo pedindo detalhes (quando ocorre, ruído, luz no
  painel) e MUST continuar o fluxo.
- **FR-008**: O app MUST buscar na base técnica inteira o registro mais semelhante ao sintoma,
  por similaridade semântica.
- **FR-009**: O grupo do registro mais semelhante MUST definir o assunto; o app MUST então usar a
  variante mais específica desse grupo compatível com o modelo e o uso severo escolhidos, na
  ordem Específica, Perfil, Genérica. Uma variante é compatível quando cada condição que ela
  declara (modelo, uso severo) coincide com a escolha do usuário; condição não declarada aceita
  qualquer escolha.
- **FR-009a**: Se uso severo estiver marcado, o registro escolhido não for o de Perfil e o grupo
  tiver variante de Perfil compatível, o app MUST mostrar, junto à resposta, uma nota curta com as
  condições de uso severo dessa variante e a fonte dela, sem trocar o registro principal nem o
  selo. A base MUST NOT ganhar registro novo para isso.
- **FR-010**: Se o registro escolhido tiver `critico = true`, o app MUST ativar o alerta vermelho.
- **FR-010a**: Se o sistema classificado for `freios`, `direcao_suspensao` ou `arrefecimento`
  com confiança >= 0,6, o app MUST ativar o alerta vermelho (constituição v1.1.0, Princípio I).
  Basta um dos três sinais (FR-006, FR-010 ou FR-010a) para o alerta.
- **FR-011**: Sem alerta vermelho, a resposta MUST ser gerada apenas a partir do trecho do
  registro escolhido. Se a resposta à pergunta não estiver no trecho, o app MUST dizer que não há
  essa informação na base e sugerir procurar uma oficina.
- **FR-012**: Com alerta vermelho ativo, a resposta MUST NOT ser gerada: o app MUST exibir o
  encaminhamento à oficina e a orientação curada e as causas do registro escolhido, com selo e
  fonte. Sem registro escolhido (FR-017), exibe o encaminhamento e a mensagem de que não há
  informação na base. Nada de sugestão de reparo caseiro.
- **FR-013**: As decisões de fora de escopo, alerta vermelho, aviso amarelo e escolha de variante
  MUST ser regras do próprio app, determinísticas e cobertas por teste; o gerador de texto MUST
  NOT decidir criticidade.

**Saída**

- **FR-014**: A tela MUST mostrar, salvo as exceções da FR-014a e da FR-014b: sistema com a confiança em porcentagem; urgência como o nível
  mais provável (nome do nível) com a sua probabilidade; alertas ativos; resposta; selo da camada
  (Específica, Perfil ou Genérica) com a fonte do registro usado.
- **FR-014a**: Com alerta vermelho ativo, a tela MUST NOT mostrar a faixa de urgência: o alerta é
  a orientação principal, e um nível baixo ao lado dele confunde (decisão de 2026-12-15, caso
  "barulho estranho").
- **FR-014b**: Quando o sistema classificado for `fora_de_escopo` e a consulta continuar
  (confiança < 0,6, FR-005 e FR-007), a tela MUST mostrar "Sistema não identificado" no lugar do
  nome do sistema com a porcentagem.
- **FR-015**: No encerramento por fora de escopo, a tela MUST mostrar só a mensagem de fora do
  domínio (sem urgência, alertas, selo nem resposta gerada).
- **FR-016**: O app MUST mostrar um indicador de carregamento enquanto a consulta está em
  andamento.

**Relevância mínima**

- **FR-017**: Se a similaridade do registro mais semelhante for menor que um mínimo definido, o
  app MUST responder que não há informação na base e sugerir procurar uma oficina, MUST NOT
  chamar a geração de resposta e MUST NOT exibir selo de registro. O mínimo MUST ser calibrado antes da implementação por um
  script em `scripts/` que roda sintomas de teste dentro e fora da base e imprime a similaridade
  do melhor registro de cada um; o plano registra o valor escolhido e a justificativa.

### Key Entities

- **Consulta**: modelo escolhido, uso severo (sim/não), texto do sintoma.
- **Classificação**: sistema (categoria + confiança + probabilidades), urgência (probabilidade
  por nível, nível mais provável), bloqueio de oficina (`noul`).
- **Registro da base técnica**: id, grupo, camada, sistema, condições de aplicação (modelo, uso
  severo), sintoma, causas, orientação, urgência, crítico, fonte, vetor semântico.
- **Resultado da triagem**: classificação, alerta vermelho (sim/não), aviso amarelo (sim/não),
  registro escolhido (camada e fonte), nota de uso severo (opcional, com fonte), resposta, ou
  então o estado "fora do domínio", "sem informação na base" ou "erro".

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Em 100% dos casos de teste com sinal crítico (`noul` >= 0,5, registro crítico ou
  sistema crítico com confiança >= 0,6), fora do encerramento por fora de escopo, o alerta
  vermelho aparece e nenhuma resposta é gerada.
- **SC-002**: 100% das respostas exibidas (exceto fora do domínio e erro) trazem o selo de camada
  e a fonte.
- **SC-003**: Em 100% dos casos fora do domínio com confiança >= 0,6, nenhuma chamada externa
  além da classificação é feita.
- **SC-004**: O usuário vê o resultado completo em até 10 segundos numa consulta sem novas
  tentativas, medida no emulador com a rede do computador. Novas tentativas após 503, 429 por
  minuto ou timeout podem passar desse tempo e ficam fora da meta.
- **SC-005**: Para cada combinação de modelo e uso severo, o registro escolhido no grupo "troca de
  óleo" corresponde à tabela de variantes esperada (verificável sem rede).
- **SC-006**: Um usuário consegue fazer a primeira consulta em menos de 1 minuto, sem instrução.
- **SC-007**: No conjunto de calibração, nenhum sintoma de fora da base recebe resposta gerada e
  todos os sintomas de dentro da base passam do mínimo.

## Assumptions

- Serviços externos: classificação pelo Gemini Decisions (`gemini-decision-1`), no formato de
  `docs/exemplos/decisions_resposta.json` e `docs/exemplos/decisions_referencia.md`; vetor da
  pergunta pelo `gemini-embedding-2` com 768 dimensões, enviado como
  "task: search result | query: {sintoma}"; resposta textual pelo Gemini Flash-Lite (`gemini-3.5-flash-lite`, ADR 0007). A chave vem só da
  configuração de build (Princípio V).
- A base técnica é `app/src/main/assets/base_tecnica.json`, empacotada no app, com vetores já
  calculados (768 dimensões) no mesmo espaço do serviço de vetores; a busca é feita no aparelho
  por similaridade de cosseno.
- Todo grupo da base tem ao menos um registro Genérico (verdade para os 17 registros atuais).
- As categorias de sistema são as da referência: freios, arrefecimento, lubrificacao,
  motor_ignicao, direcao_suspensao, eletrica_bateria e fora_de_escopo; a tela mostra nomes
  legíveis em português.
- Urgência exibida = nível de maior probabilidade, não o valor esperado (`score`).
- Os limites 0,6 e 0,5 são inclusivos (>=).
- Sem histórico, login ou persistência: cada consulta é independente e o resultado some ao fechar
  o app.
- Uso online: sem conexão, a consulta falha com mensagem de erro.
- O manual não traz intervalo de troca diferente para uso severo no Onix; por isso a nota de uso
  severo (FR-009a) complementa o registro Específico em vez de um registro novo.
- Fora de escopo desta feature: outros modelos de carro, cadastro de veículo, edição da base pelo
  app.
