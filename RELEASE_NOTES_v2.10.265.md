# EwwoNet v2.10.265 (Android 7.0+)

- **Файл:** `EwwoNet_v2.10.265.apk`
- **Размер:** `18 873 431` байт
- **Архитектуры:** `arm64-v8a`, `armeabi-v7a`
- **SHA-256 файла:** `a959e57c6f7c6820809efd44fe3de021fa7aaff9009a92cf6d77f32319135367`
- **SHA-256 сертификата подписи (постоянный release-ключ):** `f75bd5ab17515b549731842b040bec1c43c0219379abb25b855c23e549163a8a`
- **Windows-версия:** [UpDate0909/EwwoNetWindows](https://github.com/UpDate0909/EwwoNetWindows/releases/tag/v2.10.265)
- **Сайт:** [https://ewwonet.ewwo.workers.dev/](https://ewwonet.ewwo.workers.dev/)
- **Telegram:** [@UpDate0909](https://t.me/UpDate0909)
- **Поблагодарить / На кофе:** [https://ewwonet.ewwo.workers.dev/donate/](https://ewwonet.ewwo.workers.dev/donate/)

> **Важно:** если на телефоне стояла старая тестовая `v2.10.237` (или debug-сборка `v2.10.264`), удалите её один раз перед установкой `v2.10.265`. Все последующие релизы будут ставиться поверх без удаления.

## Изменения v2.10.265
- Переход на постоянную релизную подпись (`versionCode 210265`).
- Поддержка обновлений по воздуху через GitHub Releases (`SHA-256` + проверка ZIP/`AndroidManifest.xml`).
- Сохранение готового обновления между перезапусками — баннер появляется снова при следующем запуске без повторной загрузки.
- Включает все исправления `v2.10.264`: устранение гонки VPN/`protect(fd)`, взаимной рекурсии bootstrap DoH, поддержка Conscrypt APEX CA (Android 14+), исправления `VpnTileService` (API 34+), ANR в `onDestroy()`, `sync.Pool` для UDP и мобильные таймауты ByeDPI.