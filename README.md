<div align="center">

# EvoAssist 2.0.0

---

### Скачать мод / Download

[![Modrinth](https://img.shields.io/badge/Modrinth-1BD96A?style=for-the-badge&logo=modrinth&logoColor=white)](https://modrinth.com/mod/evoassist)
[![GitHub Releases](https://img.shields.io/badge/GitHub_Releases-42464D?style=for-the-badge&logo=github&logoColor=white)](https://github.com/Konnzyy/EvoAssist/releases)

</div>

---

## Русский

Аддон для [EvoPlus](https://modrinth.com/mod/evoplus/) с показателями добычи за час, статистикой наград и замерами боссов, счётчиком убийств, виджетами шотов шахты и шахтёрских рун, целями по шахте, клану и ремёслам, напоминаниями и настройками оформления сообщений в чате.

---

### Возможности

- **Шахта:** блоки, время копания, деньги, шарды и показатели в час. Счётчик учитывает все поддерживаемые источники дохода.
  - **Шоты шахты:** заработок и число срабатываний Эллея или Летучей мыши за текущий период и за всё время.
  - **Шахтёрские руны:** расчётные шансы и сила активных рун с учётом Волшебного факела и зелья шахтёрской удачи.
- **Цели шахты:** блоки, время, деньги и шарды с уведомлениями о выполнении.
- **Боссы и убийства:** замер ХП боссов, время убийства и последний личный урон. Итоги можно отправлять в локальный и клановый чат. Доступны учёт наград и жетонов и счётчик убийств и статистика побед над каждым боссом. Мифические рубины отображаются в статистике боссов и, по желанию, в виджете наград.
- **Клан:** очки, золото и опыт клана за текущий период и за всё время, отдельные цели и статистика прохождений каждого данжа.
- **Рыбалка:** клёв на выбранных локациях, оповещения с переходом на доступные варпы и опыт рыбы по трём измерениям. Цели по уровню питомца или опыту учитывают рыбу выбранного измерения. Учёт опыта в вёдрах можно отключить.
- **Охота:** счётчик душ в инвентаре по всем измерениям и цели по душам для выбранного измерения.
- **Алхимия:** статистика выпитых зелий по каждому виду с общим счётчиком и отдельным сбросом.
- **Напоминания:** виджеты и оповещения о рулетке, ежедневных кредитах и молитве клана.
- **Виджеты:** включение, перемещение и изменение масштаба через EvoPlus. Интерфейс доступен на русском и английском.


В разделе **«Чат»** можно выбрать стандартный цвет Minecraft или HEX, добавить жирный и подчёркивание. Доступен предпросмотр, команда `/chatcolor` отправляется только кнопкой **«Применить»**. Доступны генерация случайного HEX-цвета и история последних пяти применённых цветов. Требуется активный Diamond статус.

Секция **«Градиент сообщений»** автоматически добавляет переход между двумя цветами в обычный, глобальный, клановый и торговый чат DiamondWorld. Требуется активный Diamond статус. Настройки сохраняются локально и используются при следующей отправке. Обозначение канала сохраняется перед градиентом. Для каждого канала есть отдельный переключатель, включённый по умолчанию. Код градиента можно скопировать отдельной кнопкой. Если префикс не помещается в лимит сообщения, отправляется исходный текст без обрезки. Можно сгенерировать случайный градиент, поменять его цвета местами и выбрать одну из пяти последних использованных пар.

Вкладка **«Охота»** содержит два виджета: души всех измерений и прогресс цели по душам выбранного измерения. Цель принимает до **10 000** душ, включая ввод `1.5K`. Подсчёт идёт по текущему инвентарю и предмету на курсоре. Изменения цели применяются при закрытии настроек с подтверждением при наличии прогресса. Цели сохраняются отдельно для PrisonEvo и PrisonEvo Fast.

---

### Установка

Потребуются **Minecraft 26.2**, **Java 25**, **Fabric Loader 0.19.5+**, **Fabric API** и [**EvoPlus 3.3.5+**](https://modrinth.com/mod/evoplus/).

1. Скачайте JAR-файл EvoAssist с [Modrinth](https://modrinth.com/mod/evoassist/versions) или из раздела **Assets** на странице [GitHub Releases](https://github.com/Konnzyy/EvoAssist/releases).
2. Поместите его и зависимости в папку `mods`.
3. Запустите Minecraft через Fabric.

---

### Настройки

Во вкладке **«Сброс»** можно выбрать счётчики для ручного и ежедневного сброса. Расписание использует местное время компьютера. PrisonEvo и PrisonEvo Fast включаются в расписание отдельно. Прогресс целей добычи и клана сбрасывается при включённом переключателе «Прогресс целей». Заданные цели сохраняются. Бинды доступны в меню EvoAssist и в настройках управления Minecraft.

Нажмите **правый Ctrl** или введите **/ea**, **/eaw**, **/evoassist**, чтобы открыть настройки аддона в EvoPlus. Клавишу можно переназначить. При первом запуске виджеты выключены — включите нужные в настройках или редакторе EvoPlus.

Режим **«Активный темп»** включён по умолчанию и использует последние **15 минут активной добычи**: при простое значения плавно снижаются до нуля. **«Средний темп»** учитывает последние 15 минут вместе с перерывами. В начале используется фактически накопленное время, поэтому оценка может заметно меняться. Переключение режима не сбрасывает статистику.

Деньги и шарды можно отдельно скрыть в виджете шахты. Сообщения о найденных шардах можно скрыть в чате, сохранив их подсчёт. Для этого сообщения о шардах должны быть включены в профиле игрока на сервере. Подсчёт и виджеты целей продолжают работать. Цель по блокам допускает **1–99 999 999**, включая ввод `5K` и `1.5M`. Подсказки полей показывают лимиты и один пример ввода.

Цель рыбалки по опыту задаётся одним полем со сбросом и применяется при закрытии настроек. Диапазон — **1–999 999 999**, сокращения поддерживаются. Ноль отключает цель и скрывает её виджет. Замена цели с прогрессом требует подтверждения. Рыба и опыт в инвентаре при этом сохраняются.

Для цели по уровню питомца выберите измерение, редкость, текущий уровень и опыт, затем целевой уровень. Допустимые границы подставляются автоматически. Прогресс рыбалки зависит от текущего содержимого инвентаря.

---

## English

An [EvoPlus](https://modrinth.com/mod/evoplus/) addon with hourly mining rates, boss reward statistics and measurements, a kill counter, mine break and mining rune widgets, mining, clan and profession goals, reminders, and chat message formatting settings.

---

### Features

- **Mining:** blocks, mining time, money, shards and hourly rates, with all supported income sources included. Block counts and mining income are reconciled with server data.
  - **Mine breaks:** earnings and activation counts for Allay or Bat, with current and lifetime totals.
  - **Mining runes:** estimated odds and power for active runes, including Magic Torch and Mining Luck. The last scanned set is restored when the active runes match.
- **Mining goals:** blocks, time, money and shards, with completion notifications.
- **Bosses and kills:** boss HP measurements, kill times and last-hit damage. Results can be sent to local and clan chat. Tracks rewards, tokens, kills and victories against each boss. Mythic rubies appear in boss statistics and can optionally be shown in the rewards widget.
- **Clan:** current and lifetime clan points, gold and experience, with separate goals and completion statistics for each dungeon.
- **Fishing:** bite levels at selected locations, alerts with clickable warps where available, and fish experience for all three dimensions. Pet level and experience goals count fish from the selected dimension. Bucket experience is optional.
- **Hunting:** track inventory souls across all dimensions and set a goal of souls for the selected dimension.
- **Alchemy:** potion consumption statistics by type, with a total counter and a separate reset.
- **Reminders:** widgets and alerts for roulette, daily credits, and clan prayer.
- **Widgets:** enable, move and resize them through EvoPlus. Russian and English interfaces are available.

The **Chat** category offers Minecraft colors, a HEX palette, bold and underline with a live preview. Only **Apply** sends `/chatcolor`. You can generate a random HEX color and reuse one of the last five applied colors.

The **Message gradient** section automatically adds a two-color gradient to regular, global, clan and trade DiamondWorld chat. An active Diamond status is required. No Apply button is needed: selections are saved locally and used for the next message. Channel markers stay before the gradient, with no added spaces. Commands, clan boss notifications and messages with a manually entered gradient are skipped. If a message contains an item tag, the automatic gradient applies only to text after the last tag. Each channel has its own toggle, enabled by default. A Copy button lets you share the gradient code. If the prefix would exceed the message limit, the original text is sent without truncation. You can generate a random gradient, swap its colors, and reuse one of the last five pairs.

The **Hunting** tab offers two widgets: inventory soul counts for all worlds and a soul goal for the selected world. Goals accept up to **10,000** souls, including `1.5K`. Counts reflect the current inventory and cursor stack. Goal changes apply when settings close, with confirmation if progress exists. On DiamondWorld, goals are saved separately for PrisonEvo and PrisonEvo Fast.

---

### Installation

Requires **Minecraft 26.2**, **Java 25**, **Fabric Loader 0.19.5+**, **Fabric API** and [**EvoPlus 3.3.5+**](https://modrinth.com/mod/evoplus/).

1. Download the EvoAssist JAR file from [Modrinth](https://modrinth.com/mod/evoassist/versions) or from the **Assets** section on [GitHub Releases](https://github.com/Konnzyy/EvoAssist/releases).
2. Place it and the required dependencies in your `mods` folder.
3. Launch Minecraft using Fabric.

---

### Settings

Use the **Reset** tab to choose counters for manual and daily resets. The schedule uses your computer’s local time. PrisonEvo and PrisonEvo Fast can be scheduled separately. Enable **Goal progress** to reset mining and clan goal progress while keeping their targets. Key bindings are available in both EvoAssist and Minecraft’s Controls menu.

Press **Right Ctrl** or use **/ea**, **/eaw**, **/evoassist** to open the addon settings in EvoPlus. The key can be changed. Widgets start disabled — enable them in the settings or EvoPlus editor.

**Active rate** is the default and uses the last **15 active minutes**: displayed rates gradually fade to zero during breaks, but the history is reused when mining resumes. Active rate history is saved between game sessions. **Average rate** includes breaks in its 15-minute window. Early estimates use the available observation time. Active rates recover smoothly over 5 seconds when mining resumes. Switching modes does not reset totals.

Money and shards can be hidden independently in the mining widget. Messages about found shards can also be hidden in chat while their count is tracked. Shard messages must be enabled in your server player profile. Tracking and goal widgets continue to work. Block goals accept **1–99,999,999**, including `5K` and `1.5M`. Input tooltips show bounds and one example.

Custom fishing experience goals use a single input with reset, applied when settings close. The range is **1–999,999,999**, with compact input supported. Zero disables the goal and hides its live widget. Replacing a goal with progress requires confirmation and does not remove inventory items.

For a pet-level goal, select the world, rarity, current level and experience, then the target level. Valid bounds are set automatically. Fishing progress reflects your current inventory.

Statistics survive restarts. On DiamondWorld, statistics and goal progress are stored separately by region and game mode.

---

## Сборка / Building

Для сборки с Java 25 выполните `./gradlew build` или `.\gradlew.bat build` в Windows. Gradle запускает дополнительные проверки, если в локальной папке `checks/` есть Java-исходники.

Build with Java 25 using `./gradlew build` or `.\gradlew.bat build` on Windows. Gradle runs the additional checks when the local `checks/` directory contains Java sources.

---

## Лицензия / License

EvoAssist is licensed under [MIT](LICENSE.txt). The bundled Resourceful Config library is also MIT. Its notice is included in [licenses/ResourcefulConfig-MIT.txt](licenses/ResourcefulConfig-MIT.txt).
