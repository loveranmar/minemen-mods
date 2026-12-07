# Minemen Mods (1.8.9 Forge)

Lightweight, standalone Minecraft **1.8.9 Forge** mods built for **Minemen Club Fireball Fight** and general PvP, with full **OneConfig** support.

## Mods Included

| Mod | Scope | What it does |
| --- | --- | --- |
| **Bedbreak Timer** (`bedbreak-timer`) | Minemen Club Fireball Fight | 10:00 countdown until auto-bedbreak. Turns red with a pling & flash at `00:05`, flashes with sound effects on `3, 2, 1`, then counts up from `10:00` until the match ends. |
| **Enemy Respawn Timer** (`enemy-respawn-timer`) | Minemen Club Fireball Fight | Shows a live 3.0s respawn countdown (`<enemy> DIED!`) followed immediately by a 3.0s spawn protection countdown (`<enemy> RESPAWNED!`) for enemies only. |
| **Left-Hand Fireball** (`lefthand-fireball`) | Everywhere | Purely visual — keeps the held fireball in your right hand while launching thrown fireball projectiles from the left-hand position and smoothly converging onto the true path. |
| **Freelook** (`freelook`) | Everywhere | Hold `V` (rebindable) to freely orbit 360° around your player in 3rd person without affecting movement or aim; snaps back on release. |
| **Quick HUD Editor** (`quick-hud-editor`) | Everywhere | Press `Right Control` (rebindable) or run `/hud` to open the live drag-and-drop HUD editor for all OneConfig HUD mods at once. |

## Install

1. Install **Minecraft 1.8.9** with **Forge 11.15.1.2318** and **OneConfig** (included with PolyPatcher / Polyfrost mods).
2. Download the `.jar` files you want from [Releases](https://github.com/loveranmar/minemen-mods/releases).
3. Drop them into your `.minecraft/mods/` folder and launch the game.

## Controls

- **`Right Control`** or **`/hud`** — Open the live HUD editor to drag, resize, and preview all HUD mods.
- **`Right Shift`** — Open OneConfig settings for colors, sounds, offsets, and toggles.
- **`V`** (hold) — Freelook 360° camera orbit.

## Building from Source

Requires **JDK 8**, **Gradle 2.14.1**, and `OneConfig-1.8.9-forge.jar` placed at `libs/OneConfig-1.8.9-forge.jar`:

```bash
cd bedbreak-timer
gradle build
```

Built JARs are output to `<mod>/build/libs/`.
