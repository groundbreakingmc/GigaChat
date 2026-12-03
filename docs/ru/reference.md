# Команды, права и плейсхолдеры

[← README](../../README_RU.md) · [Настройка](setup.md) ·
[English](../en/reference.md)

- [Команды игроков](#команды-игроков)
- [Команды персонала](#команды-персонала)
- [Права](#права)
- [Плейсхолдеры в форматах](#плейсхолдеры-в-форматах)
- [Плейсхолдеры для других плагинов](#плейсхолдеры-для-других-плагинов)

Имена команд ниже — стандартные; любое меняется в конфиге. Право команды —
`gigachat.command.<команда>`, если не указано иное. Команды подсказываются
и без права; при попытке выполнить игрок узнаёт, почему ему отказано.

## Команды игроков

Доступны всем по умолчанию.

| Команда | Что делает |
|---|---|
| `/channel [канал]` | Выбрать канал для сообщений без символа; список каналов |
| `/chatformat [формат]` | Выбрать, как вы видите сообщения; список форматов |
| `/chatcolor [значения…]` | Показать или дополнить оформление своих сообщений |
| `/chatcolor reset [части…]` | Сбросить оформление целиком или частями |
| `/chatsound <pm\|mention\|broadcast> <звук\|off\|reset>` | Свой звук уведомления |
| `/msg <игрок> <текст>` | Личное сообщение; право `gigachat.command.message` |
| `/reply <текст>` | Ответить на последнее личное сообщение |
| `/pmtoggle` | Выключить или включить приём личных сообщений |
| `/ignore chat\|private <игрок>` | Игнорировать игрока в чате или в ЛС |
| `/ignore list` | Показать свои списки игнора |
| `/chattoggle` | Скрыть или показать общий чат |
| `/mentiontoggle` | Выключить или включить уведомления об упоминаниях |
| `/announcements` | Выключить или включить автосообщения |

`/chatcolor` принимает цвет (`gold`, `&6`, `#ff8800`, градиент
`#ff5555-#5555ff`), стили (`bold`, `italic`, `underlined`, `strikethrough`,
`obfuscated`) и тень (`$#000000`, `$#000000:80`). Цвет и тень заменяют
заданные, стили добавляются: `/chatcolor gold`, затем `/chatcolor bold` дают
жирный золотой. `/chatcolor reset bold` убирает только жирность.

Права `/ignore`: `gigachat.command.ignore.chat`, `.private` и `.list`.

## Команды персонала

Доступны операторам по умолчанию.

| Команда | Что делает | Право |
|---|---|---|
| `/broadcast <текст>` | Объявление всем | `gigachat.command.broadcast` |
| `/deletemessage <номер>` | Удалить сообщение; обычно кнопкой | `gigachat.delete` |
| `/clearchat` | Очистить чат всем | `gigachat.command.clearchat` |
| `/chatlock` | Закрыть или открыть чат, ЛС и объявления | `gigachat.command.chatlock` |
| `/chatspy [канал] [игрок]` | Получать сообщения канала, которые не дошли бы | `gigachat.command.chatspy` |
| `/socialspy` | Читать чужие личные сообщения | `gigachat.command.socialspy` |
| `/chatformat <формат> <игрок>` | Выдать формат игроку без права на него | `gigachat.command.chatformat.others` |
| `/chatcolor <значения…> <игрок>` | Задать оформление игроку, любыми значениями | `gigachat.command.chatcolor.others` |
| `/chatsound … <игрок>` | Задать звук игроку | `gigachat.command.chatsound.others` |
| `/gigachat reload` | Перечитать файлы | `gigachat.admin` |
| `/gigachat update` | Скачать обновление | `gigachat.admin` |

Переключать слежку за каналом другому игроку —
`gigachat.command.chatspy.others`.

## Права

### Доступ

| Право | Что разрешает |
|---|---|
| `gigachat.channel.<канал>` | Писать в канал с `restricted: true` и читать его |
| `gigachat.format.<формат>` | Выбрать этот формат |
| `gigachat.chat.links` | Кликабельные ссылки в своих сообщениях; есть у всех |
| `gigachat.delete` | Кнопка удаления и `/deletemessage` |
| `gigachat.delete.see` | Видеть удалённые сообщения поблёкшими |

### Цвета

Коды прямо в тексте сообщения:

| Право | Что разрешает |
|---|---|
| `gigachat.color.<код>` | `&<код>` в сообщении, например `gigachat.color.c` для `&c` |
| `gigachat.color.hex` | `&#RRGGBB` в сообщении |
| `gigachat.color.shadow` | Тень `$#RRGGBB` в сообщении; видна на 1.21.4+ |

Значения `/chatcolor` для своего оформления; по умолчанию у операторов:

| Право | Что разрешает |
|---|---|
| `gigachat.chatcolor.*` | Всё ниже |
| `gigachat.chatcolor.color.<имя>` | Цвет по имени, например `…color.gold`; `…color.*` — все |
| `gigachat.chatcolor.hex` | HEX-цвета |
| `gigachat.chatcolor.gradient` | Градиенты из любых цветов |
| `gigachat.chatcolor.style.<стиль>` | Стиль, например `…style.bold`; `…style.*` — все |
| `gigachat.chatcolor.shadow` | Тень текста |
| `gigachat.chatcolor.shadow-gradient` | Градиенты тени |

### Обход ограничений

По умолчанию у операторов.

| Право | Что пропускает |
|---|---|
| `gigachat.bypass.cooldown.<канал>` | Паузу в канале |
| `gigachat.bypass.cooldown.private-messages` | Паузу в личных сообщениях |
| `gigachat.bypass.cooldown.broadcast` | Паузу `/broadcast` |
| `gigachat.bypass.cooldown.commands` | Паузу между командами GigaChat |
| `gigachat.bypass.filter.<фильтр>` | Фильтр: `caps`, `chars`, `spam`, `words`, `ads` |
| `gigachat.bypass.protection` | Защиту от ботов и новичков |
| `gigachat.bypass.newbie` | Только минимальное время игры |
| `gigachat.bypass.chatlock` | Закрытый чат |
| `gigachat.bypass.clearchat` | Очистку чата: свой чат сохраняется |
| `gigachat.bypass.ignore` | Игнор: ЛС доходят до игнорирующих |
| `gigachat.bypass.pmtoggle` | Выключенные ЛС |

### Скрытие от слежки

Никому не выданы по умолчанию.

| Право | Что делает |
|---|---|
| `gigachat.socialspy.hide-sent` | Отправленные ЛС не видны слежке |
| `gigachat.socialspy.hide-received` | Полученные ЛС не видны слежке |

## Плейсхолдеры в форматах

Плейсхолдер игрока всегда говорит, чьё это значение:

| Плейсхолдер | Чьё значение | Где работает |
|---|---|---|
| `{sender:…}` | Автор сообщения | везде |
| `{viewer:…}` | Игрок, который видит сообщение | чат, автосообщения |
| `{target:…}` | Получатель | личные сообщения |
| `{rel:…}` | Относительный плейсхолдер PlaceholderAPI | чат |

После двоеточия — `name`, `display_name`, `prefix`, `suffix` или любой
плейсхолдер PlaceholderAPI без знаков процента: `{sender:vault_group}`.
Префикс и суффикс берутся из LuckPerms или Vault.

| Плейсхолдер | Значение |
|---|---|
| `{message}` | Текст сообщения |
| `{channel}` | `prefix` канала; только в чате |
| `{color}` | Оформление автора, для `[{message}](style:{color})` |
| `{del}` | Кнопка удаления для игроков с `gigachat.delete`; чат и объявления |

Формат чата с `{viewer:…}` или `{rel:…}` собирается для каждого получателя
отдельно; остальные — один раз на сообщение, это быстрее.

## Плейсхолдеры для других плагинов

Работают, если установлен PlaceholderAPI и включён модуль `colors`.

| Плейсхолдер | Значение | Пример |
|---|---|---|
| `%gigachat_color%` | Цвет из `/chatcolor` | `gold`, `#ff5555-#5555ff` |
| `%gigachat_style%` | Стили из `/chatcolor` | `bold italic` |
| `%gigachat_shadow%` | Тень из `/chatcolor` | `$#000000:80` |
| `%gigachat_look%` | Итоговое оформление вместе со стилем группы | `gold bold $#000000:80` |

Если игрок ничего не задал, значение пустое. Суффикс меняет запись:
`%gigachat_look_legacy%` → `&6&l` (без тени, от градиента остаётся первый
цвет), `%gigachat_look_mm%` → `<gold><bold>`.
