# Changelog — EwwoNet для Android

## v2.10.270 (2026-12-28)
- Обновление поверх ядра с прямым маршрутом (`laneDirect`, без прокси) для `24h.tv` (**24ТВ**), `smotreshka.tv`, `peers.tv`, `limehd.tv`, `premier.one`, `more.tv` и экспортом `ProxyAddr()` (`versionCode 210270`, пересобран `ewwocore.aar`).

## v2.10.269 (2026-12-28)
- **Стабилизация пула прокси (`versionCode 210269`, пересобран `ewwocore.aar`):** убраны фоновая проба YouTube на старте VPN и вызовы `RecordDialFailure` / `RotateNode` против глобального пула прокси, которые могли вызывать ротацию рабочих узлов и обрывы соединений. Пассивный 30-минутный откат `androidYouTubeOverseasUntil` (строго при реальном сбое YouTube desync, без трогания пула прокси) сохранён.

## v2.10.268 (2026-12-28)
- **Автоисправление YouTube без `WinDivert` (`versionCode 210268`, пересобран `ewwocore.aar`):**
  - В Go-ядро добавлена фоновая проверка `TriggerAndroidYouTubeProbe` (`GET https://www.youtube.com/generate_204` через прямой ByeDPI socket desync). Если прямой путь не отвечает, сбрасывается или блокируется, ядро автоматически переводит **все** YouTube-хосты (`youtube.com`, `youtubei.googleapis.com`, `googlevideo.com`, `ytimg.com`, `ggpht.com`) на проверенный зарубежный прокси-туннель на `30 минут` (мгновенно, без 6-секундных зависаний и минутных сбросов).
  - Также переключение на 30 минут включается после первого реального сбоя desync на любом YouTube-хосте; при ручном сканировании (`TriggerScan`) или через 30 минут выполняется свежая перепроверка.
  - Для `www.youtube.com` и `youtubei.googleapis.com` на Android без ядра уменьшен таймаут прямого коннекта (`2500 мс → 1500 мс`).
  - Поведение Windows с `WinDivert` не изменено.

## v2.10.267 (2026-12-28)
- Сохранение найденных рабочих узлов и пулов при обновлении (`versionCode 210267`): в `AssetBootstrap.kt` убрана перезапись `verified_overseas_pool.json`, `working_sources.json`, `working_dns_pool.json`, `working_desync_strategies.json` и `knowledge_base.json` при смене версии — файлы засеваются из APK только если отсутствуют или повреждены (`< 3` байт). При запуске Go-ядро (`preloadVerifiedPool` + Stage 1A) сначала перепроверяет сохранённые узлы и только затем ищет новые.
- Добавлена кнопка **«О программе»** на главном экране (сетка `2×2` в нижнем блоке); нажатие сразу открывает официальный сайт `https://ewwonet.ewwo.workers.dev/` в новом окне/вкладке браузера (`FLAG_ACTIVITY_NEW_TASK`).
- Добавлен unit-тест `AssetBootstrapTest`.

## v2.10.266 (2026-12-27)
- Синхронное обновление поверх ядра `EwwoNet v2.10.266` (`versionCode 210266`).
- Устранено превентивное переключение YouTube (`www.youtube.com` / `googlevideo.com`) с прямого desync на зарубежный прокси при не-охлаждённом `ToolDesync` (исправляет гео-блок на RU/СНГ-видео без ручных переключений).
- При реальном откате YouTube на зарубежный прокси внутри одного скоростного тира мягко предпочитаются `DE` и страны с общим RU/EU каталогом (`CZ, LV, LT, EE, IL, AM, GE, KZ`) без белых списков и с жёстким сохранением чёрного списка.

## v2.10.265 (2026-12-27)
- Переход на постоянную релизную подпись (`ewwonet-release.jks`, вне Git) для бесшовных обновлений поверх без удаления (`versionCode 210265`).
- Поддержка обновлений через GitHub Releases (`github.com/UpDate0909/EwwoNetAndroid/releases/download/` и `objects.githubusercontent.com` / `release-assets.githubusercontent.com`) в `internal/updater`.
- Сохранение проверенного обновления в `updates/pending_update.json` — при следующем запуске баннер установки появляется сразу без повторного скачивания (ограничение ОС Android: системное окно `PackageInstaller` требует подтверждения пользователя).
- Убраны жёсткие пути с именем пользователя ОС из `build_aar.ps1` и `build_apk.ps1`; добавлен скрипт релизной сборки `scripts/build_release_apk.ps1`.

## v2.10.264 (2026-12-27)
- Синхронное обновление поверх исправленного ядра `EwwoNet v2.10.264` (`versionCode 210264`).
- **Исправлены критические сбои VPN-петли, DNS-дедлока и падений на Android (`EwwoNet` Go Core):**
  - Сериализация `StartVPNWithFD` / `StopVPN` / `StopCore` (`vpnMu`, `lifecycleMu`) и снятие `SocketProtector` строго **после** закрытия TUN FD — исключена гонка, при которой VPN запускался без `protect(fd)` с бесконечной петлёй сокетов.
  - `BindPacketConnToPhysicalNIC` теперь возвращает ошибку, если Android `VpnService.protect(fd)` вернул `false`; добавлена защита от `nil`-pointer panic в `amneziawg` на IPv4-only устройствах (`safePeekSocketFd4/6`).
  - Устранена взаимная рекурсия/дедлок bootstrap DoH (`filterAllowedBootstrapIPs` с re-entrancy guard и без удалённого GeoIP для проверенных `BootstrapDoHIPs`).
  - `pkg/mobilecore`: привязка `Router` к свободному порту `127.0.0.1:0` (исключён конфликт порта `9090`), `NewPhysicalBootstrapDialer` для `ProtocolManager`, `SetLocalLANResolver(tun.ListenLANPacketPhysical, ...)`, закрытие idle HTTP-соединений в `DoHClient`/`harvester`/`updater`, трекинг фоновой горутины `WarmupNodes` в `bgWG`.
  - Поддержка сертификатов Conscrypt APEX `/apex/com.android.conscrypt/cacerts` на Android 14+ (`ca_android.go` через `SSL_CERT_DIR`).
  - `internal/tun/manager_other.go` и `netstack.go`: закрытие `tunFD` на всех путях ошибки, обязательный `SetNonblock`, авто-остановка `Netstack` при фатальной ошибке чтения TUN, пул буферов `sync.Pool` (2×64 КиБ) для UDP и увеличенный таймаут TLS ClientHello peek (`180 мс`) на мобильной сети.
  - `internal/dns/lan_resolve.go`, `internal/checker/checker*.go`, `internal/protocols/masque/connect_ip.go`, `internal/desync/pool.go`: убраны незащищённые `net.DefaultResolver` / `ListenMulticastUDP` на Android, исправлен ложноположительный `hasGlobalIPv6Route()`, внедрён DoH-резолвер и аудит/эвикция в `StrategyPoolManager`.
  - `internal/desync/socket_unix.go`, `router_desync*.go`, `router_tun.go`, `router_warmup.go`: защита от потери байта ClientHello при частичной записи `MSG_OOB`, увеличенный таймаут `IP_TTL`-ретрансмиссии (2000 мс) на мобильной сети, исправление гонки `Write`/`Read` дедлайна, пропуск лишнего DoH-резолва в `syncTunBypasses` на Android и лимит волн при пустом пуле (3 волны / 90 с).
- **Исправления Android-оболочки (`EwwoNetAndroid`):**
  - `VpnTileService.kt`: переход на `startActivityAndCollapse(PendingIntent)` для Android 14+ (API 34+).
  - `EwwoVpnService.kt` + `CoreBridge.kt`: флаг `cancelRequested` от гонки `ACTION_START`/`ACTION_STOP` и неблокирующий `stopVpnAsync()` в `onDestroy()` (защита от ANR).
  - `MainActivity.kt`: отложенный запуск `EXTRA_REQUEST_VPN` до готовности ядра и мгновенное отображение состояния кнопки питания.
  - `AssetBootstrap.kt`: обновление `knowledge_base.json` при смене версии приложения (очистка старых записей от `v2.10.237`).
  - `scripts/build_aar.ps1`, `scripts/build_apk.ps1`, `app/build.gradle.kts`, `gradle.properties`, `local.properties`: автоопределение установленных Android SDK/NDK/Build-Tools/JDK и Gradle.

## v2.10.237 (2026-12-06)
- Синхронное обновление поверх ядра `EwwoNet v2.10.237` (`versionCode 210237`).
- **Сквозная защита малого пула во всех путях набора (`manager_antigravity_dial.go`, `manager_updater_dial.go`, `router_overseas_replay.go`):**
  - Единые таймауты `attemptTimeoutForOverseasDial` и мягкий откат `softCooldown` при единичном таймауте (`IsTransientDialTimeoutError`) для `DialOverseasForAntigravity`, `DialOverseasExcluding` и `Hedged overseas backup`.
- **Точная подгонка кнопки «Поблагодарить» (`activity_main.xml`):**
  - Веса нижней пары кнопок `0.86 / 1.14` и `minWidth="0dp"` устранили обрезку `Поблагодари...` на экранах `360dp`.

## v2.10.236 (2026-12-06)
- Синхронное обновление поверх ядра `EwwoNet v2.10.236` (`versionCode 210236`).
- **Анти-шторм прогрева и устойчивость малого пула (`router_warmup.go`, `manager`):**
  - Фиксация `lastFullWarmupAt` при истечении `DeadlineExceeded` (при наличии проверенных/активных узлов) и лимит до 2 волн / `75s` на Android — исключён повторный шторм сканирования каждые 4 секунды.
  - Расширен таймаут попытки `DialOverseas`/`DialOverseasForHost` для `E2EVerified` шифрованных протоколов и малых пулов (`<= 12` узлов) с мягким `softCooldown` при единичном таймауте для стабильной работы Qwen, Google Sign-In (NumBuster) и YouTube.
- **Полировка UI для экранов `360dp` (`activity_main.xml`):**
  - Веса и шрифт `11sp` на плашках (`YouTube: Десинк` без обрезки) и однострочные кнопки `Поделиться` / `Поблагодарить` (`12sp`).

## v2.10.235 (2026-12-06)
- Синхронное обновление поверх ядра `EwwoNet v2.10.235` (`versionCode 210235`).
- **Упрощённая нижняя панель (`activity_main.xml`, `MainActivity.kt`):**
  - Удалена кнопка «Страна выхода» (устройство всегда использует `AUTO`-приоритет стран и мгновенный failover); внизу оставлены полноширинная «Обновить узлы» и две симметричные кнопки «Поделиться» и «Поблагодарить» + ссылка разработчика `Ewwo`.
- **Повышение количества и стабильности прокси + исправления NumBuster/Qwen (`v2.10.235` Core):**
  - Предфильтрация спам-UUID/неподдерживаемых шифров `aes-128-cfb`, защита от 2-минутных сканирований-штормов и `MASQUE`-спама на Android, расширенные квоты E2E (`420`/`320`), общий зарубежный фоллбэк и единый OAuth-пин для Google GMS/Chrome (`clientservices`, `optimizationguide-pa`, `play`) и поддержка `umeng.com`/`aliyun*` для мобильного Qwen.

## v2.10.234 (2026-12-06)
- Синхронное обновление поверх ядра `EwwoNet v2.10.234` (`versionCode 210234`).
- **Минималистичный одноэкранный интерфейс (`activity_main.xml`, `MainActivity.kt`, `StatusFormatter.kt`):**
  - Оставлены заголовок `EWWONET`, бейдж версии `v2.10.234`, чистая кнопка питания без внутренних фоновых статусов, 3 компактных индикатора (`Браузер`, `ИИ`, `YouTube`) и баннер автообновления OTA; скрыты футер-меню, статус-пилюля в шапке и диагностические панели/логи.
  - Нижняя часть экрана сбалансирована сеткой `2×2` из 4 кнопок (`Страна выхода`, `Обновить узлы`, `Поделиться`, `Поблагодарить`) и кликабельной подписью разработчика `Ewwo`.
- **Исправление мобильной маршрутизации (`v2.10.234` Core):**
  - Активный отказ `IPv6` в TUN (`TCP RST+ACK` / `ICMPv6 Unreachable`) и принудительный перевод зарубежного QUIC `UDP:443` на `IPv4 TCP`.
  - Прямой не-CDN маршрут для сайтов Cloudflare Workers/Pages (`ewwonet.ewwo.workers.dev`), исправление входа и чата Qwen (`passport.qwen.ai`, `api.qwen.ai`, `dashscope*.aliyuncs.com`, `20s` таймаут ИИ-ответа), а также единый выходной IP для входа через Google OAuth/GMS/WebView.

## v2.10.233 (2026-12-06)
- Синхронное обновление поверх ядра `EwwoNet v2.10.233` (`versionCode 210233`).
- **Стабильный поиск и Live UI на YouTube (`netstack.go`):** агрессивный сторожевой таймер зависаний (`8–12s`) сужен строго до потоковых видео-шард (`googlevideo.com` / `c.youtube.com` без `redirector`), а долгоживущим HTTP/2 сокетам `youtubei.googleapis.com` / `www.youtube.com` / `i.ytimg.com` / `yt3.ggpht.com` назначен мягкий порог (`45s`), исключающий обрыв поисковых запросов и UI-пулов Cronet.
- **Оптимизация фонового прогрева и ротации (`router_warmup_maintain.go`, `pool.go`, `router_overseas_replay.go`):** устранены лишние повторные 3200-нодовые сканирования чаще 1 раза в 8 минут при живом пуле (`>= 6` шлюзов), расширено окно `ReportVideoFailure` (`4m`) и добавлен приоритет `GoogleClean` в фоллбэк-выборке.

## v2.10.232 (2026-12-06)
- Синхронное обновление поверх ядра `EwwoNet v2.10.232` (`versionCode 210232`).
- **Анти-зависание воспроизведения видео (`netstack.go`, `pool.go`, `router_tun.go`, `wintun_other.go`):** добавлен сторожевой таймер пост-хендшейковых зависаний медиа-потоков YouTube/GoogleVideo (быстрый сброс застрявшего сокета за 8–12 с вместо 13-минутного ожидания буферизации) + ускоренный TCP KeepAlive (`15s`); при повторных зависаниях шард ByeDPI автоматически переключает стратегию и инициирует фоновую адаптацию (`ReportVideoFailure`).
- **Исправление 8-часового зависания фонового прогрева и очистки пула прокси (`router_warmup.go`, `router_warmup_maintain.go`, `manager_cooldown.go`, `manager_candidates.go`):** добавлены жёсткие контекстные лимиты на все ожидания `WarmupNodes`/`checkpointVerifiedPool`, живая E2E-перепроверка топ-узлов в `MaintainPoolOrWarmup` со сбросом кэшированной скорости у упавших шлюзов и приоритетом низкопинговых узлов (<=800 мс) над далёкими азиатскими узлами.

## v2.10.231 (2026-12-06)
- Синхронное обновление поверх ядра `EwwoNet v2.10.231` (`versionCode 210231`).
- **Исправление YouTube Shorts и прямых эфиров без root (`strategy.go`, `socket_desync.go`, `pool.go`, `router_tun.go`, `router_kernel_stats.go`):** запрещён `FakeTTL == 1` для сокетного ByeDPI-обхода на Android (`FakeTTL >= 2`, переживающий домашний Wi-Fi/NAT роутер); включён принудительный дроп QUIC `UDP:443` для YouTube, `googlevideo.com` и `youtubei.googleapis.com` даже при наличии UDP-прокси; запрещён глобальный перевод потоков на медленные узлы `< 10 Мбит/с` при сбоях отдельных шард.
- **Автовключение после обновления и установки (`PackageBootReceiver.kt`, `MainActivity.kt`):** добавлен приёмник `MY_PACKAGE_REPLACED` / `BOOT_COMPLETED` для автоматического перезапуска VPN после обновления APK или перезагрузки, а также автоматический запуск/запрос VPN при первом открытии приложения.

## v2.10.230 (2026-12-06)
- Синхронное обновление поверх ядра `EwwoNet v2.10.230` (`versionCode 210230`).
- **Настоящий сокетный ByeDPI-обход YouTube без root:** в `VpnService`-ядро (`mobilecore` + `internal/desync`) добавлены непривилегированные сокетные техники без root — `IP_TTL` / `IPV6_UNICAST_HOPS` Disorder (снижение TTL первого сегмента ClientHello с гарантированным откатом исходного TTL), `MSG_OOB` (срочный байт через `sendmsg` с флагом `MSG_OOB`) и автономная генерация/эволюция сокетных стратегий (`Engine: "socket"`).
- **Быстрый YouTube с безопасным фоллбэком:** YouTube и Shorts на телефоне сначала проходят через самообучаемый ByeDPI-обход по прямому каналу, а при жёсткой блокировке оператором автоматически переключаются на зарубежный туннель `laneOverseas`; все остальные зарубежные сайты, мессенджеры и приложения по-прежнему строго скрывают IP через зарубежные узлы.

## v2.10.229 (2026-12-05)
- Синхронное обновление поверх ядра `EwwoNet v2.10.229` (`versionCode 210229`).
- **Ранжирование без port-80 CDN-ретрансляторов:** в общие, ИИ- и Antigravity-пулы добавлено понижение приоритета подсетей Cloudflare Anycast (`isCDNOrCloudflareRelayNode`, включая `188.114.96.0/20`, `104.16.0.0/12`, `172.64.0.0/13`) ниже прямых `:443` шифрованных туннелей, снижая задержки на старте подключения.

## v2.10.228 (2026-12-05)
- Синхронное обновление поверх ядра `EwwoNet v2.10.228` (`versionCode 210228`).
- **Стабильный выбор узлов и защита от ложных переключений:** отмена запроса и ответы целевых доменов `NXDOMAIN`/`host unreachable` больше не вращают рабочий узел; быстрые измеренные узлы `DE`/`FR` всегда стоят выше нетестированных `0 Мбит/с` `HK`/`MY`, а plaintext VLESS `:80` (`security=none`) исключается из строгих ИИ-пулов при наличии шифрованных TLS-узлов.

## v2.10.227 (2026-12-05)
- Синхронное обновление поверх ядра `EwwoNet v2.10.227` (`versionCode 210227`).
- **Закрыты дыры утечки реального IP и отказы сторонних приложений:** все зарубежные домены, raw не-РФ IPv4-подключения и сторонние приложения при активной зарубежной защите жёстко маршрутизируются через `laneOverseas` со строгим fail-closed (включая non-443 UDP и блокировку DNS-over-QUIC `UDP:853` в Netstack), тогда как РФ-домены и сырые российские IPv4 по базе RIPE (`7 433` диапазонов) остаются прямыми; снижен таймаут перебора мёртвых узлов (`2.5 с`) и добавлено обновление seed-пулов в `AssetBootstrap` при апдейте версии.
- **Стартовый экран:** добавлена кнопка **«Поделиться приложением»** (`FileProvider`, отправка локального/установленного `.apk` знакомым), а кнопка **«Поблагодарить автора»** перенесена на главный экран.

## v2.10.226 (2026-12-05)
- Синхронное обновление поверх ядра `EwwoNet v2.10.226` (`versionCode 210226`).
- В ядро `mobilecore` добавлена не-CDN ротация зарубежных узлов (`NewRotatingFallbackDialer` / `DialOverseasExcluding` с исключением застрявшего ретранслятора на 5 мин и `CloseIdleConnections()`), устраняющая зависание фоновой загрузки `.apk` с `workers.dev` на Cloudflare-CDN узлах.

## v2.10.225 (2026-12-05)
- Синхронное обновление поверх ядра `EwwoNet v2.10.225` (`versionCode 210225`).
- Добавлено фоновое автообновление APK внутри приложения по схеме ПК-версии: ядро `mobilecore` (`updater.Manager` с fallback через зарубежные узлы) само проверяет сайт, скачивает `.apk` и проверяет `SHA-256` и целостность `AndroidManifest.xml`, на главном экране отображается баннер загрузки/установки, а кнопка установки запускает системный установщик Android через `FileProvider` (`REQUEST_INSTALL_PACKAGES`).

## v2.10.223 (2026-12-05)
- Синхронное обновление поверх ядра `EwwoNet v2.10.223` (`versionCode 210223`).
- Исправлено залипание устаревших автоопределённых записей `direct` в базе знаний (`play-fe.googleapis.com`, `fcmregistrations.googleapis.com`, `android.googleapis.com`): при `FailCount > 0` на автозаписи или таймауте ТСПУ в `laneDirect` трафик автоматически переключается на `dialOverseasForTarget` с полным сохранением прямого выхода для РФ, LAN, локальных и прямых игровых доменов.
- В `TunShouldBypassUDPForApp` добавлен отсев QUIC UDP:443 к синтетическому диапазону `198.18.0.0/15` без доменной подсказки для корректного fallback на TCP SNI.

## v2.10.222 (2026-12-05)
- Синхронное обновление поверх ядра `EwwoNet v2.10.222` (`versionCode 210222`).
- Устранён отказ авторизации и работы Google-сервисов на Android (`accounts.google.com`, `oauth2.googleapis.com`, `clients*.google.com`, `play-fe.googleapis.com`, `play-lh.googleusercontent.com`, `www.google.com`, `fonts.googleapis.com`, `lh3.googleusercontent.com` и неименованные Google IP): при недоступности строгого узла Antigravity IDE (`DialOverseasForAntigravity`) ядро на Android автоматически переключается на общий проверенный overseas-пул `DialOverseas` (с сохранением строгой изоляции для CloudCode/Gemini/AI-хостов).

## v2.10.221 (2026-12-05)
- Синхронное обновление поверх ядра `EwwoNet v2.10.221` (`versionCode 210221`).
- Полная работоспособность YouTube (видео, Shorts, прямые трансляции), Discord и зарубежных приложений без kernel WinDivert: автоматический прямой перевод `YouTube`/`GoogleVideo`/`Discord` в `laneOverseas` сразу после готовности зарубежного узла (`overseasDialAddrForTarget` для `IsYouTubeDomain`), снятие десктопного порога 10 Мбит/с для `hasFastMediaNodes` на Android и мгновенный `tryHealConnectionForOS` без петли userspace socket-split.
- Улучшена совместимость всех установленных Android-приложений: `shouldBypassMobileQUIC443` отклоняет HTTP/3 `UDP:443` в пользу TCP HTTP/2 при отсутствии проверенного UDP-релея (`HasEligibleOverseasUDP`), увеличено время жизни reverse-кэша IP->домен (`minIPDomainHintTTL = 10m`) и добавлен TCP RST на Android Private DNS `TCP:853` (`shouldResetAndroidDoTPort`) для удержания DNS внутри TUN-резолвера.
- В `StatusFormatter.formatYouTubePill` и `MainActivity` добавлено честное Zero-Mock отображение статуса `YouTube: Прокси (<скорость> Мб/с)` (вместо ложного `4K`, пока скорость ниже порога 4K) с зелёным индикатором `overseas_fast`.

## v2.10.220 (2026-12-05)
- Синхронное обновление поверх ядра `EwwoNet v2.10.220` (`versionCode 210220`).
- В `EwwoVpnService` добавлен ограниченный 180-секундный `PARTIAL_WAKE_LOCK` (`WAKE_LOCK`, автоосвобождение при остановке/разрушении сервиса), предотвращающий замерзание прогрева прокси в Doze при блокировке экрана.
- Устранены ложные блокировки `mtalk.google.com` / `stun.l.google.com` / `play.google.com`, добавлена защита сокетов AmneziaWG (`ProtectSocketFD`), чтение `/proc/meminfo`, отсев недоступного глобального IPv6 и троттлинг не-DNS мусора на порту 53.

## v2.10.219 (2026-12-05)
- Первая полная сборка Android-версии (`com.ewwo.ewwonet`, `versionCode 210219`) поверх ядра `EwwoNet v2.10.219`.
- Добавлен универсальный `gomobile` мост `ewwocore.aar` (`arm64-v8a`, `armeabi-v7a`, `x86_64`) через `ewwonet/pkg/mobilecore` и адаптеры `!windows` (`procmon_other.go`, `sysproxy_other.go`, `antigravity_other.go`, `wintun_other.go`, `manager_other.go` с `StartWithFD`).
- Реализован системный `EwwoVpnService` (`foregroundServiceType="specialUse"`, защита сокетов от петли, IPv6-ловушка утечек, Quick Settings `VpnTileService`) и Material 3 интерфейс с Zero-Mock телеметрией.
