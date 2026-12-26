# StarRestart

**Lightweight, high-performance auto-restart plugin for Minecraft servers (1.16.5 — 26.3+).**  
Designed for high-population servers (300+ players) running **Paper, Purpur, Leaf, Gale, Spigot and Folia**.

---

### Compatibility

| Platform | Versions | Java | Weight |
| :--- | :--- | :--- | :--- |
| Paper, Purpur, Leaf, Gale, Spigot, Folia | `1.16.5` — `26.3+` | Java `17+` | `~33 KB` |

---

### Key Features
* **Zero Lag:** No bloated shaded libraries. All messages, titles, and BossBars are cached and broadcast without impacting TPS.
* **Built-in Localization (`en` / `ru`):** Switch between English (`messages_en.yml`) and Russian (`messages_ru.yml`) directly in `config.yml` and apply via `/sr reload`.
* **Folia & Modern API Ready:** Native support for Folia's regional multithreading and Adventure API / MiniMessage (including true gradients inside BossBar, ActionBar, Title, and chat).
* **Smart Delay (Anti-AFK):** Postpones scheduled restarts during peak player counts while ignoring AFK players (**EssentialsX & CMI** supported) and preventing infinite delays (`max-delays`).
* **TPS Watchdog:** Triggers an emergency restart on severe TPS drops, featuring a configurable startup grace period (`startup-grace-seconds`) to ignore heavy chunk loading on boot.
* **Integrations:**
  * **PlaceholderAPI:** Display remaining restart time in scoreboards and tab lists.
  * **BungeeCord / Velocity:** Transfer players to a lobby server before shutdown instead of kicking them.
  * **Async Discord Webhooks:** Send embed notifications without blocking the main server thread.
  * **Pre & Post-Restart Commands:** Execute console commands right before shutdown and after startup.

---

### Commands & Permissions
Base command: `/starrestart` (aliases: `/sr`, `/srestart`, `/autorestart`)  
Required permission: `starrestart.admin` (granted to `op` by default)

| Command | Description |
| :--- | :--- |
| `/sr now` | Start an emergency 5-second restart countdown |
| `/sr start <sec>` | Start a manual restart timer for `<sec>` seconds |
| `/sr delay <sec>` | Add extra seconds to the active countdown |
| `/sr stop` | Cancel the active manual or emergency countdown |
| `/sr time` | Check the remaining time until the next restart |
| `/sr reload` | Reload `config.yml`, language files, and `sounds.yml` |

---

### Placeholders (PlaceholderAPI)
* `%starrestart_time%` — Formatted time remaining until restart *(e.g. `14m 30s`)*
* `%starrestart_seconds%` — Remaining time in seconds *(e.g. `870`)*

---

### Installation & Auto-Restart
1. Download **`StarRestart.jar`** from the **Releases** section on the right.
2. Put it into your `plugins/` folder and start the server.
3. Configure `config.yml` (`language: "en"` or `"ru"`), `messages_en.yml` / `messages_ru.yml`, and `sounds.yml` inside `plugins/StarRestart/`, then run `/sr reload`.

> **Important:** When the countdown reaches `0s`, the plugin runs `save-all flush` and safely shuts down the server (`Bukkit.shutdown()`). Hosting panels like **Pterodactyl** restart it automatically. For local hosting, wrap your startup script in a loop:
>
> **Linux (`start.sh`):**
> ```bash
> while true; do java -Xms4G -Xmx4G -jar server.jar --nogui; sleep 3; done
> ```
> **Windows (`start.bat`):**
> ```bat
> :loop
> java -Xms4G -Xmx4G -jar server.jar --nogui
> timeout /t 3 /nobreak >nul
> goto loop
> ```

---

<details>
<summary><b>🇷🇺 Документация на русском языке (нажмите, чтобы открыть)</b></summary>

### Совместимость

| Ядра | Версии | Java | Вес файла |
| :--- | :--- | :--- | :--- |
| Paper, Purpur, Leaf, Gale, Spigot, Folia | `1.16.5` — `26.3+` | Java `17+` | `~33 КБ` |

### Основные возможности
* **Нулевая нагрузка:** Без тяжелых вшитых библиотек. Сообщения, Title и BossBar кэшируются и рассылаются без нагрузки на TPS.
* **Два языка из коробки (`en` / `ru`):** Переключение между английским (`messages_en.yml`) и русским (`messages_ru.yml`) прямо в `config.yml` с применением через `/sr reload`.
* **Поддержка Folia и современных ядер:** Нативная работа с региональной многопоточностью Folia и Adventure API / MiniMessage (включая градиенты внутри BossBar, ActionBar, Title и чата).
* **Умная отсрочка с учетом AFK (Smart Delay):** Переносит плановый рестарт в пик онлайна, игнорируя AFK-игроков (**EssentialsX и CMI**) и защищая сервер от бесконечных переносов (`max-delays`).
* **Защита по TPS (TPS Watchdog):** Запускает экстренный рестарт при критическом падении TPS, но игнорирует прогрузку мира при старте сервера (`startup-grace-seconds`).
* **Интеграции:**
  * **PlaceholderAPI:** вывод оставшегося времени в таб и скорборд.
  * **BungeeCord / Velocity:** автоматический переброс игроков в лобби перед выключением сервера.
  * **Асинхронный Discord Webhook:** отправка Embed-карточек в канал Discord без нагрузки на основной поток.
  * **Авто-команды:** выполнение консольных команд до остановки и после включения сервера.

### Команды и права
Основная команда: `/starrestart` (алиасы: `/sr`, `/srestart`, `/autorestart`)  
Право доступа: `starrestart.admin` (по умолчанию выдается `op`)

| Команда | Описание |
| :--- | :--- |
| `/sr now` | Запустить экстренный рестарт через 5 секунд |
| `/sr start <сек>` | Запустить ручной таймер перезагрузки |
| `/sr delay <сек>` | Добавить время к текущему таймеру |
| `/sr stop` | Отменить активный обратный отсчет |
| `/sr time` | Узнать оставшееся время до рестарта |
| `/sr reload` | Перезагрузить `config.yml`, языковые файлы и `sounds.yml` |

### Плейсхолдеры (PlaceholderAPI)
* `%starrestart_time%` — форматированное время до рестарта *(например: `14 мин. 30 сек.`)*
* `%starrestart_seconds%` — оставшееся время в секундах *(например: `870`)*

### Установка и автоперезапуск
1. Скачайте **`StarRestart.jar`** из раздела **Releases** справа.
2. Поместите файл в папку `plugins/` и запустите сервер.
3. Настройте `config.yml` (`language: "en"` или `"ru"`), `messages_en.yml` / `messages_ru.yml` и `sounds.yml` в папке `plugins/StarRestart/`, после чего пропишите `/sr reload`.

> **Важно:** На `0 сек.` плагин сохраняет миры (`save-all flush`) и безопасно выключает сервер (`Bukkit.shutdown()`). Панели хостинга вроде **Pterodactyl** перезапустят его автоматически. Для локального запуска используйте цикл:
>
> **Linux (`start.sh`):**
> ```bash
> while true; do java -Xms4G -Xmx4G -jar server.jar --nogui; sleep 3; done
> ```
> **Windows (`start.bat`):**
> ```bat
> :loop
> java -Xms4G -Xmx4G -jar server.jar --nogui
> timeout /t 3 /nobreak >nul
> goto loop
> ```

</details>

---

Developed by **\_Leizik\_**
