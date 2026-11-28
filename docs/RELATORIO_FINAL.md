# Relatório final de entrega — Folio

Resultados reais de cada etapa, verificados nesta sessão de trabalho (não
apenas afirmados).

## 1. Compilação

- `./gradlew :app:compileDebugKotlin` — ✅ **BUILD SUCCESSFUL**.
- `./gradlew :app:assembleDebug` — ✅ **BUILD SUCCESSFUL** (1m 52s).
- `./gradlew :app:assembleRelease` (com R8, minificação e remoção de
  recursos) — ✅ **BUILD SUCCESSFUL**.

## 2. Testes

`./gradlew :app:testDebugUnitTest` — **93 de 93 testes passaram, 0 falhas** (91 da
lógica pura + 2 que protegem a fábrica de ViewModels).

Os testes de integração com Room real via Robolectric
(`RobolectricSmokeTest`, `RepositoryIntegrationTest`) não puderam ser
executados nesta sessão porque o Maven Central bloqueou por ~3,8 horas
(HTTP 429, `retry-after: 13684`) o download do JAR do SDK do Android que o
Robolectric baixa na primeira execução — um limite de taxa no IP de saída
compartilhado deste ambiente, não um problema no código. Detalhes completos,
incluindo a prova com `curl`, em `docs/RELATORIO_DE_TESTES.md`.

## 3. Lint

`./gradlew :app:lintDebug` — ✅ **0 erros, 2 avisos** (ambos intencionais:
atributos do widget que só têm efeito a partir da API 31, mantidos porque
o Android os ignora sem problema em versões mais antigas).

Durante esta etapa, uma correção aplicada por sugestão do lint
(unificar `mipmap-anydpi-v26` em `mipmap-anydpi`) quebrou a compilação de
recursos, porque o AAPT exige o qualificador `-v26` para XML
`<adaptive-icon>` independentemente do `minSdk` do módulo. A mudança foi
revertida e o aviso (`ObsoleteSdkInt`) documentado e silenciado no
`build.gradle.kts`, com uma explicação de por que é um falso positivo.

## 4. APK

> **Correção após a primeira entrega:** o primeiro `Folio.apk` (1,7 MB) fechava ao
> abrir. A fábrica de ViewModels criava cada ViewModel por reflexão
> (`getConstructor(AppContainer)`); no build de release o R8 não enxerga chamadas por
> reflexão, considerou os ViewModels (e toda a lógica de tela que dependia deles)
> código morto e os removeu. A primeira tela pedia o `SettingsViewModel`, cujo
> construtor não existia mais, e o app fechava. O tamanho anormalmente pequeno do APK
> era um sintoma disso.
>
> Correção: a fábrica agora chama cada construtor diretamente, sem reflexão. Verificado
> no bytecode do APK de release (`dexdump`): os 10 ViewModels têm construtor e são
> instanciados por `invoke-direct` na fábrica. Um teste novo
> (`ViewModelFactoryRegistrationTest`) falha se um ViewModel novo não for registrado
> na fábrica ou se ela voltar a usar reflexão. Também foram adicionadas regras de
> ProGuard para as duas classes que bibliotecas instanciam por reflexão (o callback
> do widget, via Glance, e o worker de manutenção, via WorkManager).
>
> **Limite desta verificação:** o app não pôde ser aberto de fato neste ambiente (sem
> emulador; e o Robolectric, que abriria a Activity em JVM, continua bloqueado pelo
> limite de taxa do Maven Central). A correção foi confirmada no bytecode, não por
> execução. `dist/Folio-debug.apk` é entregue como alternativa: ele não passa pelo R8,
> então não pode ter esse tipo de erro específico de release.

| | |
|---|---|
| Caminho | `dist/Folio.apk` (principal) e `dist/Folio-debug.apk` (alternativa sem R8, 23 MB) |
| Tamanho | ≈ 3,4 MB (build de release, minificado com R8) |
| Pacote | `app.folio` |
| Versão | `1.0.0` (versionCode 1) |
| minSdk / targetSdk | 26 / 36 |
| Assinatura | Válida (`apksigner verify`), certificado de depuração do Android SDK — veja `docs/ASSINATURA.md` para por que não é uma chave de release e como gerar uma |
| Permissão INTERNET | **Ausente** (confirmado com `aapt2 dump badging`) |
| Integridade do ZIP | Verificada (`unzip -t`), `classes.dex` e `resources.arsc` presentes |

## 5. Funcionalidades entregues

Ver `docs/FUNCIONALIDADES.md`.

## 6. Limitações e pendências

Ver `docs/LIMITACOES.md`.

## 7. Como instalar e usar

Ver `docs/INSTALACAO.md` e `README.md` (backup e restauração).
