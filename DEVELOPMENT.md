# Разработка Avaca

Коротко о том, как устроен проект и как его собрать. История форка — коммит `00ce7c8`, исходное
состояние [Yumi](https://github.com/GXUser7/yumi); в его `DEVELOPMENT.md` подробно разобраны
решения, унаследованные от Yumi (генератор конфигурации, замер задержки, проверка сертификатов).

## Устройство

| Путь | Что там |
| --- | --- |
| `app/` | Приложение: экраны на Compose, `MainViewModel`, навигация, иконки, выбор дизайна |
| `shared/` | Всё без интерфейса: модель, разбор ссылок и подписок, генератор конфигурации Xray (`core/xray/XrayConfigFactory.kt`), `VpnService`, автопереключение, диагностика |
| `design/` | Тема и общие компоненты: палитры Avaca и Git (`ui/theme/AvacaTheme.kt`), группы настроек |
| `core-xray/` | Go-привязка Xray (пакет `yumi`): запуск ядра, защита сокетов, повтор SYN |
| `core/` | Модуль, который связывает `core-xray` и OpenFlux в одно ядро |
| `third_party/OpenFlux` | Подмодуль: форк OpenFlux, ветка `avaca-0.17` |
| `tools/build-core.sh` | Сборка ядра в `shared/libs/avacacore.aar` |

Ядро — один `.aar` с одной средой Go: `gomobile bind` собирает `core-xray` и `openflux-mobile`
за один вызов. Два отдельных `.aar` принесли бы две `libgojni.so` по одному пути, и APK не собрался
бы. Kotlin видит ядро через пакеты `com.mydrop.vpn.xray.yumi.*` и `com.mydrop.vpn.xray.mobile.*`.

Пакеты Kotlin остались `com.mydrop.vpn.*` от Yumi; id приложения — `app.avaca.vpn`
(`app.avaca.vpn.debug` у отладочной сборки).

## Что нужно

- JDK 17+ (подойдёт JBR из Android Studio), Android SDK с платформой 37.
- Для ядра: Go не старше версии из `core/go.mod`, NDK, `gomobile` и `gobind` той версии, что
  закреплена в `core/go.mod`:

  ```bash
  (cd core && go install golang.org/x/mobile/cmd/gomobile golang.org/x/mobile/cmd/gobind)
  ```

## Сборка

```bash
git clone --recurse-submodules https://github.com/QJEqq/avaca.git
cd avaca
tools/build-core.sh            # arm64-v8a; `both` — ещё и armeabi-v7a, для релиза
./gradlew :app:assembleGithubDebug   # app/build/outputs/apk/github/debug/
```

Без Go: скачать `avacacore-<версия>.aar` из релиза и положить в `shared/libs/avacacore.aar`.
Папка `shared/libs/` в `.gitignore` — двоичное ядро в репозиторий не попадает.

На машине с 8 ГБ памяти в `gradle.properties` уже стоят ограничения (`-Xmx2048m`, без
параллельной сборки). `kotlin.compiler.execution.strategy=in-process` не включать — ломает плагин
Compose.

## Тесты

```bash
./gradlew :shared:testDebugUnitTest
```

CI (`.github/workflows/build.yml`) собирает ядро, гоняет тесты, проверяет сгенерированные
конфигурации настоящим Xray той же версии (`xray run -test`) и собирает debug-APK.

## Две сборки: GitHub и Google Play

Один id (`app.avaca.vpn`) и одна подпись у пользователя, два flavour:

| | `github` (по умолчанию) | `play` |
| --- | --- | --- |
| Раздельное туннелирование | все приложения (`QUERY_ALL_PACKAGES`) | только с иконкой (`<queries>` по LAUNCHER) |
| Исключение из оптимизации батареи | системный запрос при первом запуске | строка в Настройках → Поведение открывает системный список |
| HTTP и SOCKS5 без TLS | есть | нет: политика VpnService требует шифровать трафик до сервера |
| Блокировка рекламы | есть | нет: политика запрещает вмешиваться в рекламу других приложений |
| Раскрытие перед первым подключением | нет | «Как Avaca маршрутизирует трафик» |

Отличия — в `app/src/play/` (манифест и `play_store_build`) и в `StorePolicy` (`shared`).
OpenFlux в Play-сборке работает: его SOCKS идёт к движку на `127.0.0.1`, наружу трафик уходит
зашифрованным. Тексты и графика карточки — `fastlane/metadata/android/<язык>/` (их же читают
F-Droid и IzzyOnDroid).

## Релиз

Ключи подписи лежат вне репозитория, по умолчанию в `~/.avaca-signing/`:

| Файл | Что внутри |
| --- | --- |
| `avaca-release.jks` | ключ подписи приложения: им подписаны APK на GitHub, его же Play получает через PEPK (`tools/play-export-key.sh`) |
| `keystore.properties` | `storeFile`, `storePassword`, `keyAlias`, `keyPassword` |
| `avaca-upload.jks`, `upload.properties` | ключ загрузки: им подписан AAB для Play |
| `upload_certificate.pem` | сертификат ключа загрузки для Play Console |

Другое место — `-Pavaca.signingDir=…` или `AVACA_SIGNING_DIR=…`. **Ключ невосстановим**: Android
узнаёт приложение по подписи, без ключа обновить установленную Avaca нельзя. Нужна резервная копия
не на этой машине.

```bash
tools/build-core.sh both
./gradlew :app:assembleGithubRelease   # APK для GitHub: app/build/outputs/apk/github/release/
./gradlew :app:bundlePlayRelease       # AAB для Google Play: app/build/outputs/bundle/playRelease/
```

В релиз на GitHub кладутся APK для обеих архитектур, `avacacore-<версия>.aar` и `SHA256SUMS.txt`;
тег — `v<версия>`, версия — `versionName` в `app/build.gradle.kts` (`versionCode` растёт на 1
с каждым релизом).

## Грабли

- Xray разбирает конфигурацию со строгим набором полей: одно незнакомое поле роняет весь документ.
  Поэтому конфиги оператора чистятся от полей, которые ядро удалило (`allowInsecure`, `flow`
  у Trojan, старый `noise`).
- AdGuard на ноде с Remnawave оставляет в контейнере `nameserver 127.0.0.53`, и REALITY перестаёт
  работать — похоже на блокировку, но это DNS ноды.
- Без `-checklinkname=0` ядро не линкуется: `wlynxg/anet`, через который Xray видит интерфейсы на
  Android 11+, обращается к `net.zoneCache` через `//go:linkname` (см. `tools/build-core.sh`).
- NDK 30 изредка падает (crash clang) на `golang.org/x/mobile/internal/mobileinit` при нехватке
  памяти; повторный запуск `tools/build-core.sh` проходит.
- JBR 25 из Android Studio на Intel-Mac дважды падал в R8 (SIGSEGV в сборщике мусора — и с G1,
  и с ParallelGC). Сборка без JIT-компилятора C2 прошла:
  `./gradlew "-Dorg.gradle.jvmargs=-Xmx2048m -XX:MaxMetaspaceSize=768m -XX:TieredStopAtLevel=1 -Dfile.encoding=UTF-8" :app:bundlePlayRelease`.
  Без системной Java Gradle нужен `JAVA_HOME` на JBR:
  `/Applications/Android Studio.app/Contents/jbr/Contents/Home`. Падение оставляет в корне
  `hs_err_pid*.log` с переменными окружения — он в `.gitignore`.
- Исключённое из VPN приложение может само привязать сокет к VPN-сети или к `tun0`
  (`SO_BINDTODEVICE`), и маршрутизация Android ему не мешает. Поэтому `tun-in` строит не Xray, а
  защищённый стек из Yumi 2.2.1 (`core-xray/tun`, `yumi.StartWithGuard`): про каждое TCP- и
  UDP-соединение он спрашивает `SplitTunnelUidPolicy`, чьё оно (`getConnectionOwnerUid`), и
  пропускает только приложения, которым место в туннеле. Без этого RKNHardering узнаёт IP выхода
  сервера ([#1](https://github.com/QJEqq/avaca/issues/1)). Слушатели на `127.0.0.1` (SOCKS OpenFlux,
  проверочный `probe-in`) — только с паролем: на телефоне loopback доступен всем приложениям.
- Движок OpenFlux сам по себе пишет в stderr строку на каждый пакет, а Avaca этот stderr читает и
  кладёт в журнал: на загрузке это съедало целое ядро процессора. Поэтому перед запуском ставится
  уровень 0 (`Mobile.setDebugLevel`), а строки о состоянии канала — поднялся, потерян, доски больше
  нет — забираются через `Mobile.readLogs()`, см. `OpenfluxLog`. Подробный журнал включается в
  «Режим разработчика» → «Уровень журнала ядра» → Trace.
- `Mobile.startSocksLinkAuth` не возвращается, пока выход не ответит на рукопожатие: до 20 секунд,
  и до этого ещё вход каждого носителя по очереди. Новый запрос (другой сервер, «Отключить»)
  обрывает такой запуск через `Mobile.cancelStart()`, см. `ConnectQueue`. Неудачу запроса, который
  уже обогнали, нельзя показывать как ошибку и нельзя звать после неё `stopTunnel()`: он
  заканчивается `stopSelf()`, и вместе с сервисом пропадает запрос, стоявший следом.
- Новое приложение в Play сразу получает ключи подписи от Google. Свой ключ ставится вместо них
  до первого выпуска: «Защищено Google Play» → «Защита Google Play» → управление подписанием →
  «Изменить ключ» (см. `tools/play-export-key.sh`).
