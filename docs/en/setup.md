# Setup

[← README](../../README.md) · [Commands, permissions and placeholders](reference.md) ·
[Русский](../ru/setup.md)

Every setting is explained by a comment in its own file. This page shows how
the files fit together, gives ready recipes, and lists what to check when
something does not work.

- [Where things are](#where-things-are)
- [How changes apply](#how-changes-apply)
- [How values are written](#how-values-are-written)
- [Recipes](#recipes)
- [When something does not work](#when-something-does-not-work)

## Where things are

Each module in `config.yml` → `modules` keeps its settings in the file of the
same name, such as `mentions.yml`.

| I want to set up | File |
|---|---|
| Turning a module on or off | `config.yml` → `modules` |
| Database, network, logs, updates | `config.yml` |
| A channel: symbol, range, cooldown, access | `channels/<channel>.yml` |
| How messages look, `/chatformat` | `formats.yml` |
| Private messages | `private-messages.yml` |
| Filters and punishments | `filters.yml` |
| Protection against bots and new players | `protection.yml` |
| Mentions | `mentions.yml` |
| Message deletion | `deletion.yml` |
| `/chatlock`, `/clearchat`, `/chatspy` | `chat.yml` |
| `/chatcolor` | `colors.yml` |
| `/chatsound` | `sounds.yml` |
| `/ignore` | `ignore.yml` |
| Placeholders for menus and scoreboards | `placeholders.yml` |
| Announcements | `announcements.yml` |
| `/broadcast` | `broadcast.yml` |
| Auto-replies | `autoreplies.yml` |
| The quiz | `chatgame.yml` |
| Emojis | `emojis.yml` |
| The plugin's own replies | `messages.yml` |

A command is renamed where its settings are: the first name in the list is the
command, the rest are aliases.

## How changes apply

- **`/gigachat reload`** applies everything except the database and the
  network, which need a server restart.
- **All or nothing.** If any file has an error, the console names the file and
  the path of the setting, and nothing changes. On a reload, chat keeps working
  as before; on startup, GigaChat does not start at all.
- **Updates.** When a new version adds settings, GigaChat backs the file up and
  adds them with their comments. Your values stay; formats, emojis and
  punishments you removed do not come back. The file is written anew, so lists
  come out one item per line.
- **Language.** `language` in `config.yml` affects only new files and new
  settings; existing files are not translated.

## How values are written

| What | How | Example |
|---|---|---|
| Time | a number with a unit; `0` turns it off | `500ms`, `5s`, `1.5s`, `2m` |
| Sound | `key;volume;pitch`; empty for none | `block.note_block.pling;1.0;1.2` |
| Color | an `&` code or hex | `&c`, `&#FF8C00` |
| Hover and click | `[text](action, action)` | `[&fSteve](show:"&7Write", suggest:/msg Steve )` |

The actions used in the configs:

| Action | What it does |
|---|---|
| `show:text` | a tooltip on hover; `\n` starts a new line |
| `suggest:/command` | puts the command into the chat box |
| `run:/command` | runs the command |
| `url:address` | opens the link |
| `copy` | copies the text |
| `style:{color}` | applies the player's look from `/chatcolor` |
| `[](head:{sender:name})` | the player's head; server and client 1.21.9+ |

This is the [GikyMessage](https://github.com/groundbreakingmc/GikyMessage)
format; its own page lists everything it can do.

## Recipes

### A staff chat

1. Create `channels/staff.yml`. The file name is the channel's id.

   ```yaml
   display-name: '&cStaff'
   prefix: '&c[Staff]'
   symbol: '#'
   restricted: true
   range: server
   cooldown: 0
   filters: [ ]
   emoji: true
   format: chat-staff
   no-one-heard:
     enable: false
   ```

2. In `formats.yml`, add a `chat-staff` message to the `default` format:

   ```yaml
   chat-staff: '{channel} &f{sender:name}&8: &f{message}'
   ```

3. Give your staff `gigachat.channel.staff` and run `/gigachat reload`.

A message that starts with `#` goes to the channel. Other players do not
receive it. A channel's symbol is exactly one character.

### Your own format for players

In `formats.yml`, list only what differs from `default`:

```yaml
formats:
  short:
    description: '&7Only the name and the message'
    chat: '{del}&f{sender:name}&7: [{message}](style:{color})'
```

A player needs `gigachat.format.short`. To give the format without the
permission: `/chatformat short <player>`.

### Message colors by group

`colors.yml` → `group-styles`. The first matching entry applies;
whatever a player set with `/chatcolor` stays theirs.

```yaml
group-styles:
  - permission: group.admin
    color: 'red'
    style: 'bold'
  - permission: group.vip
    color: '#ffaa00-#ffff55'
```

For a different look in one channel, add the same `group-styles` list to the
channel's file.

### Colors written in messages

Players with `gigachat.color.<code>` may use that `&` code in their messages,
such as `gigachat.color.c` for `&c` or `gigachat.color.l` for `&l`;
`gigachat.color.hex` allows `&#RRGGBB`.

### Blocking words and allowing your own domain

`filters.yml`:

```yaml
words:
  blocked: [ word, another ]
ads:
  whitelist: [ example.com ]
```

A filter works only where it is named in a `filters` list: in a channel, in
`private-messages.yml`, and in `broadcast.yml`.

### A network of servers

1. On the proxy: BungeeCord, or Velocity with BungeeCord channels enabled.
2. On every server, in `config.yml`: `network.enable: true`, then restart.
3. In the channel's file: `range: network`. Every server needs a file with the
   same name.
4. For a network-wide `/broadcast`: `network: true` in `broadcast.yml`.

Every server shows a message in its own formats. By default, messages from
other servers look the same for everyone, in the `default` format; if all
servers share the same formats, turn on `network.personal-formats`.

### Moving from another chat plugin

Next to every command, the configs have a comment "You can also add these, to
take them over" with command names of EssentialsX, CMI, Carbon, VentureChat
and others. Add the ones you need to the list, and the commands your players
know keep working:

```yaml
message: [ msg, m, w, tell, whisper, pm, t, emsg ]
```

## When something does not work

**The plugin did not start, or `/gigachat reload` changed nothing.**
The console has a line naming the file and the path of the setting. Fix it
and try again: until then, no change applies.

**I changed the database or the network and nothing happened.**
Restart the server.

**A channel with `range: network` does not load.**
`network.enable` in `config.yml` is off.

**Messages do not reach another server.**
Check that GigaChat and the network are on for both servers, that the channel
file has the same name, and that Velocity has BungeeCord channels enabled. A
server with no players neither sends nor receives: messages travel through
players.

**A format with a player head does not load.**
`head:` needs a 1.21.9 server or newer.

**A player sees the standard format instead of the chosen one.**
They lack `gigachat.format.<format>`, or the format was removed.

**There is no delete button.**
It needs the `gigachat.delete` permission, `deletion` and `chat` or
`broadcast` on in `config.yml` → `modules`, and `{del}` in the format's
message.

**After a message was deleted, other plugins' lines vanished from chat.**
On an offline-mode server GigaChat redraws the chat without the deleted
message. It brings other plugins' lines back only with PacketEvents installed
and `use-packetevents` on in `config.yml`.

**`<red>` or other tags show instead of a prefix.**
The prefixes are written in MiniMessage: turn on
`minimessage-prefixes` in `config.yml`.

**A player cannot write right after joining.**
That is the bot protection: they have to walk a block first. The setting is
`move-before-chat` in `protection.yml`; the bypass is
`gigachat.bypass.protection`.

**"Wait N s" on every command.**
`command-cooldown` in `config.yml`: 30 seconds between two uses of the same
command by default. The bypass is `gigachat.bypass.cooldown.commands`.

**The advertising filter blocks ordinary phrases.**
`ads.top-level-domains` has an ending that is also a word: `gg`, `top`, `me`.

**GigaChat ignores another plugin's mutes.**
Raise `listener-priority` in `chat.yml`, so GigaChat checks the message after
that plugin.

**Another plugin no longer sees or changes chat.**
Turn off `use-packetevents` in `config.yml`.

**Players get disconnected with a packet compression error.**
Turn off `compress-once` in `config.yml`.

**Another plugin's command runs instead of GigaChat's, or the other way round.**
Names in GigaChat's configs take over commands of the same name, vanilla
`/msg` included. Remove a name from the list to give it back.

**The text shadow is not visible.**
Shadows show on 1.21.4 clients and newer.

**An emoji with a dot in its code does not load.**
A code cannot contain `.`.
