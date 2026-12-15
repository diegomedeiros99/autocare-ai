# Data Model: Triagem de sintomas

**Feature**: [spec.md](spec.md) | **Data**: 2026-12-14

Nomes do domínio em português (constituição). Pacote `br.com.autocare.domain` salvo indicação.

## Entrada

### Modelo (enum)

| Valor  | Rótulo na tela        | Valor em `aplica_a.modelo` |
|--------|-----------------------|----------------------------|
| `ONIX` | "Onix 1.0 2020-2024"  | `"Onix 1.0 2020-2024"`     |
| `OUTRO`| "Outro" (padrão)      | nenhum registro            |

### Consulta

| Campo        | Tipo     | Regra                                                    |
|--------------|----------|----------------------------------------------------------|
| `modelo`     | Modelo   | padrão `OUTRO` (FR-001)                                  |
| `usoSevero`  | Boolean  | padrão `false` (FR-002)                                  |
| `sintoma`    | String   | `trim()` não vazio; senão Consultar desabilitado (FR-003)|

## Base técnica (`app/src/main/assets/base_tecnica.json`)

### RegistroBase

| Campo        | Tipo            | Observação                                              |
|--------------|-----------------|---------------------------------------------------------|
| `id`         | String          | ex.: `freios-01`                                        |
| `grupo`      | String          | assunto; variantes do mesmo assunto compartilham o grupo|
| `camada`     | Camada          | `especifica` / `perfil` / `generica`                    |
| `sistema`    | String          | uma das 6 chaves de sistema do Decisions, sem `fora_de_escopo` |
| `aplicaA`    | AplicaA         | `modelo: String?`, `usoSevero: Boolean?`; `null` = qualquer |
| `sintoma`    | String          |                                                          |
| `causas`     | List<String>    |                                                          |
| `orientacao` | String          | texto curado; usado sem geração no alerta vermelho (R5) |
| `urgencia`   | String          | informativo; a tela usa a urgência do Decisions         |
| `critico`    | Boolean         | um dos sinais de alerta vermelho (FR-010)               |
| `fonte`      | String          | exibida no selo                                         |
| `embedding`  | FloatArray(768) | vetor do documento                                      |

Validação ao carregar: 768 dimensões em todos; todo `grupo` tem ao menos um `generica`
(premissa da spec); `sistema` dentro das 6 chaves. Falha de validação = erro de inicialização visível nos testes.

### Camada (enum)

`ESPECIFICA` (rótulo "Específica"), `PERFIL` ("Perfil"), `GENERICA` ("Genérica").
Ordem de preferência: ESPECIFICA > PERFIL > GENERICA.

### Compatibilidade (FR-009)

Um registro é compatível com a consulta quando:
`(aplicaA.modelo == null || aplicaA.modelo == consulta.modelo.valorBase) &&
(aplicaA.usoSevero == null || aplicaA.usoSevero == consulta.usoSevero)`.

Tabela esperada para o grupo `troca_oleo` (SC-005):

| Modelo | Uso severo | Registro escolhido        | Nota de uso severo         |
|--------|------------|---------------------------|----------------------------|
| OUTRO  | não        | lubrificacao-02 (Genérica)| não                        |
| OUTRO  | sim        | lubrificacao-04 (Perfil)  | não (o escolhido já é Perfil) |
| ONIX   | não        | lubrificacao-05 (Específica) | não                     |
| ONIX   | sim        | lubrificacao-05 (Específica) | sim, de lubrificacao-04 |

## Classificação (resposta do Decisions)

### Classificacao

| Campo               | Tipo                 | Origem no JSON                                  |
|---------------------|----------------------|-------------------------------------------------|
| `sistema`           | String               | `answers.sistema.choice`; uma das 7 chaves: freios, arrefecimento, lubrificacao, motor_ignicao, direcao_suspensao, eletrica_bateria, fora_de_escopo (outra = erro) |
| `confiancaSistema`  | Double               | `answers.sistema.confidence`                    |
| `probSistemas`      | Map<String, Double>  | `answers.sistema.probabilities`                 |
| `urgencia`          | NivelUrgencia        | argmax de `answers.urgencia.probabilities` + `legend` |
| `bloqueioOficina`   | Double               | `answers.bloqueio_oficina.noul` (**nunca** `confidence`) |

### NivelUrgencia

`nome: String` (texto da `legend`, ex.: "Crítica"), `indice: Int`, `probabilidade: Double`.

## Resultado

### Recuperacao (saída do Retriever)

| Campo          | Tipo           | Observação                                         |
|----------------|----------------|----------------------------------------------------|
| `melhor`       | RegistroBase   | maior cosseno na base inteira                      |
| `similaridade` | Double         | cosseno do melhor                                  |
| `escolhido`    | RegistroBase   | variante mais específica compatível do grupo       |
| `notaUsoSevero`| NotaUsoSevero? | FR-009a                                            |

Se `similaridade < LIMIAR_SIMILARIDADE`: o Retriever devolve `null` (sem correspondência, sem
registro) e a triagem termina em `SemInformacao`.

### NotaUsoSevero

`texto` (= `orientacao` do registro de Perfil), `fonte` (= `fonte` do registro de Perfil).

### ResultadoTriagem (sealed)

| Variante            | Conteúdo                                                                 | Quando |
|---------------------|--------------------------------------------------------------------------|--------|
| `ForaDeEscopo`      | —                                                                        | FR-005 |
| `Respondido`        | classificacao, alertaVermelho, avisoAmarelo, registro (camada, fonte), notaUsoSevero?, resposta: Resposta | fluxo completo |
| `SemInformacao`     | classificacao, alertaVermelho, avisoAmarelo                              | FR-017 |
| `Erro`              | etapa (CLASSIFICACAO, BUSCA, GERACAO), classificacao?, alertaVermelho, avisoAmarelo | falha de rede/serviço |

### Resposta (sealed)

`Gerada(texto)` · `NaoConstaNaBase` (marcador `SEM_INFORMACAO`, R6; a tela mostra a mensagem
fixa com sugestão de oficina) · `Seguranca(orientacao, causas)` (alerta vermelho, sem geração,
R5).

`SemInformacao` também é exibido com a mensagem fixa que sugere procurar uma oficina
(Princípio II).

## Regras (ActionMap)

| Regra | Entrada | Saída |
|-------|---------|-------|
| `encerraForaDeEscopo` | sistema, confiança | `sistema == "fora_de_escopo" && confiança >= 0.6`; prevalece sobre os alertas |
| `alertaPorClassificacao` | noul, sistema, confiança | `noul >= 0.5 || (sistema in SISTEMAS_CRITICOS && confiança >= 0.6)` |
| `avisoAmarelo` | confiança do sistema | `confiança < 0.6` |
| `alertaVermelho` | classificação, registro? | `alertaPorClassificacao || registro?.critico == true` |

Constantes: `LIMIAR_FORA_DE_ESCOPO = 0.6`, `LIMIAR_CONFIANCA = 0.6`, `LIMIAR_BLOQUEIO = 0.5`,
`LIMIAR_SISTEMA_CRITICO = 0.6`, `SISTEMAS_CRITICOS = {freios, direcao_suspensao,
arrefecimento}` (constituição v1.1.0, Princípio I), `LIMIAR_SIMILARIDADE` (calibrado, R4).

## Estado da tela (ConsultaUiState, pacote `ui`)

| Campo          | Tipo                | Observação                                  |
|----------------|---------------------|---------------------------------------------|
| `modelo`       | Modelo              |                                             |
| `usoSevero`    | Boolean             |                                             |
| `sintoma`      | String              |                                             |
| `carregando`   | Boolean             | FR-016; desabilita Consultar                |
| `podeConsultar`| Boolean (derivado)  | `!carregando && sintoma.isNotBlank()`       |
| `resultado`    | ResultadoTriagem?   | nova consulta substitui o anterior          |
| `ajudaAberta`  | Boolean             | diálogo das condições de uso severo         |

Transições: `Ocioso → Carregando → (ForaDeEscopo | Respondido | SemInformacao | Erro)`;
qualquer estado final + Consultar → `Carregando` (resultado anterior limpo).
