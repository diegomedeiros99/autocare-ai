# Contrato: tela ConsultaScreen

Uma tela, de cima para baixo (layout das telas claras do Stitch; spec prevalece). Cores conforme
[research.md](../research.md) R8: neutras; vermelho só no alerta; amarelo só no aviso.

| # | Bloco | Visível quando | Conteúdo (origem) |
|---|-------|----------------|-------------------|
| 1 | Barra superior | sempre | ícone de carro + "AutoCare AI" |
| 2 | Alerta vermelho | `alertaVermelho` | ícone + texto fixo de encaminhamento à oficina (string do app) |
| 3 | Card de consulta | sempre | chips "Onix 1.0 2020-2024" / "Outro"; switch "Uso severo" + ícone de ajuda; campo "Sintoma"; botão "Consultar" (desabilitado se `!podeConsultar`) |
| 4 | Indicador de carregamento | `carregando` | progresso no botão ou abaixo dele |
| 5 | Aviso amarelo | `avisoAmarelo` | texto fixo pedindo detalhes: quando ocorre, ruído, luz no painel |
| 6 | Fora do domínio | `ForaDeEscopo` | só a mensagem fixa; nenhum outro bloco de resultado |
| 7 | Card de resultado | `Respondido`, `SemInformacao` | 7a–7e abaixo |
| 7a | Chips | — | nome legível do sistema + confiança em % (Decisions); `fora_de_escopo` que seguiu o fluxo → "Sistema não identificado", sem % (FR-014b) |
| 7b | Urgência | sem `alertaVermelho` (FR-014a) | "Urgência: {legend}" + "{prob}%" (Decisions) |
| 7c | Resposta | — | `Gerada`: texto do Flash; `NaoConstaNaBase`/`SemInformacao`: mensagem fixa "não há informação na base" + sugestão de procurar uma oficina; `Seguranca`: orientação + causas do registro |
| 7d | Nota de uso severo | `notaUsoSevero != null` | texto + fonte do registro de Perfil |
| 7e | Selo | `Respondido` | camada ("Específica"/"Perfil"/"Genérica") + fonte do registro |
| 8 | Erro | `Erro` | mensagem amigável + "Tentar de novo"; blocos 2 e 5 mantidos se já calculados |

Diálogo de ajuda (ícone de 3): lista fixa da spec: anda e para no trânsito; trajetos de até
6 km; terra ou areia; táxi ou similar; carro parado por mais de 2 dias.

Nomes legíveis de sistema: freios → "Freios"; arrefecimento → "Arrefecimento"; lubrificacao →
"Lubrificação"; motor_ignicao → "Motor e ignição"; direcao_suspensao → "Direção e suspensão";
eletrica_bateria → "Elétrica e bateria"; fora_de_escopo (só quando a consulta continua) →
"Sistema não identificado".

Todos os textos fixos ficam em `res/values/strings.xml`. Nenhum texto de exemplo do Stitch é
copiado.
