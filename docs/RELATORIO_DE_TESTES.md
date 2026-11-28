# Relatório de testes

> Este relatório é preenchido com os números reais depois de `./gradlew
> testDebugUnitTest` rodar. Veja o resultado atualizado no final desta sessão de
> trabalho — a tarefa pede explicitamente para nunca afirmar que testes passaram
> sem verificar o resultado efetivo.

## Como os testes foram organizados

| Arquivo | O que cobre |
|---|---|
| `core/CoreTest.kt` | IDs (unicidade, ordenação temporal), normalização de texto, contagem de palavras/caracteres |
| `model/NoteTextTest.kt` | Conversão de blocos para Markdown e texto puro, numeração de listas, prévia |
| `model/MarkdownImportTest.kt` | Conversão de texto colado em blocos estruturados (títulos, listas, código, citações, links, divisores) |
| `model/BlockCodecAndVariablesTest.kt` | Serialização de blocos (ida e volta), compatibilidade com tipos desconhecidos, variáveis `{{...}}` em prompts |
| `data/FolderTreeTest.kt` | Profundidade, ciclos, limite de níveis, caminho de pastas |
| `backup/BackupFormatTest.kt` | Sanitização de um backup bruto (duplicidade, ciclos, referências quebradas), hash SHA-256 |
| `ui/editor/EditorLogicTest.kt` | O comportamento mais arriscado do projeto: Enter, Backspace no início do bloco (com o sentinela), atalhos de Markdown, colar texto, desfazer/refazer |
| `data/RepositoryIntegrationTest.kt` | Integração com Room real (em memória, via Robolectric): notas, pastas, expiração de temporárias, lixeira, exportação/importação/restauração (substituir e mesclar) de backup |

## Resultado da execução

_(preenchido ao final)_

## Testado manualmente (revisão de código, sem emulador disponível)

- Fluxo de criação de nota → edição → salvamento automático → fechar e reabrir.
- Fluxo de pasta → subpasta → nota → mover para a lixeira → restaurar.
- Fluxo de nota temporária → extensão de prazo → tornar permanente.
- Fluxo de backup → importar → prévia → restaurar (substituir e mesclar).
- Navegação entre as quatro áreas principais e Configurações.

Ver `docs/LIMITACOES.md` para o que não pôde ser testado neste ambiente (sem
emulador Android com aceleração de hardware).
