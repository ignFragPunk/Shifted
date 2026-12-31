# Shifted

A Hypixel Skyblock mod that is heavily focused on the rift QoL

you can open the gui with **`/shifted`**

![Shifted menu](https://raw.githubusercontent.com/ignFragPunk/Shifted/main/images/gui.png)

---
## Features

### Vampire slayer

- **Mechanics Hud:** timers for your boss's mechanics, each one can be hidden, and each has its own color
- **Mania helper:** highlights the safe blocks during mania, works even with bosses near yours
- **Mania ending warning:** tells you when mania is safe and when it will end
- **Impel click fix:** fixes the problem with vanilla mc where a click right after you turn is sent with your old angle, so the impel doesn't count. this delays your click at impel by 1 tick. **Use at your own risk**
- **Impel right click:** warns you to right click when an entity is in your crosshair during a click impel
- **Quest XP:** shows your real quest xp and which kill will spawn the boss, in a Hud or in the scoreboard
- **Mob highlight:** outlines thralls, splatters and fledglings
- **Boss hitbox:** shows your boss's hitbox
- **Ichor predictor:** tells you when ichor will spawn
- **Steak indicator:** outlines the boss and highlights your steak slot when you can use it
- **Phase skip helper:** helps you hit the boss between manias and shows when stonewrath will happen, with an option to hide clotgoyles
- **Landing boxes:** a 3D box that shows you where clotgoyles and killer spring tower will land
- **Tracers:** lines to your boss's Ichor, killer spring tower and clotgoyles
- **Chat broadcasts** *(optional)*: sends your boss spawn, loot share message, each mania, phase fails and kill time to **party** chat, you can customize the messages, and they are sent automatically when enabled
- **Aggro alert:** tells you when you aggroed someone's boss (joined a boss fight), and your helpers (mechanics Hud, mania helper, landing boxes, tracers) follow that boss
- **Loot share helper:** shows what you still need to get loot share from another player's boss

![Vampire slayer](https://raw.githubusercontent.com/ignFragPunk/Shifted/main/images/vampire.png)

### Slayers

- **Bosses per hour Hud:** for every slayer type, with a session reset
- **Boss spawn notification.**
- **Kill time:** shows how long your boss took and your best time for that tier
- **Inventory lock:** locks your inventory and ESC keys during boss fight, can be turned on for vampire only or all slayers
- **Sven T5 highlight:** outlines sven t5 and the chief it hid in, and predicts which one it is flying to
- **Sven T5 tracer:** draws a line to sven t5 and the chief it hid in
- **Click swap order fix:** fixes the problem with vanilla mc bug where if the player click from slot 1 and swap to slot 2 in the same tick, it will click on the new slot, not the old slot. **Use at your own risk**

![Sven T5 highlight](https://raw.githubusercontent.com/ignFragPunk/Shifted/main/images/sven.png)

### Rift

- **Ubik's Cube reminder:** once, or every few minutes, with an optional Hud timer
- **Crux helper:**
  - **Scribe:** highlights the coal blocks a scribe places, and an *always visible* option keeps them visible behind other blocks
  - **Scribe skip:** when your scribe floats up, it tells you how far to run so it comes back down without breaking the coal, won't work if other players are nearby (credits to aluniko for the method)
  - **Frozille:** highlights the ice shell the frozille spawns so you know which ice to break.
- **Teleport block overlay:** outlines the block aotl will teleport you to
- **Effigy tracker:** shows when each effigy spawns and outlines the ones you can break
- **`/rift`:** warps you to the rift
### Loot

- **Accurate drop chances:** displays the drop chance with your magic find for your drops in chat
- **Dry streak Hud:** shows your kills and how dry you are on the drops you add

### Visual

- **Remove nausea**
- **Skill level numbers:** shows skill levels as numbers instead of the roman numerals
- **Item names:** rename items client-side
- **Skip front view:** f5 only switches between first person and the back view
- **Party highlight:** outlines your party members
- **FPS, TPS and ping Hud**
- **Short stash message:** makes hypixel's stash reminder 1 line, you can choose how often it shows

### Settings

- Move every Hud element, and **share your settings** as an import/export
- **Accent color, background color and Hud opacity**
- **Turn off all features:** in one click, you can undo it for 10 minutes
- **Update checker:** checks github for new versions of the mod

---

### Credits

- Tracer line rendering adapted from [SkyHanni](https://github.com/hannibal002/SkyHanni) (LGPL-2.1).
- Menu icons: [Google Material Symbols](https://fonts.google.com/icons) (Apache 2.0).

### License

Copyright (C) 2026 FragPunk

Licensed under [LGPL-2.1](LICENSE). If you use my code, credit me with a link to this repo