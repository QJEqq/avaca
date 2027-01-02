# Changelog

## 1.0.8 — в разработке

- В «Настройки → Оформление» для Git можно выбрать тёмную или светлую тему.
  В предпросмотре темы плавно сменяют друг друга каждые две секунды.
- В чёрной теме Git под глобусом видны время подключения, скорость приёма и отдачи.
- Таймер учитывает сон телефона и не сбивается при переводе системных часов.
- При перезапуске ядра после смены сервера или сети старая скорость сразу сбрасывается.
  Общий объём трафика за сеанс сохраняется.

## 1.0.7 — 2026-12-28

- **Канал через звонок Яндекс Телемоста.** Avaca и сервер заходят во встречу гостями, и трафик
  идёт внутри видео. В пробе с ноутбука вышло 250–350 КБ/с, у авторов OpenFlux до 1,5 МБ/с. Носитель
  включают на сервере, входить в Яндекс на телефоне не нужно.
- Движок OpenFlux обновлён до `ad5c07e`, он вошёл в
  [`v0.17.1-avaca.2`](https://github.com/QJEqq/OpenFlux/releases/tag/v0.17.1-avaca.2). Для Телемоста
  такой же нужен серверу: у прежнего другой формат видео. Если в канале есть и другие носители, со
  старым сервером Avaca идёт по ним.
- Видеосервер Яндекса теряет до трети кусков, поэтому запросы и страницы идут в звонке впереди загрузок и
  не ждут, пока чужой потерянный кусок придёт заново. В пробе мелкий запрос рядом с загрузкой занял 0,5 с,
  раньше 2,6.
- **Звонок расходует трафик, даже когда ничего не загружается: около 600 МБ в час** (замер на
  ноутбуке), всё время, пока Avaca подключена. На мобильном интернете с лимитом это заметно.
- **Канал с несколькими носителями больше не застревает на том, который пропускает только в одну сторону.**
  Avaca была «подключена», а страницы не открывались, хотя рядом был рабочий запасной. Теперь она уходит на
  него примерно за 30–40 секунд, а в журнале видно, с какого носителя на какой перешли данные. Чтобы так же
  вёл себя сервер, ему нужен тот же движок.
- Каждое подключение через Cups или Авито после отключения оставляло занятыми около 7 МБ памяти, до
  перезапуска приложения. Теперь она освобождается.
- Иногда картинка или запрос висели 10 секунд и не загружались: новое соединение получало номер только что
  закрытого с тем же сайтом, и сервер молча его отбрасывал. Чинит новый движок на сервере: такое соединение
  откроется на секунду позже.
- Версии 1.0.4, 1.0.5 и 1.0.6 на GitHub не выходили, поэтому здесь же и их главное:
  - канал через cups.online снова работает (серверу нужен новый движок), стал быстрее и возвращается
    после обрыва связи за пару секунд;
  - другой сервер или «Отключить» срабатывают сразу, даже если сервер не отвечает;
  - каналы OpenFlux берут примерно вдвое меньше процессора, а каналы через Яндекс Доски реже пишут на
    доску.

A channel can ride on a Yandex Telemost call. Avaca and the server join the meeting as guests, and
the traffic goes inside the video. A trial from a laptop gave 250-350 KB/s, the authors of OpenFlux measured
up to 1.5 MB/s. It is switched on at the server, and the phone needs no Yandex sign-in. The engine is now
`ad5c07e`, part of `v0.17.1-avaca.2`, and for Telemost the server must run it too, because the old one has
another video format; with an old server Avaca uses the channel's other carriers. Yandex's video server
loses up to a third of the pieces, so requests and pages go ahead of the downloads and do not wait for
somebody else's lost piece: in a trial a small request beside a download took 0.5 s, it was 2.6. The call
goes on for as long as Avaca is connected and takes about 600 MB an hour even when nothing is loading (measured
on a laptop), so mind it on a mobile connection with a limit. A channel with several
carriers no longer gets stuck on one that works in one direction only: Avaca used to be "connected" while no
page opened, although a working spare was there. Now it moves to the spare in about 30-40 seconds, and the
journal says from which carrier to which. The server needs the same engine to do so on its side. Every
connection over Cups or Avito used to keep about 7 MB of memory after it had ended, until the app was
restarted; now the memory is freed. Now and then a picture or a request hung for 10 seconds and failed: a new
connection got the number of one just closed to the same site, and the server dropped it without a word. The
server's new engine mends this, and such a connection opens a second late.

1.0.4, 1.0.5 and 1.0.6 were not published on GitHub, so their changes are here too: a channel over
cups.online works again (the server needs the new engine), is faster and comes back within seconds after the
connection drops; switching to another server and disconnecting work at once even if the server does not
answer; OpenFlux channels take about half the CPU, and channels over Yandex Boards write to the board less
often.

## 1.0.6 — 2026-12-15 (отдельно не выходила, вошла в 1.0.7)

- **Канал через cups.online стал быстрее.** Avaca и сервер пишут в один общий текст, каждый в свою
  половину. Avaca неточно указывала место своей записи, и до четверти записей пропадало. На
  испытательном стенде страница теперь открывается за 13 секунд вместо 30–37, а загрузка идёт
  100–110 КБ/с вместо 30.
- Сразу после подключения к новому каналу больше нет паузы в 16 секунд.
- Небольшие запросы не ждут, пока пройдёт большая загрузка.
- Сервер можно обновить позже: формат прежний, и почти весь выигрыш заметен и со старым.

A channel over cups.online is faster. Avaca and the server write into one text, each into its own half;
Avaca named the place of its writes inexactly and up to a quarter of them was lost. On a test bench a page
now opens in 13 seconds instead of 30-37 and a download runs at 100-110 KB/s instead of 30. There is no
16-second pause right after connecting to a new channel any more, and small requests do not wait for a
large download. The format is the same, so the server can be updated later.

## 1.0.5 — 2026-12-14 (отдельно не выходила, вошла в 1.0.7)

- Движок OpenFlux обновлён до
  [`v0.17.1-avaca.1`](https://github.com/QJEqq/OpenFlux/releases/tag/v0.17.1-avaca.1).
- **Канал через cups.online снова работает.** Сайт перестал принимать прежние сообщения, поэтому
  формат новый. На сервере нужно такое же ядро: со старым канал через cups не поднимется.
- Такой канал возвращается после обрыва связи за пару секунд. Раньше на это уходило 10–30 секунд, а
  иногда он не возвращался совсем.
- Если cups.online просит подождать, Avaca ждёт и спрашивает реже, а не каждую секунду.
- Версия 1.0.4 отдельно не выходила, поэтому здесь же и её главное: другой сервер или «Отключить»
  срабатывают сразу, даже если сервер не отвечает, каналы OpenFlux берут вдвое меньше процессора, а
  каналы через Яндекс Доски пишут на доску реже.

The OpenFlux engine is now `v0.17.1-avaca.1`. A channel over cups.online works again: the site no longer
takes the former messages, so the format is new and the server needs the same core. Such a channel is
back within seconds after the connection drops, where it took 10 to 30 or never came back, and Avaca asks
less often when the site wants it to wait. 1.0.4 was never published on its own, so its changes are here
too: switching to another server and disconnecting work at once even if the server does not answer,
OpenFlux channels take half the CPU, and channels over Yandex Boards write to the board less often.

## 1.0.4 — 2026-12-12 (отдельно не выходила, вошла в 1.0.5)

- Сервер OpenFlux, который не отвечает, больше не держит приложение: другой сервер или «Отключить»
  срабатывают сразу. Раньше Avaca до 20 секунд ждала ответа, а сервер, выбранный за это время,
  терялся вместе с неудавшимся подключением.
- Движок OpenFlux больше не записывает в журнал каждый пакет, и загрузка через его канал берёт
  примерно вдвое меньше процессора (10 МБ на Galaxy S23 — 12 с вместо 25). В журнале остались важные
  строки: канал поднялся, потерян, доски больше нет. Подробный журнал — «Режим разработчика» →
  «Уровень журнала ядра» → Trace.
- Движок OpenFlux обновлён до `0858124`. Канал через Яндекс Доски пишет в несколько постоянных блоков
  вместо нового объекта на каждый пакет, держит меньший темп и не опрашивает удалённую доску каждые
  несколько секунд. Постоянные блоки включаются, когда на сервере такое же ядро; со старым канал
  работает как раньше.

An OpenFlux server that does not answer no longer holds the app up: another server, or Disconnect, works
at once. Avaca used to wait up to 20 seconds, and a server picked meanwhile was lost with the failed
connection. The engine no longer logs every packet, which halves the CPU time of a busy channel (10 MB
on a Galaxy S23: 12 s instead of 25); the full log is in Developer mode → core log level → Trace.

The OpenFlux engine is now `0858124`. A channel over Yandex Boards rewrites a few permanent blocks
instead of adding an object per packet, keeps a lower pace and no longer asks for a deleted board every
few seconds. The permanent blocks need the same core on the server; with an older one nothing changes.

## 1.0.3 — 2026-11-22

- Раздельное туннелирование больше не выдаёт IP сервера приложениям вне туннеля
  ([#1](https://github.com/QJEqq/avaca/issues/1)). Исключённое приложение могло привязать сокет к
  VPN-сети или прямо к `tun0`, и ядро пропускало его трафик через сервер — так RKNHardering узнавал
  адрес выхода. Теперь ядро на входе в `tun0` проверяет, чьё каждое TCP- и UDP-соединение
  (`ConnectivityManager.getConnectionOwnerUid`, Android 10+), и пропускает только приложения, которым
  место в туннеле; на ICMP-пинги туннель не отвечает. Защита перенесена из Yumi 2.2.1
  ([GXUser7/yumi#12](https://github.com/GXUser7/yumi/issues/12)).
- Локальный SOCKS5 движка OpenFlux (`127.0.0.1:1080`) требует логин и пароль, которые знает только
  Avaca: раньше через него любое приложение на телефоне могло выйти в интернет через канал.
- Трафик из туннеля на `127.0.0.0/8` и `::1` отбрасывается.
- «Только выбранные приложения» с пустым списком больше не пускает в туннель саму Avaca и телефонию.

Split tunnelling no longer reveals the server's exit IP to apps kept out of the tunnel (#1): the core
checks which app owns every connection entering `tun0` and carries only the ones that belong there
(ported from Yumi 2.2.1). OpenFlux's local SOCKS5 now requires credentials, loopback is dropped from
the tunnel, and an empty allow-list no longer puts Avaca itself and telephony in the tunnel.

## 1.0.2 — не выпущена (только во внутреннем тесте Google Play)

- Сборка для Google Play (flavour `play`): раздельное туннелирование по приложениям с иконкой, без
  прямого запроса про батарею, без HTTP/SOCKS5 без TLS и без блокировки рекламы; перед первым
  подключением — экран «Как Avaca маршрутизирует трафик». Сборка для GitHub (`github`) не изменилась.
- Настройки → Поведение → «Работа в фоне»: открывает системный список оптимизации батареи.

A Google Play build (`play` flavour) alongside the unchanged GitHub one, and a Settings row that opens
the system battery optimisation list.

## 1.0.1 — 2026-11-18

- Полные исходники в теге: в 1.0.0 правило `logs/` из `.gitignore` Yumi не пустило в репозиторий
  `LogsScreen.kt`, и код по тегу `v1.0.0` не собирался. Правило теперь `/logs/`.
- README: скриншоты обоих дизайнов. PRIVACY.md: в User-Agent есть модель устройства.
- Код приложения тот же, что в 1.0.0; ставится поверх него.

Complete sources in the tag: in 1.0.0 the `logs/` rule from Yumi's `.gitignore` kept `LogsScreen.kt`
out of the repository, so the `v1.0.0` tag did not build. The app code is the same as 1.0.0 and
installs over it.

## 1.0.0 — 2026-11-18

Первый релиз Avaca. Приложение начиналось как форк [Yumi](https://github.com/GXUser7/yumi) и
получило новый id пакета `app.avaca.vpn`: ставится рядом с Yumi, не поверх.

**Ядро**
- Xray-core и OpenFlux в одном `avacacore.aar`; исходники и скрипт сборки — в репозитории
  (`core/`, `core-xray/`, `third_party/OpenFlux`, `tools/build-core.sh`).
- Повтор SYN через ~3 с вместо 16 с: соединение не пропадает при переключении между приложениями.

**Подписки и конфиги**
- JSON-документы провайдера идут в ядро как есть: outbound, `dialerProxy`, маршруты и DNS.
- XHTTP `extra`, Final Mask (`fm`), `pinSHA256` у Hysteria2 — из ссылок и из JSON.
- Документы `/<uuid>/json` сами прикрепляются к серверам из ссылок.
- DNS провайдера опрашивается параллельно со своим DoH.
- Ссылки `avaca://` для добавления подписок.

**Интерфейс**
- Два дизайна — Avaca и Git; выбор при первом запуске и в Настройки → Оформление.
- Семь иконок приложения, иконка в шторке.
- Свои правила маршрутизации: через VPN / напрямую / блок.
- Режим разработчика: диагностика по шагам, конфиг Xray, журнал соединений.

**Убрано из Yumi**
- Приложение для телевизора и пульт, замер скорости, обновления с GitHub Yumi, отдельный список
  серверов для мобильной сети, отправка журнала в Telegram автора Yumi.

---

First Avaca release. The app started as a fork of [Yumi](https://github.com/GXUser7/yumi) and now
has its own package id, `app.avaca.vpn`: it installs next to Yumi, not over it.

- **Core:** Xray-core and OpenFlux in one `avacacore.aar`, built from sources in this repository;
  SYN retried after ~3 s instead of 16 s, so switching apps no longer drops the connection.
- **Subscriptions:** provider JSON passed to the core as written (outbound, `dialerProxy`, routing,
  DNS); XHTTP `extra`, Final Mask, Hysteria2 `pinSHA256`; `/<uuid>/json` documents attached to link
  servers automatically; provider DNS raced against your own DoH; `avaca://` links.
- **Interface:** two designs (Avaca and Git) chosen on first launch or in Settings → Appearance;
  seven app icons; own routing rules; developer-mode diagnostics, Xray config and connection journal.
- **Removed from Yumi:** the TV app and remote, the speed test, updates from Yumi's GitHub, the
  separate mobile-network server list, sending the journal to the Yumi author's Telegram.
