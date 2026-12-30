# Toolbox (Minecraft Java 26.3, Fabric)

## Build
Upload every file to the top level of your repository. Keep `.github/workflows/build.yml`.
Open Actions, open the newest run and download `layer-blinker-jar`.
Put the jar and Fabric API in your `mods` folder.

## Open the menu
Press K, or use the Toolbox button on the title screen, pause menu or Options.
Pick a section from the list, or "Search all settings".

## In chat
- Ctrl+U: lock or unlock Sticky Chat
- Ctrl+1 to 9: insert a snippet ({x} {y} {z} become your coordinates)
- Ctrl+P: insert coordinates
- Ctrl+R: bring back your last chat text

Nothing is ever sent for you.

## Copy coordinates
Turn F3 on, then press Ctrl+C.

## Voice (needs Simple Voice Chat)
Open Voice from the list. Speech uses Windows voices.
- 20 voice styles and effects (Deep, Demon, Whisper, Alien, Cave, Phone, 8-bit and more)
- Custom effects: stack up to 24 effects, applied in order
- CAPS = yell: a message typed all in capitals is shouted
- Pick a window: sends that program's sound (Windows 10 2004 or newer)
- Muting yourself in voice chat also mutes speech and window audio ("Mute with voice chat")
- Delay before speaking (0 = instant) and "Hear my own speech"
- Long messages start playing after the first sentence. "New cuts off old" drops the previous
  message when you send another. The Voice screen shows how long the last one took to start.
- Ctrl+T in chat: speech mode. Messages are spoken and not sent (needs "Speak my chat" on).
  Commands starting with / still work. Press Ctrl+T in chat again to leave.

## Mods (on / off)
Press Right Shift, or Toolbox > Mods. Every feature has its own switch, plus "All features off".

## Zoom
Hold Z. Scroll while zooming to change how far. Options are under Mods > Zoom.

## Freelook
Hold Left Alt to look around without turning your character.

## HUD
Mods > HUD: FPS, ping, armor status, custom crosshair and scoreboard. "Move things on screen"
to drag them; "Customize" for looks. Low fire and low shield are under Mods > Hand.
The custom crosshair has no attack cooldown indicator.

Mods > Status: FPS, ping, coordinates, direction, clicks per second, clock, speed, memory, server.
Customize > Crosshair / On mob: draw your own, and a different one while a mob or player is in reach.
Size, gap, thickness and overall scale have - and + buttons. "In reach" uses your actual reach,
including changes a server makes to it.

## Armor, potion and inventory HUDs
Mods > HUD turns them on; settings are under "Move things on screen" > Armor / Potion / Inventory.
- Armor: worn, held, arrow and free-slot counts, four number styles, bars, hide-above, and
  "Move as one" off to place every piece separately.
- Potions: replaces the game's effect icons. Mini mode, horizontal, gap, opacity, levels, names,
  and a list for hiding effects.
- Inventory: your 27 slots on screen, mini and vertical modes.
Inspired by Inventory HUD+; written from scratch.

## Settings per server
At the bottom of the Mods menu, "This server" gives the server you're on its own copy of the settings.
Changes there stay on that server. Click it twice to remove the copy and go back to shared ones.
Saved snippets, waypoints, profiles and patterns are shared everywhere.

Turn off "HUD backgrounds" (Mods > Visual) to leave only icons and text on screen. Armor, potion,
inventory, text and scoreboard backgrounds also have their own switches.

## Clock, resets and saves
- The clock shows real time, in-game time or both, 12 or 24 hour. Click it in "Move things", or use
  the Clock tab in Armor / Potion / Inventory.
- In "Move things", click anything then "Reset selected". Click the scoreboard to choose
  Fill my box, Fit my box or Default size.
- "Setting saves" in the Mods menu stores every setting, positions and sizes under a name.
- Held shulker peek also reads bundles, up to the "Peek range" on the Clock tab, never through walls.

## Resizing
Right Shift > Move things on screen: drag the middle to move. Drag a corner or
scroll to resize evenly; drag a side to stretch just that direction (10% to 1000%). Scroll over the crosshair to size it.
The scoreboard is scaled to fit the box you set, whatever size the server's is. Preview and hover
map sizes are under Customize > Text/Score.

## Shulker boxes and ender chests
Hover one in your inventory to see its slots. Tap Ctrl (press and let go) to look inside: hover
items for tooltips, click a shulker box to open it, tap Ctrl again to go back.
The game only knows your ender chest while it is open, so open it once first; the preview shows
what it held last time. Looking at a placed ender chest shows the same ("Look at ender chest", off by default).
Look at a player within reach who is holding a shulker box to see inside it ("Held shulker peek").
It only shows what the server sends, and some servers may not allow it, so check their rules.
Maps show their pictures, only if you've carried or seen them since joining the server.

## Items tab and extras
Pickup (+) and drop (-) lines, each movable in "Move things on screen". Switches to stop the
mouse wheel changing hotbar slots or scrolling inventories. Also: death coordinates in chat,
a low durability alert, and the total of the item you hold. All have switches in Mods.
Death coordinates, durability alert, item total and "New cuts off old" are off by default.

## Hand View
Toolbox > Hand View: drag sliders to resize, move and turn what you hold, for each hand.
Also hide the empty hand, or switch off the swing, swap and eating animations.
"Bobbing: Hands only" keeps the camera still while your hands bob (40% to start, adjustable).
It needs View Bobbing on in Minecraft's options.
There is an optional keybind, not set by default. Held filled maps are not changed.

## Maps
Filled maps show their picture in the slot, and enlarged when you hover.

## Server resource packs
A loaded server pack can be moved in Options > Resource Packs. Put your packs above it
and yours win. It stays loaded.
App audio: install a virtual cable, set the app's output to it in Windows Volume mixer,
pick that cable in the Voice screen and turn Device audio on.
These sounds are sent even while your mic is muted. Turning voice chat off stops them.

## Limits
Required resource packs can't be declined.
