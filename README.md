# EvoAssist 1.3.1

**[Скачать мод / Download — GitHub Releases](https://github.com/Konnzyy/EvoAssist/releases)**

Откройте нужную версию и скачайте JAR-файл EvoAssist в разделе **Assets**.

## Русский

Аддон для EvoPlus с показателями добычи с шахты за час, статистикой наград с боссов, счётчиком убийств, виджетами целей по шахте, клану и ремёслам, а также настройками цвета, форматирования и градиента сообщений в чате.

### Возможности

- **Шахта:** блоки, время копания, деньги, шарды и показатели в час. Можно выбрать, какие источники дохода учитывать.
- **Цели шахты:** блоки, время, деньги и шарды с уведомлениями о выполнении.
- **Боссы и убийства:** статистика денег, шардов, обычных, адских и эндер жетонов, а также счётчик убийств.
- **Клан:** очки, золото и опыт клана с отдельными целями.
- **Рыбалка:** цель по уровню питомца или количеству опыта. Учитывается рыба выбранного измерения в инвентаре. Учёт опыта в вёдрах можно отключить.
- **Охота:** счётчик душ в инвентаре по всем измерениям и цели по душам для выбранного измерения.
- **Виджеты:** включение, перемещение и изменение масштаба через EvoPlus. Интерфейс доступен на русском и английском.

Добавлена поддержка европейского сервера.

В разделе **«Чат»** можно выбрать стандартный цвет Minecraft или HEX, добавить жирный и подчёркивание. Предпросмотр обновляется сразу, команда `/chatcolor` отправляется только кнопкой **«Применить»**. Выбор сохраняется локально, доступны жирный и подчёркнутый стили. Требуется активный Diamond статус.

Секция **«Градиент сообщений»** автоматически добавляет переход между двумя цветами в обычный, глобальный, клановый и торговый чат DiamondWorld. Требуется активный Diamond статус. Кнопка «Применить» для градиента не нужна: настройки сохраняются локально и используются при следующей отправке. Обозначение канала сохраняется перед градиентом, лишние пробелы не добавляются. Команды, клановые уведомления о боссах и сообщения с ручным градиентом пропускаются. При наличии тега предмета автоградиент окрашивает только текст после последнего тега. Для каждого канала есть отдельный переключатель, включённый по умолчанию. Код градиента можно скопировать отдельной кнопкой. Если префикс не помещается в лимит сообщения, отправляется исходный текст без обрезки. Сочетание градиента с серверным оформлением нужно проверить в игре.

Вкладка **«Охота»** содержит два виджета: души всех измерений и прогресс цели по душам выбранного измерения. Цель принимает до **10 000** душ, включая ввод `1.5K`. Подсчёт идёт по текущему инвентарю и предмету на курсоре. Изменения цели применяются при закрытии настроек с подтверждением при наличии прогресса. Цели сохраняются по адресам серверов.

### Установка

Потребуются **Minecraft 26.2**, **Java 25**, **Fabric Loader 0.19.5+**, **Fabric API**, **EvoPlus 3.3.4+** для Minecraft 26.2 и **Fabric Language Kotlin**.

1. Скачайте JAR EvoAssist со [страницы релизов](https://github.com/Konnzyy/EvoAssist/releases).
2. Поместите его и зависимости в папку `mods`.
3. Запустите Minecraft через Fabric.

### Настройки

Нажмите **правый Ctrl** или введите **/ea**, **/eaw**, **/evoassist**, чтобы открыть настройки аддона в EvoPlus. Клавишу можно переназначить. При первом запуске виджеты выключены — включите нужные в настройках или редакторе EvoPlus.

Режим **«Средний темп»** включён по умолчанию: показатели в час рассчитываются за последние **15 минут** вместе с перерывами. **«Активный темп»** использует 15 минут активной добычи: при простое значения плавно снижаются до нуля, а история темпа сохраняется до закрытия игры. В начале используется фактически накопленное время, поэтому оценка может заметно меняться. После возвращения к копанию показатели активного темпа плавно восстанавливаются за 5 секунд. Переключение режима не сбрасывает статистику.

Деньги и шарды можно отдельно скрыть в виджете шахты. Подсчёт и виджеты целей продолжают работать. Цель по блокам допускает **1–99 999 999**, включая ввод `5K` и `1.5M`. Подсказки полей показывают лимиты и один пример ввода.

Цель рыбалки по опыту задаётся одним полем со сбросом и применяется при закрытии настроек. Диапазон — **1–999 999 999**, сокращения поддерживаются. Ноль отключает цель и скрывает её виджет. Замена цели с прогрессом требует подтверждения. Рыба и опыт в инвентаре при этом сохраняются.

Для цели по уровню питомца выберите измерение, редкость, текущий уровень и опыт, затем целевой уровень. Допустимые границы подставляются автоматически. Прогресс рыбалки зависит от текущего содержимого инвентаря.

Статистика сохраняется после перезапуска. Общая статистика, награды, убийства, клановые и рыболовные цели разделяются по серверам. Прогресс целей добычи общий для серверов.

## English

An EvoPlus addon with hourly mining stats, boss reward tracking, a kill counter, widgets for mining, clan, and profession goals, and customizable chat colors, formatting, and gradients.

### Features

- **Mining:** blocks, mining time, money, shards and hourly rates, with selectable income sources.
- **Mining goals:** blocks, time, money and shards, with completion notifications.
- **Bosses and kills:** money, shards, regular, Nether and End tokens, plus a kill counter.
- **Clan:** clan points, gold and experience, with separate goals.
- **Fishing:** goals for pet levels or experience. Counts fish from the selected world in your inventory. Bucket experience is optional.
- **Hunting:** track inventory souls across all dimensions and set a goal of souls for the selected dimension.
- **Widgets:** enable, move and resize them through EvoPlus. Russian and English interfaces are available.

Added support for the European server.

The **Chat** category offers Minecraft colors, a HEX palette, bold and underline with a live preview. Only **Apply** sends `/chatcolor`. Selections are saved locally. Bold and underline are available.

The **Message gradient** section automatically adds a two-color gradient to regular, global, clan and trade DiamondWorld chat. An active Diamond status is required. No Apply button is needed: selections are saved locally and used for the next message. Channel markers stay before the gradient, with no added spaces. Commands, clan boss notifications and messages with a manually entered gradient are skipped. If a message contains an item tag, the automatic gradient applies only to text after the last tag. Each channel has its own toggle, enabled by default. A Copy button lets you share the gradient code. If the prefix would exceed the message limit, the original text is sent without truncation. Combining gradients with server-side formatting still needs in-game verification.

The **Hunting** tab offers two widgets: inventory soul counts for all worlds and a soul goal for the selected world. Goals accept up to **10,000** souls, including `1.5K`. Counts reflect the current inventory and cursor stack. Goal changes apply when settings close, with confirmation if progress exists. Goals are saved per server address.

### Installation

Requires **Minecraft 26.2**, **Java 25**, **Fabric Loader 0.19.5+**, **Fabric API**, **EvoPlus 3.3.4+** for Minecraft 26.2 and **Fabric Language Kotlin**.

1. [Open Releases](https://github.com/Konnzyy/EvoAssist/releases) and download the EvoAssist JAR under **Assets**.
2. Place it and the required dependencies in your `mods` folder.
3. Launch Minecraft using Fabric.

### Settings

Press **Right Ctrl** or use **/ea**, **/eaw**, **/evoassist** to open the addon settings in EvoPlus. The key can be changed. Widgets start disabled — enable them in the settings or EvoPlus editor.

**Average rate** is the default hourly-rate mode and includes breaks in its **15-minute** window. **Active rate** retains the last 15 active minutes: displayed rates gradually fade to zero during breaks, but the history is reused when mining resumes. Rate history lasts until the game closes. Early estimates use the available observation time. Active rates recover smoothly over 5 seconds when mining resumes. Switching modes does not reset totals.

Money and shards can be hidden independently in the mining widget without stopping tracking or affecting goal widgets. Block goals accept **1–99,999,999**, including `5K` and `1.5M`. Input tooltips show bounds and one example.

Custom fishing experience goals use a single input with reset, applied when settings close. The range is **1–999,999,999**, with compact input supported. Zero disables the goal and hides its live widget. Replacing a goal with progress requires confirmation and does not remove inventory items.

For a pet-level goal, select the world, rarity, current level and experience, then the target level. Valid bounds are set automatically. Fishing progress reflects your current inventory.

Statistics survive restarts. General statistics, rewards, kills, clan goals and fishing goals are stored per server; mining goal progress is shared across servers.

## Лицензия / License

EvoAssist is licensed under [MIT](LICENSE.txt). The bundled Resourceful Config library is also MIT. Its notice is included in [licenses/ResourcefulConfig-MIT.txt](licenses/ResourcefulConfig-MIT.txt).
