# Funcionalidades concluídas

Lista do que foi implementado e está presente no código (`app/src/main/java/app/folio`),
organizada pelas seções da tarefa original.

## Armazenamento (100% local, sem internet)

- [x] Room/SQLite como única fonte de dados, com migrações versionadas (nenhuma
      `fallbackToDestructiveMigration`).
- [x] Sem permissão `INTERNET` no manifesto (removida explicitamente com
      `tools:node="remove"`, por garantia contra bibliotecas que a adicionem).
- [x] Todas as telas e operações funcionam com o rádio desligado — nenhuma
      chamada de rede existe no código.

## Backup e restauração

- [x] Backup manual para um arquivo `.folio` (ZIP com `manifest.json` +
      `data.json`), independente do esquema SQLite.
- [x] Seleção do destino pelo seletor nativo (`ACTION_CREATE_DOCUMENT`).
- [x] Importação por `ACTION_OPEN_DOCUMENT`.
- [x] Validação de integridade (SHA-256) antes de qualquer restauração.
- [x] Prévia da restauração (contagens, o que é novo/atualizado/mantido).
- [x] Restaurar substituindo tudo.
- [x] Restaurar mesclando (mantém a versão mais recente por nota).
- [x] Ponto de segurança local automático antes de qualquer restauração (com
      lista e remoção manual em Configurações → Backup).
- [x] Preserva notas, títulos, pastas/subpastas, cores, ícones, blocos e
      posições, temporárias, datas e preferências.

## Editor modular de blocos

- [x] Parágrafo, título, subtítulo, texto copiável, código, lista com
      marcadores, lista numerada, lista de tarefas, citação, link, separador.
- [x] Botão de copiar individual em blocos copiáveis e de código.
- [x] Editar, duplicar, excluir, reordenar (arrastar), rotular, marcar com
      estrela.
- [x] "Copiar tudo" em Markdown (padrão) ou texto puro.
- [x] Modo leitura ao abrir uma nota existente; modo edição ao tocar para
      editar; nota nova abre direto em edição.
- [x] Salvamento automático (debounce de 700&nbsp;ms + ao sair da tela).
- [x] Desfazer/refazer por fotografias do documento.
- [x] Colar texto com várias linhas convertendo em blocos estruturados.
- [x] Atalhos de Markdown (`# `, `- `, `1. `, `[] `, `> `, ` ``` `, `---`).
- [x] Comportamento cuidadoso de Enter e Backspace, incluindo o caractere
      sentinela que contorna o comportamento inconsistente de Backspace em
      teclados virtuais quando o campo está vazio ou o cursor está no início.

## Organização

- [x] Pastas e subpastas (até 3 níveis), cor e ícone a partir de paletas fixas.
- [x] Cor opcional por nota.
- [x] Fixar notas, arquivar, notas sem pasta.
- [x] Seleção múltipla, exclusão em lote, movimentação em lote, cor em lote.
- [x] Ordenação por título, criação, última modificação.
- [x] Visualização em lista e grade.
- [x] Sem etiquetas (decisão do planejamento para a primeira versão).

## Pesquisa

- [x] Por título, conteúdo de blocos, código e itens de lista.
- [x] Insensível a acentos (normalização NFD).
- [x] Cópia direta de um bloco copiável a partir do resultado da busca, sem abrir
      a nota.

## Notas temporárias

- [x] Seção própria, separada das pastas.
- [x] Prazo padrão de 30 dias configurável; conta da criação; editar não
      reinicia o prazo.
- [x] Estender +30 dias, deixar sem prazo, tornar permanente.
- [x] Expiração move para a lixeira — nunca exclui diretamente.

## Lixeira

- [x] Retenção configurável (padrão 30 dias; 0 = nunca esvaziar
      automaticamente).
- [x] Restaurar notas e pastas (com sua estrutura e notas associadas, como uma
      unidade).
- [x] Exclusão definitiva manual e esvaziar tudo, com confirmação.
- [x] Notas permanentes nunca são excluídas por regra de expiração (garantido em
      várias camadas: consulta SQL filtra por tipo, mais testes dedicados).

## Interface

- [x] Início, Pastas, Temporárias, Configurações (quatro áreas + busca).
- [x] Botão flutuante de criação rápida em cada área.
- [x] Atalhos do ícone do app (nova nota, nova temporária, pesquisar).
- [x] Compartilhamento recebido de outros apps (vira nota, permanente ou
      temporária).
- [x] Compartilhar nota inteira.
- [x] Identidade visual editorial: papel, sálvia, terracota, areia, carvão
      quente; serifa nos títulos, sem serifa no corpo, monoespaçada no código;
      cantos arredondados; ilustração botânica desenhada em código (sem
      bitmaps) nas telas vazias.
- [x] Tema claro, escuro e automático; tamanhos de texto ajustáveis; contraste
      verificado (WCAG AA) nas combinações de cor usadas para texto.

## Complementares

- [x] Duplicar nota.
- [x] Variáveis em prompts (`{{tema}}`) com preenchimento antes de copiar.
- [x] Contador de palavras e caracteres no editor.
- [x] Histórico local opcional de textos copiados (desligado por padrão).
- [x] Widget "Acesso rápido" aos blocos estrelados (Glance) — código completo,
      não testado visualmente neste ambiente (ver `LIMITACOES.md`).

## Confiabilidade

- [x] Testes unitários para a lógica do editor, conversão Markdown/texto,
      importação de Markdown colado, árvore de pastas, variáveis de prompt.
- [x] Testes de integração (Robolectric + Room em memória) para notas, pastas,
      expiração, lixeira, backup/restauração/mesclagem.
- [x] Migrações do Room versionadas desde o início (nenhuma migração destrutiva).
