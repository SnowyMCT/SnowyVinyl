**English** | [简体中文](README_zh.md)

# SnowyVinyl

Bring your own music to Minecraft — listen from a menu, or press it into discs for the Jukebox.

SnowyVinyl turns ordinary `.ogg` files into an in-game music library: drop them into `plugins/SnowyVinyl/musics/`, run `/vinyl import`, and enjoy them from a paginated song menu or as custom music discs that play in vanilla Jukeboxes. The plugin builds and hosts its own resource pack, so there is nothing else to install or configure — just Paper 1.21.11.

## Why SnowyVinyl

- 🎵 **Your music, your library** — batch-import your own `.ogg` tracks with one command.
- 🎧 **Listen your way** — pick a song from the menu, or right-click a Jukebox with a custom disc to hear the original track.
- 📦 **Zero-setup hosting** — built-in resource pack server, delivered automatically to joining players.
- 🎛️ **Make it yours** — menus, items, lore and messages are fully configurable, with Chinese and English language files included.
- ⚡ **Live reload** — change config, text or menus and apply with `/vinyl reload`.

## Quick start

1. Put `.ogg` files into `plugins/SnowyVinyl/musics/`.
2. Set `resource-pack.public-url` in `config.yml` to an address your players can reach.
3. Run `/vinyl import` to build the library and resource pack.
4. Listen with `/vinyl menu`, or grab a disc with `/vinyl disc <id>` and right-click a Jukebox.
   (Newly imported songs need one server restart before their discs work — menu listening works right away.)
5. `/vinyl settings` lets each player choose whether background music pauses while listening.

## Commands

Alias: `/sv`

| Command | What it does | Permission |
|---|---|---|
| `/vinyl help` | Show available commands | None |
| `/vinyl menu` | Open the song shelf | `snowyvinyl.use` |
| `/vinyl play <id>` | Play a song for yourself | `snowyvinyl.use` |
| `/vinyl stop` | Stop your current playback | `snowyvinyl.use` |
| `/vinyl disc <id>` | Get a music disc for a song | `snowyvinyl.use` |
| `/vinyl settings` | Open your personal settings | `snowyvinyl.use` |
| `/vinyl status` | Show plugin, library and playback status | `snowyvinyl.use` |
| `/vinyl import` | Import songs from the `musics` folder | `snowyvinyl.admin` |
| `/vinyl reload` | Reload config, language, GUIs and resource pack | `snowyvinyl.admin` |

`snowyvinyl.use` is granted to everyone by default; `snowyvinyl.admin` defaults to operators.

## Good to know

- Paper 1.21.11 and Java 21; no extra plugins required.
- Currently supports `.ogg` (Vorbis) files only.
- Clients must accept the resource pack to hear the music.
- Vanilla only loads jukebox songs at startup, so discs from new songs need one restart after importing.

## Notice

- This document was written with the help of AI tools.

Licensed under MIT · by SnowyMC & Monostar14
