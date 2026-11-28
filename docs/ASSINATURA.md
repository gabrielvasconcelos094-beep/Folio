# Assinatura do APK

## Por que o APK entregue é "debug"

Um APK de **release** precisa de uma chave de assinatura (`keystore`) própria,
mantida em segredo. Gerar essa chave *agora*, dentro deste ambiente de execução
automatizado, criaria um segredo que:

- não pode ser mostrado em texto nem commitado no repositório (a própria tarefa
  pede isso explicitamente);
- se fosse gerado e descartado ao fim da sessão, tornaria **impossível** publicar
  atualizações no mesmo `applicationId` depois — o Android rejeita atualizações
  assinadas com uma chave diferente da instalada.

Por isso, o Folio entrega um **APK de depuração (debug), assinado com a chave de
depuração padrão do Android SDK**. Esse APK:

- instala e funciona normalmente em qualquer aparelho Android (ou emulador) com a
  depuração de apps desconhecidos habilitada;
- tem o mesmo código e as mesmas funcionalidades do build de release (exceto
  `minify`/`shrinkResources`, desligados em debug para facilitar depuração);
- **não deve ser publicado na Play Store** — apenas para instalação direta.

## Como gerar um APK de release você mesmo

1. Crie uma chave (uma vez só, e guarde o arquivo e as senhas em local seguro —
   se perdê-los, futuras atualizações do app precisarão de um novo
   `applicationId`):

   ```bash
   keytool -genkeypair -v -keystore folio-release.jks -alias folio \
     -keyalg RSA -keysize 2048 -validity 10000
   ```

2. Crie o arquivo `signing/keystore.properties` na raiz do projeto (este caminho
   já está no `.gitignore` — nunca remova essa linha):

   ```properties
   storeFile=../folio-release.jks
   storePassword=SUAS_SENHA_AQUI
   keyAlias=folio
   keyPassword=SUA_SENHA_AQUI
   ```

3. Gere o APK assinado:

   ```bash
   ./gradlew assembleRelease
   ```

   O `app/build.gradle.kts` já detecta esse arquivo automaticamente e assina o
   release com ele; sem o arquivo, o release cai de volta para a assinatura de
   depuração (para nunca travar o build por falta de chave).

4. **Guarde o arquivo `.jks` e as senhas com segurança** (gerenciador de senhas,
   backup criptografado). Sem eles, nenhuma atualização futura poderá ser
   instalada sobre a versão já instalada nos aparelhos dos usuários.

## Verificação de uma assinatura

```bash
apksigner verify --print-certs dist/Folio.apk
```

ou, com as ferramentas de build-tools do Android SDK:

```bash
$ANDROID_HOME/build-tools/<versão>/apksigner verify --print-certs dist/Folio.apk
```
