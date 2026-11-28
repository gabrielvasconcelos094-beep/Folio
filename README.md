# Folio

Um caderno pessoal para guardar, organizar e reutilizar prompts, textos, trechos de
código e ideias — com blocos copiáveis como diferencial central. Funciona **100%
offline**: sem internet, sem contas, sem servidores.

## Visão geral técnica

| | |
|---|---|
| Linguagem | Kotlin |
| UI | Jetpack Compose + Material 3 (tema editorial próprio) |
| Persistência | Room (SQLite) |
| Preferências | DataStore |
| Tarefas locais | WorkManager (expiração e limpeza da lixeira) |
| Serialização | kotlinx.serialization |
| Navegação | Navigation Compose (rotas tipadas) |
| minSdk / targetSdk / compileSdk | 26 / 36 / 36 |

A arquitetura é organizada em camadas simples: `model` (puro Kotlin, sem Android),
`data` (Room + repositórios), `backup` (formato `.folio` e restauração), `ui`
(Compose, por tela, com um ViewModel cada). Não há injeção de dependências por
framework — um único `AppContainer` (em `FolioApp.kt`) monta e expõe os
repositórios.

## Instalação

1. Baixe `dist/Folio.apk`.
2. No Android, habilite "Instalar apps desconhecidos" para o app usado para abrir o
   arquivo (navegador, gerenciador de arquivos).
3. Abra o APK e confirme a instalação.

O Folio não pede nenhuma permissão de internet, conta ou localização. A única
permissão eventualmente solicitada é a de notificações (Android 13+), usada apenas
se avisos de expiração forem habilitados no futuro — a versão atual não os usa.

## Backup e restauração

Em **Configurações → Backup e restauração**:

- **Criar backup**: gera um arquivo `.folio` (um ZIP com `manifest.json` e
  `data.json`) e abre o seletor de arquivos do Android para você escolher onde
  salvar — inclusive dentro do app do Google Drive, se preferir.
- **Importar backup**: escolha um arquivo `.folio`. O Folio valida a integridade
  (checksum SHA-256) e mostra uma prévia antes de qualquer alteração.
- **Substituir tudo**: apaga os dados atuais e os troca pelos do backup.
- **Mesclar**: compara nota a nota pela data de modificação e mantém a versão mais
  recente de cada lado, sem perder notas que só existem em um dos lados.
- Antes de qualquer restauração, um **ponto de segurança local** com o estado atual
  é criado automaticamente (até 10 mais recentes são mantidos), para desfazer caso
  algo dê errado.

O backup é independente do esquema do banco SQLite: é um formato lógico
versionado (JSON), pensado para continuar legível mesmo que o esquema interno do
app mude em versões futuras.

## Estrutura do projeto

```
app/src/main/java/app/folio/
  core/        utilitários puros (IDs, normalização de texto, relógio injetável)
  model/       modelos de domínio e conversão nota/bloco <-> Markdown/texto
  data/        Room (entidades, DAOs) e repositórios
  backup/      formato .folio, validação, restauração, pontos de segurança
  clipboard/   área de transferência e histórico de cópias
  work/        tarefa periódica local (expiração + limpeza da lixeira)
  widget/      widget "Acesso rápido" (Glance)
  ui/          telas Compose, por área (home, folders, editor, trash, settings...)
```

## Testes

```
./gradlew testDebugUnitTest
```

Veja `docs/RELATORIO_DE_TESTES.md` para o relatório completo.

## Gerar o APK

```
./gradlew assembleDebug      # APK de depuração, sempre funciona
./gradlew assembleRelease    # APK de release — veja docs/ASSINATURA.md
```

## Limitações conhecidas

Veja `docs/LIMITACOES.md`.
