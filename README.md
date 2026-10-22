# EvoAssist 1.2.1

**[Скачать мод / Download — GitHub Releases](https://github.com/Konnzyy/EvoAssist/releases)**

Откройте нужную версию и скачайте JAR-файл EvoAssist в разделе **Assets**.

## Русский

EvoAssist — аддон EvoPlus для DiamondWorld PrisonEvo. Помогает следить за добычей и наградами, ставить цели и видеть прогресс в виджетах.

### Возможности

- **Шахта:** блоки, время копания, деньги, шарды и показатели в час. Можно выбрать, какие источники дохода учитывать.
- **Цели добычи:** блоки, время, деньги и шарды с уведомлениями о выполнении.
- **Боссы и убийства:** статистика денег, шардов, обычных, адских и эндер жетонов, а также счётчик убийств.
- **Клан:** очки, золото и опыт клана с отдельными целями.
- **Рыбалка:** цель по уровню питомца или количеству опыта. Учитывается рыба выбранного измерения в инвентаре; учёт опыта в вёдрах можно отключить.
- **Виджеты:** включение, перемещение и изменение масштаба через EvoPlus. Интерфейс доступен на русском и английском.

### Установка

Потребуются **Minecraft 26.2**, **Java 25**, **Fabric Loader 0.19.5+**, **Fabric API**, **EvoPlus 3.3.4+** для Minecraft 26.2 и **Fabric Language Kotlin**.

1. Скачайте JAR EvoAssist со [страницы релизов](https://github.com/Konnzyy/EvoAssist/releases).
2. Поместите его и зависимости в папку `mods`.
3. Запустите Minecraft через Fabric.

### Настройки

Нажмите **правый Ctrl** или введите **/ea**, **/eaw**, **/evoassist**, чтобы открыть настройки аддона в EvoPlus. Клавишу можно переназначить. При первом запуске виджеты выключены — включите нужные в настройках или редакторе EvoPlus.

Показатели в час рассчитываются за последние **15 минут**, включая простои. В начале используется фактически прошедшее время, поэтому оценка может заметно меняться.

Для цели по уровню питомца выберите измерение, редкость, текущий уровень и опыт, затем целевой уровень. Допустимые границы подставляются автоматически. Прогресс рыбалки зависит от текущего содержимого инвентаря.

Статистика сохраняется после перезапуска. Общая статистика, награды, убийства, клановые и рыболовные цели разделяются по серверам. Прогресс целей добычи общий для серверов.

## English

EvoAssist is an EvoPlus addon for DiamondWorld PrisonEvo. Track mining and rewards, set goals and view your progress in widgets.

### Features

- **Mining:** blocks, mining time, money, shards and hourly rates, with selectable income sources.
- **Mining goals:** blocks, time, money and shards, with completion notifications.
- **Bosses and kills:** money, shards, regular, Nether and End tokens, plus a kill counter.
- **Clan:** clan points, gold and experience, with separate goals.
- **Fishing:** goals for pet levels or experience. Counts fish from the selected world in your inventory; bucket experience is optional.
- **Widgets:** enable, move and resize them through EvoPlus. Russian and English interfaces are available.

### Installation

Requires **Minecraft 26.2**, **Java 25**, **Fabric Loader 0.19.5+**, **Fabric API**, **EvoPlus 3.3.4+** for Minecraft 26.2 and **Fabric Language Kotlin**.

1. [Open Releases](https://github.com/Konnzyy/EvoAssist/releases) and download the EvoAssist JAR under **Assets**.
2. Place it and the required dependencies in your `mods` folder.
3. Launch Minecraft using Fabric.

### Settings

Press **Right Ctrl** or use **/ea**, **/eaw**, **/evoassist** to open the addon settings in EvoPlus. The key can be changed. Widgets start disabled — enable them in the settings or EvoPlus editor.

Hourly rates use the last **15 minutes**, including idle time. Initially, they use the actual elapsed time, so early estimates can fluctuate.

For a pet-level goal, select the world, rarity, current level and experience, then the target level. Valid bounds are set automatically. Fishing progress reflects your current inventory.

Statistics survive restarts. General statistics, rewards, kills, clan goals and fishing goals are stored per server; mining goal progress is shared across servers.

## Лицензия / License

EvoAssist is licensed under [MIT](LICENSE.txt). The bundled Resourceful Config library is also MIT. Its notice is included in [licenses/ResourcefulConfig-MIT.txt](licenses/ResourcefulConfig-MIT.txt).
