# ADR 0006: Proteção de segredos em camadas

**Status**: Aceito · **Data**: 2026-12-14 · **Origem**: constituição v1.1.0 (Princípio V),
`CLAUDE.md` (Restrições e Hooks do projeto), `.claude/hooks/protege_segredos.py`, `.gitignore`

## Contexto

O app chama três APIs do Gemini com uma chave pessoal. Uma chave vazada no repositório, no
histórico do git ou no código é comprometida para sempre. O projeto é desenvolvido com um agente
de IA que lê e edita arquivos, então "não abrir o arquivo da chave" precisa ser imposto por
mecanismo, não só pedido.

## Decisão

Quatro camadas independentes, de modo que a falha de uma não exponha a chave:

1. **Git:** o `.gitignore` ignora o arquivo de propriedades local (`local\.properties`, na raiz
   e em qualquer pasta) e `.claude/settings.local.json`. A chave nunca entra no repositório.
2. **Build:**
   - O `app/build.gradle.kts` lê `GEMINI_API_KEY` do arquivo de propriedades local e gera
     `BuildConfig.GEMINI_API_KEY`.
   - O código só obtém a chave por esse campo, passado ao `GeminiHttp` no construtor.
   - A chave nunca é registrada em log.
   - Os scripts Python usam a variável de ambiente `GEMINI_API_KEY`.
3. **Regra para o agente:** o `CLAUDE.md` e a constituição (Princípio V) proíbem ler ou editar o
   arquivo de propriedades local e escrever a chave em código, testes, documentação ou base
   técnica, e mandam não contornar os hooks.
4. **Hook:** `.claude/hooks/protege_segredos.py` roda em PreToolUse e bloqueia, com código de
   saída 2, qualquer chamada de ferramenta cujo input contenha:
   - o nome do arquivo de propriedades local;
   - um arquivo de ambiente, com extensão env, citado como nome de arquivo.

   O hook lê o input em UTF-8, cobre curingas e casa a extensão env só como nome de arquivo,
   para não bloquear palavras comuns. Quando um texto precisa citar esses nomes, o ponto vai
   escapado.

## Consequências

- **Positivas:**
  - A chave fica fora do git e do código.
  - O agente não consegue ler nem editar o arquivo da chave, nem por engano.
  - O código de produção não tem chave literal; a T051 confere isso com grep.
- **Negativas:**
  - Edições no `app/build.gradle.kts` precisam evitar trechos que contenham o nome do arquivo,
    senão o hook bloqueia.
  - Documentos que citam esses nomes precisam escapar o ponto.
  - A chave fica embutida no APK via BuildConfig. Isso basta para um app pessoal de estudo, mas
    não protege contra engenharia reversa; um app publicado exigiria um backend intermediário ou
    restrição da chave por app no Google Cloud.
- **Manutenção:** mudanças no hook devem manter os dois padrões e ser testadas com casos que
  bloqueiam e casos que não bloqueiam.
