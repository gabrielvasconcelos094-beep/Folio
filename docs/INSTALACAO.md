# Como instalar o Folio

1. Copie `dist/Folio.apk` para o aparelho Android (cabo USB, e-mail para si
   mesmo, ou qualquer outro meio — o Folio não precisa de internet para
   funcionar, só a transferência do arquivo exige algum meio de transporte).
2. No aparelho, abra o arquivo `Folio.apk` com um gerenciador de arquivos.
3. Se for a primeira vez instalando um APK fora da Play Store, o Android vai
   pedir para permitir "instalar apps desconhecidos" para o aplicativo usado
   para abrir o arquivo. Autorize.
4. Toque em "Instalar".
5. Abra o Folio. Nenhuma permissão de internet, conta ou localização é
   solicitada.

## Se o app não abrir

Instale `dist/Folio-debug.apk` no lugar (desinstale o outro antes, se o Android
reclamar). É o mesmo app, sem a otimização R8 do build de release: maior (23 MB) e
um pouco mais lento, mas imune a erros que só aparecem na versão otimizada. Se ele
abrir e o `Folio.apk` não, o problema está na otimização de release; se nenhum dos
dois abrir, é outro erro.

## Requisitos

- Android 8.0 (API 26) ou mais recente.
- Nenhuma conexão com a internet é necessária em nenhum momento.

## Atalhos rápidos

Pressione e segure o ícone do Folio na tela inicial para ver atalhos diretos:
**Nova nota**, **Nova temporária** e **Pesquisar**.

## Primeira abertura

O Folio abre direto na tela Início, vazia. Toque no botão **+** para escrever
sua primeira nota, ou em **Pastas** para organizar antes de começar.

Se você já tem notas de uma instalação anterior (backup em `.folio`), vá em
**Configurações → Backup e restauração → Importar backup** antes de criar
notas novas, para evitar duplicidade.
