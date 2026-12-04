# Placeholders

[← README](../../README.md) · [Setup](setup.md) · [Commands and permissions](reference.md) ·
[Русский](../ru/placeholders.md)

With [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI)
installed, GigaChat answers `%gigachat_<name>%` in menus, scoreboards, holograms
and other plugins. The placeholders inside formats, such as `{sender:name}`,
are listed in [Placeholders in formats](reference.md#placeholders-in-formats).

- [How values are written](#how-values-are-written)
- [Lists](#lists)
- [All placeholders](#all-placeholders)

## How values are written

- Yes or no: `true` or `false`.
- Time: whole seconds left, such as `90`. With `_formatted` after the name it
  is written with the units of `placeholders.yml`:
  `%gigachat_cooldown_pm_formatted%` → `1m 30s`.
- Texts from the configs, such as channel names and format descriptions: with
  `§` color codes.
- Without an online player every placeholder is empty.
- A placeholder of a module switched off in `config.yml` shows `module-disabled`
  from `placeholders.yml`, such as `Module chatgame is disabled in the settings`.
- A placeholder with a name that does not exist, such as an unknown channel,
  stays as written, so the mistake shows.

## Lists

Every placeholder that shows a list gives three things: all values joined with
commas, their count, and each element by its number, counted from 1:

| Placeholder | Example |
|---|---|
| `%gigachat_formats%` | `default, short, modern` |
| `%gigachat_formats_count%` | `3` |
| `%gigachat_formats_1%` | `default` |
| `%gigachat_formats_4%` | empty: past the end |

This is useful in menus without lists of their own, such as DeluxeMenus: one
item per number, and the empty ones can be hidden.

### Pages

The number can be counted with `+`, `-` and `*`, and another placeholder can be
put in braces `{…}`: GigaChat replaces it before counting. This is how pages are
made. In DeluxeMenus, for example, a "next" button raises the page number with
`[meta] add page INTEGER 1`, and it is read with
`%deluxemenus_meta_page_INTEGER_1%`.
The third slot of a page of 9 formats is then:

```
%gigachat_formats_{deluxemenus_meta_page_INTEGER_1}*9-6%
```

On the first page this is `1*9-6`, the 3rd format; on the second, `2*9-6`, the
12th. Braces work in any GigaChat placeholder with an argument, such as
`channel_name_<channel>`.

## All placeholders

`<channel>` is a channel id, the name of its file in `channels/`; `<format>` is
a format name from `formats.yml`; `<player>` is a player name; `<kind>` is `pm`,
`mention` or `broadcast`. The module of each section is its name in
`config.yml` → `modules`.

| Placeholder | Example | What it shows |
|---|---|---|
| **Always available** | | |
| `module_<module>` | `true` | Whether the module is on in `config.yml` → `modules`, such as `module_chatgame` or `module_private-messages`. |
| `cooldown_command_<command>` | `12` | Seconds before the player may use the GigaChat command again, by `command-cooldown` in `config.yml`. `<command>` is the name as typed, such as `cooldown_command_ignore`. If the command may be used, it shows `0`. |
| **chat** | | |
| `chat_hidden` | `false` | Whether the player hid the public chat with `/chattoggle`, so other players' chat messages do not reach them. |
| `mentions_hidden` | `false` | Whether the player turned mention notifications off with `/mentiontoggle`. |
| `chat_locked` | `false` | Whether `/chatlock` closed the chat. The same for every player, such as for a staff button that closes and opens the chat. |
| `chat_locked_bypass` | `false` | Whether the player may write while the chat is closed: whether they have `gigachat.bypass.chatlock`. |
| `channel` | `global` | Id of the channel the player's messages without a symbol go to. Useful when players switch channels with `/channel`. |
| `channel_name` | `§aGlobal` | The `display-name` of that channel. |
| `channels` | `global, local` | Every channel id; a [list](#lists). |
| `spied_channels` | `local` | The channels the player spies on with `/chatspy`; a [list](#lists). |
| `channel_can_<channel>` | `true` | Whether the player may write to and read the channel: always for an open channel, only with `gigachat.channel.<channel>` for one with `restricted: true`. |
| `channel_name_<channel>` | `§aGlobal` | The channel's `display-name` from its file. |
| `channel_symbol_<channel>` | `!` | The channel's `symbol`, which starts a message to it; empty for a channel without one. |
| `channel_prefix_<channel>` | `§a[G]` | The channel's `prefix`, the one `{channel}` shows in formats. |
| `channel_network_<channel>` | `false` | Whether the channel has `range: network` and reaches every server of the network. |
| `channel_spy_<channel>` | `true` | Whether the player spies on the channel with `/chatspy`. |
| `cooldown_<channel>` | `3` | Seconds before the player may write to the channel again. If they may write, it shows `0`. |
| **private-messages** | | |
| `pm_hidden` | `false` | Whether the player turned private messages off with `/pmtoggle`. |
| `socialspy` | `false` | Whether the player reads others' private messages with `/socialspy`. |
| `reply_target` | `Steve` | Whom `/reply` writes to: the last player the player wrote to or got a message from. Empty when there is no one. |
| `reply_target_online` | `true` | Whether `/reply` reaches that player: they are online on this server or another one of the network, and not vanished. |
| `cooldown_pm` | `0` | Seconds before the player may send a private message again. If they may send one, it shows `0`. |
| **ignore** | | |
| `ignored_chat` | `Alex, Steve` | The players the player ignores in chat, in alphabetical order; a [list](#lists). |
| `ignored_private` | `Alex` | The players the player ignores in private messages, in alphabetical order; a [list](#lists). |
| `ignores_chat_<player>` | `true` | Whether the player ignores this player in chat. For a name the server has never seen, it shows `false`. |
| `ignores_private_<player>` | `false` | Whether the player ignores this player in private messages. For a name the server has never seen, it shows `false`. |
| **announcements** | | |
| `announcements_hidden` | `false` | Whether the player turned announcements off with `/announcements`. |
| `announcement_next` | `45` | Seconds before the next announcement (the same for every player). Empty when none is planned. |
| **formats** | | |
| `format` | `default` | The format the player sees messages in, set with `/chatformat`. If the format was removed from `formats.yml`, or the player chose it themselves and lost its permission, it shows `default`. |
| `format_description` | `§7Only the name and the message` | The `description` of that format. |
| `format_given` | `false` | Whether staff or the console gave the player the format with `/chatformat <format> <player>`. A given format works without its permission; see [Staff commands](reference.md#staff-commands). |
| `formats` | `default, short` | Every format; a [list](#lists). |
| `format_can_<format>` | `true` | Whether the player may choose the format themselves: `default` always, any other with `gigachat.format.<format>`, as `%luckperms_inherits_permission_gigachat.format.<format>%` would show. |
| `format_description_<format>` | `§7Only the name and the message` | The `description` of the format. |
| **sounds** | | |
| `sound_<kind>` | `block.note_block.pling` | The key of the sound the player hears: the one chosen with `/chatsound`, or the server's if they did not choose one. Such as `%gigachat_sound_pm%`. If they turned the sound off, it shows `off`. |
| `sound_<kind>_state` | `own` | Where the sound comes from: `own` when chosen with `/chatsound`, `off` when turned off, `default` when it is the server's sound from `preferences.yml`. |
| `sound_<kind>_volume` | `1.0` | Volume of the sound the player hears. If the sound is off, it is empty. |
| `sound_<kind>_pitch` | `1.2` | Pitch of the sound the player hears. If the sound is off, it is empty. |
| `sound_<kind>_name` | `Note Block - Pling` | Name of the sound the player hears, from `sound-names` in `placeholders.yml`; if it has no name there, its key. If the sound is off, it is empty. |
| **colors** | | |
| `color`, `style`, `shadow` | `gold`, `bold italic`, `$#000000:80` | The parts of the look the player set with `/chatcolor`, written the way `/chatcolor` takes them. Empty when the part is not set. |
| `look` | `gold bold $#000000:80` | The look the player's messages actually get: the parts they set, the rest from `group-styles` in `preferences.yml`. |
| `<part>_legacy` | `&6&l` | `color`, `style`, `shadow` or `look` in `&` codes, such as `%gigachat_look_legacy%`, for plugins that read only them. `&` codes cannot hold a shadow or a gradient: the shadow is left out, and a gradient keeps its first color. |
| `<part>_mm` | `<gold><bold>` | `color`, `style`, `shadow` or `look` in MiniMessage tags, such as `%gigachat_look_mm%`. |
| `color_set`, `style_set`, `shadow_set` | `true` | Whether the player has the color, style or shadow set with `/chatcolor`. |
| `color_source`, `style_source`, `shadow_source` | `group` | Where the part of `look` comes from: `own` when set with `/chatcolor`, `group` when from `group-styles`, `none` when there is none. |
| `look_can_<values>` | `true` | Whether the player may set the values with `/chatcolor` themselves, such as `look_can_gold`, `look_can_bold` or `look_can_#ff8800`. Values separated by spaces are checked together: `%gigachat_look_can_gold bold%`. |
| **emoji** | | |
| `emojis` | `:heart:, :star:` | The emoji codes the player may use, from `emojis.yml`; a [list](#lists). |
| **chatgame** | | |
| `chatgame_active` | `true` | Whether a question is waiting for its answer. The same for every player. |
| `chatgame_question` | `2 + 2 * 2` | The question waiting for its answer. Empty when there is none. |
| `chatgame_last_winner` | `Steve` | Who answered the last question first. Empty until someone has. |
| `chatgame_next` | `120` | Seconds before the next question is due. Empty when none is planned. |
