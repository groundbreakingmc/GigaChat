<div align="center">

# GigaChat

**A modern chat plugin for Paper and Folia: channels, private messages, filters, and a look every player chooses.**

[![bStats](https://img.shields.io/bstats/servers/23871?label=servers)](https://bstats.org/plugin/bukkit/GigaChat/23871)
[![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](#requirements)

</div>

## Highlights

- **Formats players choose.** A format sets how chat, private messages and broadcasts look all at
  once. Every player picks theirs with `/chatformat`; you unlock formats with permissions.
- **Channels.** Local, world, server or network-wide channels, chosen by a symbol such as `!` or set
  as a player's own default with `/channel`. Restricted channels for staff or VIPs.
- **Private messages** with replies, social spy, ignore lists and per-player sounds.
- **Filters** for caps, spam, unwanted characters, words and advertising. They see through
  look-alike letters (`дypак` written with Latin letters), stand-ins (`0` for `o`), stretched words
  (`heeeello`) and split words (`h.e.l.l.o`), and punish repeat offenders with your commands.
- **Message deletion.** Moderators click a button to remove a message from everyone's chat, across
  the network too. Players simply stop seeing it; moderators see it faded with who deleted it.
- **Mentions, emojis, links and colors.** `@name` pings the player, `:heart:` becomes ❤, links are
  clickable, and players may use the colors their permissions allow.
- **Fast.** With [PacketEvents](https://github.com/retrooper/packetevents) installed, each message
  is encoded once and the same bytes go to everyone who sees the same format.
- **Network ready.** Channels and broadcasts across BungeeCord or Velocity; every server shows the
  message in its own formats.
- **And more:** announcements, broadcasts, auto-replies, a quiz in chat, chat clearing and locking,
  channel spying, protection against bots and brand-new players, chat logs, SQLite, MySQL,
  MariaDB and PostgreSQL storage.

Messages use [GikyMessage](https://github.com/groundbreakingmc/GikyMessage): the `&` codes everyone
knows, plus `[text](action)` for hovers and clicks.

## Requirements

- **Paper 1.20 or newer**, a Paper fork such as Purpur, or **Folia**. Spigot is not supported.
- **Java 21.**
- Optional: [PacketEvents](https://github.com/retrooper/packetevents) for faster delivery and
  deletion of other plugins' lines, [LuckPerms](https://luckperms.net) or
  [Vault](https://github.com/MilkBowl/VaultAPI) for prefixes and suffixes,
  [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI) for more placeholders.

## Installation

1. Put `GigaChat.jar` into `plugins/` and start the server. GigaChat creates
   `plugins/GigaChat/setup.yml`: choose the language there and run `/gigachat reload`, which
   creates the other files.
2. Adjust the files, then run `/gigachat reload`. Switching the database or the network needs a
   restart; everything else applies at once.

Loading is all or nothing. If any file has an error, the console names the file and the path, and
nothing changes: a reload keeps everything as it was, and on startup GigaChat does not start at all,
so a half-working chat never reaches players.

On first start the server downloads the database pool and, for MariaDB or PostgreSQL, the driver.
SQLite and MySQL drivers come with Paper.

A new server gets only `setup.yml` and runs with the English defaults. Choose the language there
(`en` or `ru`), then run `/gigachat reload` or restart: the files are created in that language and
`setup.yml` is deleted. The language stays in `config.yml` as `language`.

When an update brings a new `config-version` of a file, GigaChat backs the file up and adds the new
settings with their comments, keeping everything you set. Formats, emojis and punishments you
removed do not come back. The file is written anew, so lists come out one item per line.

## Files

| File | What it holds |
|---|---|
| `config.yml` | Modules on/off, updates, storage, network, logs, links, placeholders |
| `messages.yml` | The plugin's replies |
| `chat.yml` | Public chat: listener priority, PacketEvents, message deletion, mentions, and the `/channel`, `/chattoggle`, `/chatlock`, `/chatspy`, `/clearchat` and `/mentiontoggle` commands |
| `channels/*.yml` | One file per channel: name, prefix, symbol, range, cooldown, filters, access, and which messages of `formats.yml` it uses, such as `chat-staff`; formats without them use `chat` |
| `private-messages.yml` | Private messages: commands, cooldown, sound, filters, emojis, console log |
| `formats.yml` | How chat, private messages and broadcasts look, per format, and the `/chatformat` command |
| `filters.yml` | Caps, characters, spam, words and advertising filters, with punishments, and in `protection` the protection against bots and brand-new players: moving before chat, minimum play time, blocked commands |
| `preferences.yml` | Commands for players' own settings: `/ignore`, `/chatsound`, and `/chatcolor` with the message looks of groups |
| `announcements.yml` | Messages sent to everyone, their interval and order, and the `/announcements` command; in `broadcast`, the `/broadcast` command, cooldown, filters, sound, and whether it reaches the network |
| `autoreplies.yml` | Answers to messages that match a pattern, and whether they are on |
| `chatgame.yml` | The quiz: questions, answers and rewards |
| `emojis.yml` | Emoji codes and what they become |

Every module keeps its settings in a file of its own; `config.yml` holds what they share: modules
on/off, updates, storage, network, logs, links and placeholders.
Every command name can be changed; the first name is the command, the rest are aliases. Configured names take over commands of the same name, such as vanilla `/msg`.

## Commands

| Command | What it does | Permission | Default |
|---|---|---|---|
| `/channel [channel]` | Choose where messages without a symbol go; list channels | `gigachat.command.channel` | everyone |
| `/chatformat [format] [player]` | Choose how you see messages, or how another player does, who then needs no permission for that format; list formats | `gigachat.command.chatformat`, `.others` | everyone, op |
| `/msg <player> <message>` | Send a private message | `gigachat.command.message` | everyone |
| `/reply <message>` | Answer the last private message | `gigachat.command.reply` | everyone |
| `/pmtoggle` | Stop or resume accepting private messages | `gigachat.command.pmtoggle` | everyone |
| `/ignore chat\|private <player>`, `/ignore list` | Ignore a player in chat or in private messages | `gigachat.command.ignore.chat`, `.private`, `.list` | everyone |
| `/chattoggle` | Stop or resume seeing the public chat | `gigachat.command.chattoggle` | everyone |
| `/mentiontoggle` | Turn the sound and notice of one's mentions off or on | `gigachat.command.mentiontoggle` | everyone |
| `/chatsound <pm\|mention\|broadcast> <sound\|off\|reset> [player]` | Your own notification sounds | `gigachat.command.chatsound`, `.others` | everyone, op |
| `/chatcolor`, `/chatcolor <tokens…> [player]` | Show or add to the look of your messages: a color or gradient, decorations and a text shadow (1.21.4+). A color or shadow replaces the one set, decorations join those set: `/chatcolor gold`, then `/chatcolor bold` gives gold bold | `gigachat.command.chatcolor`, `.others` | everyone, op |
| `/chatcolor reset [color\|style\|shadow\|decoration…] [player]` | Clear your whole look, or only the named parts, such as `/chatcolor reset bold` | `gigachat.command.chatcolor`, `.others` | everyone, op |
| `/announcements` | Stop or resume announcements | `gigachat.command.announcements` | everyone |
| `/socialspy` | Read other players' private messages | `gigachat.command.socialspy` | op |
| `/chatspy [channel] [player]` | Get a channel's messages you would not receive | `gigachat.command.chatspy`, `.others` | op |
| `/deletemessage <id>` | Delete a message; usually clicked from its button | `gigachat.delete` | op |
| `/clearchat` | Clear everyone's chat | `gigachat.command.clearchat` | op |
| `/chatlock` | Close or open the public chat, private messages and broadcasts for everyone | `gigachat.command.chatlock` | op |
| `/broadcast <message>` | A message to everyone, network-wide if enabled | `gigachat.command.broadcast` | op |
| `/gigachat reload\|update` | Reload the files; download an update | `gigachat.admin` | op |

Commands are suggested even without their permission; using one then tells why it is refused.

## Permissions

| Permission | What it allows |
|---|---|
| `gigachat.channel.<channel>` | Write to and read a channel with `restricted: true` |
| `gigachat.format.<format>` | Choose that format |
| `gigachat.color.<code>`, `gigachat.color.hex` | Use `&<code>` or `&#RRGGBB` in messages, such as `gigachat.color.c` |
| `gigachat.color.shadow` | Use text shadows `$#RRGGBB`, `$#RRGGBB:AA` or `$RRGGBB` in messages; removed without effect before 1.21.4 |
| `gigachat.chatcolor.*` | Every value of `/chatcolor` for one's own look (op by default) |
| `gigachat.chatcolor.color.<name>` | A named color in `/chatcolor`, such as `gigachat.chatcolor.color.gold`, also for its code `&6`; `gigachat.chatcolor.color.*` for all |
| `gigachat.chatcolor.hex`, `gigachat.chatcolor.gradient` | Hex colors; color gradients of any colors |
| `gigachat.chatcolor.style.<decoration>` | A decoration in `/chatcolor`, such as `gigachat.chatcolor.style.bold`; `gigachat.chatcolor.style.*` for all |
| `gigachat.chatcolor.shadow`, `gigachat.chatcolor.shadow-gradient` | A text shadow; shadow gradients |
| `gigachat.chat.links` | Clickable links in one's messages (everyone by default) |
| `gigachat.delete.see` | Keep seeing deleted messages, faded, with who deleted them |
| `gigachat.bypass.cooldown.<channel>` | No cooldown in a channel; also `.private-messages`, `.broadcast` |
| `gigachat.bypass.filter.<filter>` | Skip a filter, such as `gigachat.bypass.filter.caps` |
| `gigachat.bypass.protection` | Skip the protection against bots and new players |
| `gigachat.bypass.chatlock` | Write in chat, private messages and broadcasts while the chat is closed |
| `gigachat.bypass.clearchat` | Keep one's chat when it is cleared |
| `gigachat.bypass.ignore` | Private messages reach players who ignore the sender |
| `gigachat.bypass.pmtoggle` | Private messages reach players who turned them off |

## Placeholders

Placeholders always say whose value they are:

| Placeholder | Value |
|---|---|
| `{sender:name}`, `{sender:display_name}` | The author of the message |
| `{sender:prefix}`, `{sender:suffix}` | The author's prefix and suffix from LuckPerms or Vault |
| `{sender:vault_group}` | Any PlaceholderAPI placeholder, without the percent signs |
| `{viewer:...}` | The same values of the player who sees the message (chat, announcements) |
| `{target:...}` | The recipient of a private message |
| `{rel:...}` | A relational PlaceholderAPI placeholder between viewer and sender |
| `{message}`, `{channel}` | The message and the channel's `prefix` |
| `{color}` | The sender's message look: each part from `/chatcolor`, or else from their group's entry in `colors.group-styles` of `preferences.yml` or `group-styles` of the channel, used as `[{message}](style:{color})` |

A chat format with `{viewer:...}` or `{rel:...}` is built for each recipient; others are built once
per message.

With PlaceholderAPI installed and the colors module on, GigaChat registers these placeholders for
other plugins:

| Placeholder | Value |
|---|---|
| `%gigachat_color%` | The color the player set with `/chatcolor`, such as `gold` or `#ff5555-#5555ff`; empty if unset |
| `%gigachat_style%` | The decorations the player set, such as `bold italic`; empty if unset |
| `%gigachat_shadow%` | The shadow the player set, such as `$#000000:80`; empty if unset |
| `%gigachat_look%` | The look the player's messages get, group styles of `preferences.yml` included, such as `gold bold $#000000:80` |
| `…_legacy`, `…_mm` | Any of the above as `&` codes, such as `%gigachat_look_legacy%` → `&6&l` (no shadow, a gradient keeps its first color), or as MiniMessage tags, such as `%gigachat_look_mm%` → `<gold><bold>` |

## Network

With `network.enable` in `config.yml`, channels with `range: network` and broadcasts reach every
server behind the proxy that runs GigaChat. Messages travel through the proxy's plugin messaging
channel: BungeeCord, or Velocity with BungeeCord channels on. The sender's server sends the text
and the sender's placeholder values; every server shows the message in its own formats and to its
own players. Deleting a message deletes it on every server.

Messages from other servers look the same for everyone, in this server's `default` format: a
personal format may need values the sender's server did not send. If every server has the same
formats, `network.personal-formats: true` shows them in each player's own format. A format may set
`chat-network` and `broadcast-network` for messages from other servers; without them, `chat` and
`broadcast` are used.

## Building

```
./gradlew build
```

The plugin is in `build/libs`. Building needs Java 21; Gradle downloads everything else.

## Statistics

GigaChat sends anonymous usage statistics to [bStats](https://bstats.org/plugin/bukkit/GigaChat/23871):
bStats' usual data, such as the server version, plus which modules are on, the database type, whether
the network is on and whether PacketEvents is installed. Turn them off for all plugins in
`plugins/bStats/config.yml`.
