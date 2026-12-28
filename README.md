# EwwoNet для Android — Автономный ускоритель интернета и умной маршрутизации

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024–35)-3DDC84?style=flat-square&logo=android&logoColor=white)](#)
[![Version](https://img.shields.io/badge/Version-v2.10.268-22C55E?style=flat-square)](https://github.com/UpDate0909/EwwoNetAndroid/releases)
[![Core](https://img.shields.io/badge/Core-Go%201.27%20%2B%20Kotlin%20%2B%20gVisor-00ADD8?style=flat-square)](#стек-технологий-и-инженерные-решения)
[![Telegram](https://img.shields.io/badge/Telegram-%40UpDate0909-26A5E4?style=flat-square&logo=telegram)](https://t.me/UpDate0909)
[![Donate](https://img.shields.io/badge/%D0%9F%D0%BE%D0%B1%D0%BB%D0%B0%D0%B3%D0%BE%D0%B4%D0%B0%D1%80%D0%B8%D1%82%D1%8C-%D0%9D%D0%B0%20%D0%BA%D0%BE%D1%84%D0%B5-FF6B6B?style=flat-square)](https://ewwonet.ewwo.workers.dev/donate/)

> **Официальный репозиторий релизов Android-версии EwwoNet.**  
> **Версия для Windows:** [UpDate0909/EwwoNetWindows](https://github.com/UpDate0909/EwwoNetWindows)  
> **Официальный сайт:** [ewwonet.ewwo.workers.dev](https://ewwonet.ewwo.workers.dev/)  
> **Разработчик:** [@UpDate0909](https://t.me/UpDate0909) · [Поблагодарить / На кофе ☕](https://ewwonet.ewwo.workers.dev/donate/)

> *Исходный код открыт по лицензии **Source-Available** ([LICENSE](LICENSE)): можно свободно изучать архитектуру, запускать тесты и собирать для личного некоммерческого использования. Коммерческое использование, перебрендирование и перепродажа запрещены.*

---

## Что это за проект

**EwwoNet для Android** — мобильный клиент на базе общего с Windows-версией высокопроизводительного Go-ядра (`ewwocore.aar`, собранного через `gomobile` для `arm64-v8a` и `armeabi-v7a`). Проект полностью спроектирован и реализован **одним разработчиком**.

Приложение создаёт изолированный локальный туннель без root-прав через Android `VpnService` + `gVisor Netstack`, автоматически находит рабочие каналы, фильтрует DNS и поддерживает стабильную связь в мобильных и Wi-Fi сетях.

---

## Скачивание и обновление по воздуху

- **Актуальный APK (Android 7.0+, `arm64-v8a` / `armeabi-v7a`):** [Releases → EwwoNet_v2.10.268.apk](https://github.com/UpDate0909/EwwoNetAndroid/releases/latest)
- **Постоянная релизная подпись:** все сборки начиная с `v2.10.265` подписываются постоянным release-ключом — последующие обновления ставятся поверх без удаления. *(Если на смартфоне стояла старая тестовая `v2.10.237`, удалите её один раз перед установкой `v2.10.265`.)*
- **Обновление по воздуху (OTA):**
  - В фоне скачивает новую версию из GitHub Releases / официального сайта и проверяет `SHA-256`, размер и структуру ZIP/`AndroidManifest.xml`.
  - Сохраняет состояние в `updates/pending_update.json` — если пользователь закрыл баннер, при **следующем запуске** приложение снова сразу предлагает установку без повторного скачивания. *(Из-за политики безопасности ОС Android системное окно подтверждения `PackageInstaller` всегда требует нажатия пользователя.)*

---

## Какие приложения и сервисы работают стабильно

- **YouTube / Shorts / Live:** встроенный непривилегированный ByeDPI-обход (`IP_TTL` disorder, `MSG_OOB`, TLS record split) без root-доступа с автоматическим переключением на быстрый внешний канал при жёсткой фильтрации оператора.
- **ИИ-сервисы:** `Gemini`, `ChatGPT`, `Claude`, `Qwen`, `Perplexity`, `Grok`, `DeepSeek` — с выделенными проверками чистоты выходных адресов.
- **Браузеры и Google-сервисы:** `Chrome`, `Google Play`, `GMS` / OAuth-вход (единый стабильный IP для авторизации).
- **Мессенджеры и соцсети:** `Telegram`, `WhatsApp`, `Discord` и др.
- **Российские сайты и локальная сеть:** работают напрямую без лишнего хопа.

---

## Архитектура мобильного клиента

```mermaid
flowchart TD
    UI["Kotlin UI (Android 7–15)<br/>1 экран · Quick Settings Tile · OTA Banner"] <-->|"In-Process Virtual API<br/>(0 открытых TCP-портов для UI)"| Core["ewwocore.aar (Go 1.27 + gomobile)<br/>arm64-v8a · armeabi-v7a"]
    VPN["Android VpnService<br/>tun0 (198.18.0.2/24 + IPv6 blackhole)"] <-->|"Non-blocking FD + gVisor Netstack"| Core
    Core --> Protect["SocketProtector (VpnService.protect)<br/>Гарантия отсутствия петель трафика"]
    Core --> DNS["DoH / SmartDNS + Conscrypt APEX CA<br/>(Android 14/15/16 Ready)"]
    Core --> Lanes["4-полосная маршрутизация<br/>Direct · Socket ByeDPI · Overseas · AI/OAuth"]
    Lanes --> Net["Физический Wi-Fi / LTE / 5G"]
```

---

## Стек технологий и инженерные решения

| Слой | Языки и технологии | Что реализовано |
| --- | --- | --- |
| **Android-оболочка** | `Kotlin`, `AndroidX`, `Material 3`, `Coroutines` | Минималистичный одноэкранный интерфейс, `Quick Settings Tile` (API 34+ `PendingIntent`), `PackageBootReceiver`, безопасный `FileProvider` для OTA-установки |
| **VPN-слой** | `Android VpnService`, `gVisor Netstack` | Неблокирующий TUN FD с авто-остановкой при фатальном обрыве, пул UDP-буферов (`sync.Pool`), активный отказ IPv6 от утечек, перехват DoT/DoQ `:853` |
| **Нативный мост** | `Go 1.27`, `gomobile`, `Android NDK 27` | Сериализация `InitCore`/`StartVPNWithFD`/`StopVPN`/`StopCore` (`vpnMu`, `lifecycleMu`), гарантированный порядок снятия `SocketProtectFunc` после закрытия TUN FD |
| **Совместимость с Android 14+** | `SSL_CERT_DIR` + `/apex/com.android.conscrypt/cacerts` | Автоподключение обновляемых корневых сертификатов Conscrypt APEX в Go `crypto/x509` |
| **Протоколы транспорта** | `uTLS`, `QUIC / HTTP3`, `AmneziaWG`, `MASQUE` | `VLESS` / `Reality`, `VMess`, `Trojan`, `Hysteria2`, `TUIC v5`, `AnyTLS`, `Shadowsocks / SS2022`, `AmneziaWG / WireGuard`, `SOCKS5`, `HTTP`, `TGWS` |
| **Адаптация к мобильной сети** | `Byte-wise TLS Peek`, `RTO-Aware Desync`, `Hunt Budget` | Продлённый ClientHello peek (`180 мс`) для ML-KEM на LTE/5G, таймаут `2000 мс` для `IP_TTL` disorder, лимиты сканирования и конкурентности для экономии батареи и RAM |
| **Сборка и CI-гигиена** | `Gradle 8.12`, `AGP 8.5.2`, `PowerShell` | Автоопределение SDK/NDK/JDK, релизная подпись вне Git, воспроизводимые скрипты `build_aar.ps1` и `build_release_apk.ps1` |

### Политика маршрутизации по странам
- **Чёрный список (строго исключаются):** `RU`, `BY`, `CN`, `IR`, `KP`.
- **Приоритетные страны:** `DE`, `NL`, `FR`, `SE`, `US`, `GB`, `AT`, `PL`, `JP`, `FI`.
- **Безотказность:** при нехватке приоритетных узлов автоматически используются любые доступные узлы мира вне чёрного списка.

---

## Связанные проекты и контакты

- 🖥️ **Windows-версия:** [UpDate0909/EwwoNetWindows](https://github.com/UpDate0909/EwwoNetWindows)
- 🌐 **Официальный сайт:** [https://ewwonet.ewwo.workers.dev/](https://ewwonet.ewwo.workers.dev/)
- 💬 **Telegram разработчика:** [@UpDate0909](https://t.me/UpDate0909)
- ☕ **Поблагодарить / На кофе:** [https://ewwonet.ewwo.workers.dev/donate/](https://ewwonet.ewwo.workers.dev/donate/)

---

*© 2026 EwwoNet · Разработано соло-инженером [@UpDate0909](https://t.me/UpDate0909). Публикуется как официальная витрина релизов и инженерное портфолио.*

---

## Сборка из исходников и тесты

Требования: **Go 1.27+**, **gomobile / gobind**, **JDK 17/21**, **Android SDK (API 35)**, **NDK 27**, **Gradle 8.12**.

Поскольку общее Go-ядро находится в репозитории [EwwoNetWindows](https://github.com/UpDate0909/EwwoNetWindows), склонируйте оба репозитория рядом:

```powershell
git clone https://github.com/UpDate0909/EwwoNetWindows.git EwwoNet
git clone https://github.com/UpDate0909/EwwoNetAndroid.git EwwoNetAndroid
cd EwwoNetAndroid

# 1. Собрать универсальную библиотеку ewwocore.aar (arm64-v8a, armeabi-v7a, x86_64)
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\build_aar.ps1

# 2. Запустить JVM unit-тесты и собрать debug APK
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\build_apk.ps1
```

*(Для релизной подписи создайте собственный `keystore.properties` вне Git и запустите `.\scripts\build_release_apk.ps1`.)*

## Лицензия
Распространяется под лицензией [EwwoNet Source-Available License v1.0](LICENSE).  
Автор и разработчик: **[@UpDate0909](https://t.me/UpDate0909)** · [Поблагодарить / На кофе ☕](https://ewwonet.ewwo.workers.dev/donate/)