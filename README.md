<div align="center">

# GigaChat

**The same chat, only fast.**

[![bStats](https://img.shields.io/bstats/servers/23871?label=servers)](https://bstats.org/plugin/bukkit/GigaChat/23871)
[![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](#installation)

**English** · [Русский](README_RU.md)

[Placeholders](docs/en/placeholders.md) · [Setup](docs/en/setup.md) · [Commands and permissions](docs/en/reference.md)

<img src="images/en/hero.svg" alt="GigaChat's chat: a local, a global and a private message">

</div>

Channels, private messages, filters, formats: the same things every chat
plugin has. The difference is inside. A message is built once, not again for
every player, and with
[PacketEvents](https://github.com/retrooper/packetevents) everyone gets the
very same bytes. Runs on Paper and Folia.

## What it does

### Channels

Local, per world, per server, or across the network. A message that starts
with `!` goes to the global chat, and `/channel` sets the default channel.

<img src="images/en/channels-two.svg" alt="A local message, a note that no one heard it, and a global message">

One channel is one file. A staff chat takes a minute.

<img src="images/en/channels-staff.svg" alt="An ordinary message and two lines of the staff chat">

### Formats

Players choose how they see chat with `/chatformat`. A format changes chat,
private messages and broadcasts at once. Permissions decide who gets which.

<p align="center">
  <img src="images/en/formats-before.svg" width="32%" alt="Chat in the default format">
  <img src="images/en/formats-list.svg" width="32%" alt="The list of formats, chosen with a click">
  <img src="images/en/formats-after.svg" width="32%" alt="The same chat in the vip format: gold names and white text">
</p>

A color, gradient, style and shadow of your own come from `/chatcolor`.
A format can show the player's head too.

<img src="images/en/formats-color.svg" alt="Messages with player heads: a plain one, a bold gold one, a gradient and a colored shadow">

### Private messages

`/msg` and `/reply`, ignore lists, social spy for moderators, and your own
notification sound.

<img src="images/en/pm-both.svg" alt="A sent and a received private message with a tooltip for replying">

### Moderation

The cross next to a message removes it for everyone, even on the other
servers of the network. With
[PacketEvents](https://github.com/retrooper/packetevents) installed, the
messages of other plugins stay in place too.

<img src="images/en/chat-delete.svg" alt="A red cross in front of a message and a tooltip about deleting it">

Filters catch caps, spam, blocked words and advertising. Look-alike letters,
`0` for `o`, stretched words and dots between letters do not help. Your own
command punishes repeat offenders.

<img src="images/en/filters-words.svg" alt="A blocked word covered with asterisks, even when written with dots">

### Mentions and emojis

Type `@name`, and the player hears a sound and sees a line above the hotbar.

<img src="images/en/chat-mention.svg" alt="The yellow name @Steve and a line above the hotbar">

`:heart:` becomes ❤. The codes are suggested as you type.

<img src="images/en/emojis.svg" alt="A message with a heart and a star in place of the codes">

### Broadcasts, auto-replies, a quiz

`/broadcast`, and announcements on a timer.

<img src="images/en/ann-broadcast.svg" alt="A yellow broadcast signed by its author">

The server answers "what is the ip?" by itself.

<img src="images/en/autoreply.svg" alt="A player asks for the IP, the server answers with the address">

A quiz: the first right answer wins a reward.

<img src="images/en/chatgame.svg" alt="A question, answers and the winner's message">

### And more

- **Network:** channels and broadcasts on every server behind BungeeCord or
  Velocity.
- **Bot protection:** walk a block first, then write.
- **For staff:** channel spy and social spy, chat clearing and locking, logs.
- **Database:** SQLite, MySQL, MariaDB or PostgreSQL.
- **A config mistake breaks nothing:** the console shows the file and the
  setting, and chat keeps working as before.
- **Moving from another plugin:** command names are set in the configs, so
  the commands your players know can stay.

## Installation

You need **Paper 1.20+** (or a fork, or Folia) and **Java 21**.
It does not run on Spigot.

1. Put `GigaChat.jar` into `plugins/` and start the server.
2. Choose the language in `plugins/GigaChat/setup.yml`: `language: en`.
3. Run `/gigachat reload`, and the other files appear.

Optional: [PacketEvents](https://github.com/retrooper/packetevents) for speed,
[LuckPerms](https://luckperms.net) or
[Vault](https://github.com/MilkBowl/VaultAPI) for prefixes,
[PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI) for more
placeholders.

## Documentation

Every setting is explained by a comment right in its config. These pages
hold only what one file cannot show:

- **[Setup](docs/en/setup.md)**: where things are, ready recipes, and what to
  check when something fails.
- **[Commands, permissions and placeholders](docs/en/reference.md)**: the
  reference.

## Building and statistics

`./gradlew build` with Java 21. The plugin lands in `build/libs`.

GigaChat sends anonymous statistics to
[bStats](https://bstats.org/plugin/bukkit/GigaChat/23871): the server version,
which modules are on, the database type, whether the network is on and whether
PacketEvents is installed. Turn it off in `plugins/bStats/config.yml`.

## License

GigaChat is licensed under the [Apache License 2.0](LICENSE). Contributions
are accepted under the [Contributor License Agreement](CLA.md); see
[CONTRIBUTING.md](CONTRIBUTING.md).
