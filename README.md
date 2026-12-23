# Layer Blinker (Minecraft Java 26.3, Fabric)

## Build the jar
1. Install a Java 25 JDK (for example Temurin 25).
2. Open a terminal in this folder.
   - Windows: `.\gradlew.bat build`
   - macOS / Linux: `chmod +x gradlew && ./gradlew build`
3. The mod is `build/libs/layer-blinker-1.0.0.jar`.

No Java install: put these files (including the hidden `.github` folder) in a GitHub repository.
The "build" action makes the jar; download it from the finished run.

## Install
Install Fabric Loader for 26.3, then put the jar and Fabric API in your `mods` folder.

## Use
Press K in a world. Press F5 to watch your own skin.
- Layers: turn each layer on or off.
- Auto: give a layer its own blink speed.
- Animate: use a preset or build your own steps.
- More: resume timers on join, stop everything.

Speeds are limited to 100 ms or slower, and timing follows the game tick (50 ms).
