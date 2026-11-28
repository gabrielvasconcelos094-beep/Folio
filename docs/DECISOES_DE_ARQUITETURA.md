# Decisões de arquitetura (ADR resumido)

Registro curto das decisões que não são óbvias a partir do código, para quem for
dar manutenção depois.

## 1. DI manual, sem Hilt

Um único `AppContainer` (`FolioApp.kt`) monta os repositórios sob demanda
(`by lazy`). Para um app deste porte, Hilt adicionaria uma dependência e um
processador de anotações extra sem ganho real — o grafo de dependências é
pequeno e estável.

## 2. Editor: blocos nativos em Compose, não WebView nem campo único

Avaliado no planejamento (seção B): WebView com editor JS traria duas stacks para
manter e problemas de teclado; um campo de texto único (Markdown puro) não
permite botões de copiar por bloco, que é o diferencial do app. Blocos nativos
em `LazyColumn` com `BasicTextField` por bloco dão controle total sobre Enter,
Backspace e reordenação, ao custo de implementar esse comportamento à mão
(`EditorLogic.kt`).

## 3. O caractere sentinela (`EditorLogic.SENTINEL`)

Teclados virtuais nem sempre disparam o evento de tecla Backspace quando o
campo está vazio ou o cursor está no início. Prefixar cada campo com um
caractere invisível (`​`) transforma "apagar antes do início" numa mudança
real de texto (o sentinela desaparece), detectável de forma confiável
independente do teclado. O sentinela nunca é persistido — é removido antes de
gravar e ao ler o texto do campo (`contentOf`).

## 4. Histórico de desfazer por fotografias, não por operações

`UndoHistory` guarda cópias do documento (título + blocos) em vez de uma pilha
de comandos inversos. É mais simples de implementar corretamente e barato em
memória (poucas centenas de blocos de texto), ao custo de não conseguir "desfazer
e refazer" de forma granular caractere a caractere — o que é aceitável: edições de
texto contínuas são agrupadas num único ponto de desfazer (`recordTyping`).

## 5. UUIDv7 e exclusão lógica desde o início

Mesmo sem sincronização entre aparelhos na v1, os IDs já são UUIDv7 (ordenáveis
por tempo) e exclusões são lógicas (`deletedAt`), não `DELETE` direto. Isso é o
que torna a lixeira, a restauração de backup e uma eventual sincronização futura
possíveis sem redesenhar o esquema.

## 6. Backup como formato lógico (JSON+ZIP), não cópia do arquivo SQLite

Um `.folio` guarda os dados em JSON versionado, não uma cópia do arquivo
`.db`. Isso permite validar o conteúdo antes de restaurar, funciona entre
versões diferentes do esquema do banco, e evita os problemas de copiar um banco
SQLite em uso (modo WAL). O preço é ter que escrever o código de
exportação/importação à mão — já feito em `BackupManager.kt`.

## 7. `BlockType.UNKNOWN` como rede de segurança de compatibilidade

Um bloco cujo tipo não é reconhecido (por exemplo, de uma versão futura do app)
não é descartado nem quebra a importação: é preservado com seu payload original
intacto (`rawType`/`rawPayload`) e reescrito sem alteração ao salvar de novo.
Isso é testado explicitamente (`BlockCodecAndVariablesTest`).

## 8. Comparação de rotas por nome qualificado, não por `hasRoute(KClass)`

A API genérica `NavDestination.hasRoute(route: KClass<T>)` do Navigation Compose
exige, por regras de resolução de sobrecarga do Kotlin, que o valor da classe
venha de um literal conhecido em tempo de compilação — passá-la a partir de uma
variável de um tipo selado (`Dest`) gera ambiguidade com o `hasRoute(String,
Bundle)` que já existe como membro de `NavDestination`. Para a barra de
navegação inferior, foi mais simples e robusto comparar
`NavDestination.route` com `KClass<T>.qualifiedName` dos literais conhecidos.

## 9. `MaintenanceWorker` roda também ao abrir o app

WorkManager periódico pode atrasar bastante em alguns fabricantes (Xiaomi,
Samsung) que matam tarefas em segundo plano agressivamente. Por isso a mesma
rotina (`MaintenanceService.run()`) também é disparada toda vez que o app abre
(`FolioApp.onCreate`), como rede de segurança — sem depender só do agendamento
do sistema.

## 10. Proteção contra relógio incorreto na expiração/lixeira

Se o relógio do aparelho saltar muito para frente (bateria zerada que reseta a
data, fuso trocado incorretamente) e isso faria a lixeira apagar uma quantidade
anormalmente grande de itens de uma vez, a rotina de manutenção adia essa
purga para a próxima execução em vez de agir imediatamente
(`MaintenanceService.LARGE_GAP_MS` / `LARGE_PURGE`).
