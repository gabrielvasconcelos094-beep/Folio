# Limitações e pendências conhecidas

## Testado neste ambiente, mas não em um aparelho físico

Este ambiente de execução não tem aceleração de hardware para emulador Android
(sem `/dev/kvm`) nem um aparelho físico conectado. Por isso:

- O app foi validado por **compilação completa** (debug e release, com R8),
  **91 testes unitários da lógica pura** (editor, conversão Markdown/texto,
  árvore de pastas, backup) e **revisão cuidadosa de cada tela e cada
  repositório**.
- Os testes de integração com Room real (`RepositoryIntegrationTest`) e o
  `RobolectricSmokeTest` **não puderam ser executados nesta sessão**: o
  download do SDK do Android que o Robolectric usa foi bloqueado pelo Maven
  Central com um limite de taxa de **quase 4 horas** no IP de saída
  compartilhado deste ambiente (confirmado pelo cabeçalho HTTP
  `retry-after: 13684`). Não é um problema no código — veja
  `docs/RELATORIO_DE_TESTES.md` para os detalhes e para como rodá-los num
  ambiente sem essa restrição.
- **Não foi possível** fazer capturas de tela reais do app em execução, nem testar
  manualmente em diferentes tamanhos de tela e teclados físicos, como a tarefa
  original pedia ("teste em pelo menos 3 teclados" etc. — ver seção de
  planejamento).
- Recomendo fortemente instalar o APK em um aparelho real e testar a digitação no
  editor (Enter, Backspace, colar texto com várias linhas) antes de confiar nele
  para uso diário, especialmente em teclados diferentes do Gboard (Samsung
  Keyboard, SwiftKey).

## Funcionalidades não implementadas nesta entrega

Fora de escopo por decisão explícita da própria tarefa (restrição de
conectividade) ou por não terem sido pedidas nesta rodada:

- **Sincronização entre aparelhos** e **backup automático na nuvem** — a tarefa
  pediu explicitamente que o Folio não use internet.
- **Widget Android**: o código do widget "Acesso rápido" (Glance) está escrito e
  compila, mas não pôde ser testado visualmente neste ambiente (sem emulador).
- **Formatação rica dentro do texto** (negrito/itálico inline nos blocos) — like
  decidido no planejamento, fica para uma versão futura; os blocos já dão
  estrutura suficiente.
- **Destaque de sintaxe colorido** nos blocos de código — por ora, fonte
  monoespaçada simples.
- **Biometria**, **histórico de versões da nota**, **exportação em PDF** e
  **modelos de nota prontos** — não pedidos nesta entrega.
- **Imagens em blocos** — decisão do planejamento de deixar para uma versão
  futura (infla backups, complica exportação).

## Coisas que valem atenção antes de confiar no app no dia a dia

1. **O editor é a parte de maior risco técnico do projeto** (ver seção H do
   planejamento). A lógica (`EditorLogic.kt`) tem cobertura de testes
   substancial, mas o comportamento de teclados virtuais reais varia por
   fabricante. Teste pessoalmente antes de migrar anotações importantes para o
   Folio.
2. Backups manuais são a única forma de tirar os dados do aparelho. Faça backups
   com frequência, especialmente antes de trocar de aparelho ou atualizar o
   Android.
3. O APK entregue é de **depuração** (veja `docs/ASSINATURA.md`): funciona
   normalmente, mas para publicar atualizações no mesmo `applicationId` no
   futuro, será necessário gerar e guardar uma chave de release.
