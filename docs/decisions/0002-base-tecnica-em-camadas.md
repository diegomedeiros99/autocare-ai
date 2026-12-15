# ADR 0002: Base técnica em camadas com selo de fonte e troca de variante pelo grupo

**Status**: Aceito · **Data**: 2026-12-14 · **Origem**: spec 001 (FR-009, FR-009a, FR-014,
US5), data-model.md ("Compatibilidade"), research.md R7, constituição v1.1.0 (Princípio II)

## Contexto

A mesma dúvida pode ter respostas diferentes conforme o carro e o uso. A troca de óleo é o caso
típico: intervalo genérico, uso severo, ou o intervalo do manual do Onix 1.0 2020-2024. O usuário
precisa saber o quanto a orientação vale para o carro dele, e a constituição exige citar a fonte
e a camada em toda resposta (Princípio II). Uma busca só por similaridade pode devolver uma
variante que não se aplica ao carro do usuário, como a de uso severo para quem não marcou uso
severo.

## Decisão

- **Camadas:** cada registro de `app/src/main/assets/base_tecnica.json` tem `grupo`, `camada`
  (`especifica`, `perfil` ou `generica`), `aplica_a` (`modelo`, `uso_severo`; `null` significa
  qualquer valor) e `fonte`.
- **Busca:** o registro mais semelhante da base inteira define o grupo. Em seguida, o app usa a
  variante mais específica desse grupo que seja compatível com o modelo e o uso severo escolhidos,
  na ordem Específica, Perfil, Genérica.
- **Genérica obrigatória:** todo grupo tem uma variante Genérica, e isso é validado ao carregar a
  base.
- **Nota de uso severo:** com uso severo marcado, se o registro escolhido não for o de Perfil e o
  grupo tiver variante de Perfil compatível, a tela mostra uma nota com o texto e a fonte dessa
  variante. O registro principal e o selo não mudam. A base não ganha registro novo para isso,
  porque o manual não traz intervalo diferente para uso severo.
- **Selo:** toda resposta com registro mostra a camada e a fonte do registro.

## Consequências

- **Positivas:**
  - A orientação mais específica disponível aparece sem duplicar conteúdo.
  - O selo deixa explícito de onde veio a resposta.
  - A tabela de variantes de `troca_oleo` é testável sem rede (SC-005).
- **Negativas:**
  - Cada registro novo precisa de grupo, camada e `aplica_a` coerentes; a skill
    `adicionar-registro-base` deve aplicar isso.
  - Um grupo sem Genérica é erro de carga.
- **Neutras:** o caso Onix com uso severo mostra a variante Específica mais a nota. É escolha
  deliberada, diferente da tela "Uso Severo" do Stitch, que mostra o selo Perfil.
