# Commands, permissions and placeholders

[← README](../../README.md) · [Setup](setup.md) ·
[Русский](../ru/reference.md)

- [Player commands](#player-commands)
- [Staff commands](#staff-commands)
- [Permissions](#permissions)
- [Placeholders in formats](#placeholders-in-formats)
- [Placeholders for other plugins](#placeholders-for-other-plugins)

The command names below are the defaults; every one can be changed in its
config. A command's permission is `gigachat.command.<command>` unless noted.
Commands are suggested even without the permission; on use, the player is told
why it was refused.

## Player commands

Everyone has these by default.

| Command | What it does |
|---|---|
| `/channel [channel]` | Choose the channel for messages without a symbol; list channels |
| `/chatformat [format]` | Choose how you see messages; list formats |
| `/chatcolor [values…]` | Show or add to the look of your messages |
| `/chatcolor reset [parts…]` | Reset the look, all of it or parts |
| `/chatsound <pm\|mention\|broadcast> <sound\|off\|reset>` | Your own notification sound |
| `/msg <player> <message>` | A private message; permission `gigachat.command.message` |
| `/reply <message>` | Answer the last private message |
| `/pmtoggle` | Stop or resume accepting private messages |
| `/ignore chat\|private <player>` | Ignore a player in chat or in private messages |
| `/ignore list` | Show your ignore lists |
| `/chattoggle` | Hide or show the public chat |
| `/mentiontoggle` | Turn mention notifications off or on |
| `/announcements` | Turn announcements off or on |

`/chatcolor` takes a color (`gold`, `&6`, `#ff8800`, a gradient
`#ff5555-#5555ff`), styles (`bold`, `italic`, `underlined`, `strikethrough`,
`obfuscated`) and a shadow (`$#000000`, `$#000000:80`). A color or a shadow
replaces the one set; styles add up: `/chatcolor gold`, then `/chatcolor bold`
give bold gold. `/chatcolor reset bold` removes only the bold.

The permissions of `/ignore`: `gigachat.command.ignore.chat`, `.private` and
`.list`.

## Staff commands

Operators have these by default.

| Command | What it does | Permission |
|---|---|---|
| `/broadcast <message>` | A message to everyone | `gigachat.command.broadcast` |
| `/deletemessage <id>` | Delete a message; usually run by the button | `gigachat.delete` |
| `/clearchat` | Clear everyone's chat | `gigachat.command.clearchat` |
| `/chatlock` | Close or open chat, private messages and broadcasts | `gigachat.command.chatlock` |
| `/chatspy [channel] [player]` | Receive a channel's messages that would not reach you | `gigachat.command.chatspy` |
| `/socialspy` | Read other players' private messages | `gigachat.command.socialspy` |
| `/chatformat <format> <player>` | Give a player a format without its permission | `gigachat.command.chatformat.others` |
| `/chatcolor <values…> <player>` | Set a player's look, with any values | `gigachat.command.chatcolor.others` |
| `/chatsound … <player>` | Set a player's sound | `gigachat.command.chatsound.others` |
| `/gigachat reload` | Read the files again | `gigachat.admin` |
| `/gigachat update` | Download an update | `gigachat.admin` |

Switching channel spy for another player needs
`gigachat.command.chatspy.others`.

## Permissions

### Access

| Permission | What it allows |
|---|---|
| `gigachat.channel.<channel>` | Writing to and reading a channel with `restricted: true` |
| `gigachat.format.<format>` | Choosing this format |
| `gigachat.chat.links` | Clickable links in one's messages; everyone has it |
| `gigachat.delete` | The delete button and `/deletemessage` |
| `gigachat.delete.see` | Keep seeing deleted messages, faded |

### Colors

Codes typed right in a message:

| Permission | What it allows |
|---|---|
| `gigachat.color.<code>` | `&<code>` in a message, such as `gigachat.color.c` for `&c` |
| `gigachat.color.hex` | `&#RRGGBB` in a message |
| `gigachat.color.shadow` | A shadow `$#RRGGBB` in a message; shown on 1.21.4+ |

Values of `/chatcolor` for one's own look; operators have them by default:

| Permission | What it allows |
|---|---|
| `gigachat.chatcolor.*` | Everything below |
| `gigachat.chatcolor.color.<name>` | A named color, such as `…color.gold`; `…color.*` for all |
| `gigachat.chatcolor.hex` | Hex colors |
| `gigachat.chatcolor.gradient` | Gradients of any colors |
| `gigachat.chatcolor.style.<style>` | A style, such as `…style.bold`; `…style.*` for all |
| `gigachat.chatcolor.shadow` | A text shadow |
| `gigachat.chatcolor.shadow-gradient` | Shadow gradients |

### Bypasses

Operators have these by default.

| Permission | What it skips |
|---|---|
| `gigachat.bypass.cooldown.<channel>` | The channel's cooldown |
| `gigachat.bypass.cooldown.private-messages` | The private message cooldown |
| `gigachat.bypass.cooldown.broadcast` | The `/broadcast` cooldown |
| `gigachat.bypass.cooldown.commands` | The cooldown between GigaChat commands |
| `gigachat.bypass.filter.<filter>` | A filter: `caps`, `chars`, `spam`, `words`, `ads` |
| `gigachat.bypass.protection` | The protection against bots and new players |
| `gigachat.bypass.newbie` | Only the minimum play time |
| `gigachat.bypass.chatlock` | The closed chat |
| `gigachat.bypass.clearchat` | Chat clearing: one's own chat stays |
| `gigachat.bypass.ignore` | Ignore lists: private messages still arrive |
| `gigachat.bypass.pmtoggle` | Private messages turned off |

### Hiding from social spy

No one has these by default.

| Permission | What it does |
|---|---|
| `gigachat.socialspy.hide-sent` | Private messages one sends are hidden from social spy |
| `gigachat.socialspy.hide-received` | Private messages one receives are hidden from social spy |

## Placeholders in formats

A player placeholder always says whose value it is:

| Placeholder | Whose value | Where it works |
|---|---|---|
| `{sender:…}` | The author of the message | everywhere |
| `{viewer:…}` | The player who sees the message | chat, announcements |
| `{target:…}` | The receiver | private messages |
| `{rel:…}` | A relational PlaceholderAPI placeholder | chat |

After the colon comes `name`, `display_name`, `prefix`, `suffix`, or any
PlaceholderAPI placeholder without the percent signs: `{sender:vault_group}`.
The prefix and suffix come from LuckPerms or Vault.

| Placeholder | Value |
|---|---|
| `{message}` | The text of the message |
| `{channel}` | The channel's `prefix`; chat only |
| `{color}` | The author's look, for `[{message}](style:{color})` |
| `{del}` | The delete button for players with `gigachat.delete`; chat and broadcasts |

A chat format with `{viewer:…}` or `{rel:…}` is built for each receiver; the
others are built once per message, which is faster.

## Placeholders for other plugins

They work when PlaceholderAPI is installed and the `colors` module is on.

| Placeholder | Value | Example |
|---|---|---|
| `%gigachat_color%` | The color from `/chatcolor` | `gold`, `#ff5555-#5555ff` |
| `%gigachat_style%` | The styles from `/chatcolor` | `bold italic` |
| `%gigachat_shadow%` | The shadow from `/chatcolor` | `$#000000:80` |
| `%gigachat_look%` | The final look, with the group's style | `gold bold $#000000:80` |

When a player set nothing, the value is empty. A suffix changes the notation:
`%gigachat_look_legacy%` → `&6&l` (no shadow, a gradient keeps its first
color), `%gigachat_look_mm%` → `<gold><bold>`.
