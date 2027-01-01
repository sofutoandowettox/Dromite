![Dromite](docs/dromite/cover.svg)

<p align="center"><a href="https://github.com/sofutoandowettox/Dromite/releases/tag/v0.20"><strong>Скачать предварительную версию</strong></a> &nbsp; / &nbsp; <a href="README.md">English</a> &nbsp; / &nbsp; <a href="expressive/native/README.md">Сборка из исходников</a></p>

**Dromite** — независимый форк [Cromite](https://github.com/uazo/cromite) для Android. Выбирайте цвета и форму элементов, настраивайте стартовую страницу и подключайте свои фильтры рекламы и трекеров.

**Версия 0.20**  |  Android 10 и новее  |  ARM64  |  Chromium 153.0.8010.37

## Интерфейс Material 3 Expressive

<p align="center"><img src="docs/dromite/style.png" width="29%" alt="Персонализация"> &nbsp; <img src="docs/dromite/tabs.gif" width="30%" alt="Переключение вкладок"> &nbsp; <img src="docs/dromite/search.gif" width="32%" alt="Поисковые подсказки"></p>

*Макеты интерфейса. Цвета и расположение элементов зависят от устройства.*

В разделе **Настройки → Персонализация** можно выбрать системную палитру или одну из четырёх встроенных, изменить скругления и интенсивность анимаций. На новой вкладке можно оставить только поиск или добавить часы, закладки и загрузки.

В 0.20 появились Dromite Pulse, Canvas, каталог дополнительных фильтров и выборочная очистка ссылок ClearURLs. Обновлены меню и настройки.

В 0.17 пустая панель часто посещаемых сайтов больше не занимает место. Команды правого меню собраны в группы, а устаревший пункт Adblock убран из настроек.

## Реклама и трекеры

В **Настройки → Реклама и трекеры** доступны две встроенные подборки сетевых правил uBlock Origin. Можно импортировать TXT или добавить ссылки на файлы с GitHub. После изменения списков перезапустите браузер.

Движок [adblock-rust](https://github.com/brave/adblock-rust) проверяет поддерживаемые запросы ресурсов страницы. Полная функциональность расширения uBlock Origin, косметические правила и скриптлеты не поддерживаются. Для обычных и приватных вкладок действуют общие настройки фильтров.

## Установка

Скачайте [APK для ARM64](https://github.com/sofutoandowettox/Dromite/releases/download/v0.20/Dromite-0.20-arm64.apk) и сверьте SHA-256 на странице релиза. Dromite использует пакет `org.dromite.browser` и отдельный от Cromite профиль.

Сборка экспериментальная и подписана отладочным ключом. Обновления устанавливаются вручную. При смене ключа может потребоваться переустановка. Для чувствительных данных используйте актуальный стабильный браузер.

## Исходники

[Инструкция по сборке](expressive/native/README.md#local-build) / [Интерфейс](expressive/native/ui) / [Rust](expressive/native/engine) / [Проверки](expressive/native/tests)

Спасибо разработчикам Chromium, Bromite, Cromite, adblock-rust и авторам uAssets. [Лицензия GPLv3](LICENSE), [происхождение фильтров](expressive/native/engine/lists/NOTICE), [исходное описание Cromite](CROMITE.md).
