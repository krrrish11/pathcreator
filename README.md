# PathCreator (Fabric, Minecraft 26.3)

Build: JDK 25 and Gradle 9.6.0, then `gradle build`. The jar is in `build/libs/`.
Or push this folder to GitHub and download the jar from the Actions run.
Install: put the jar and Fabric API in `mods/` (client and server).

Use: `/pathmaker` gives the Path Wand (also in Tools & Utilities). Right-click to add points,
hold on the line and pull to curve, hold a point to drag, scroll on a point to bend, left-click to remove,
sneak + right-click for the menu. Also `/pathmaker menu|build|undo|clear`.

## Good to know
- Preview blocks are only visible to you; green glass marks your points. It covers 96 blocks around you.
- Stone, dirt, sand and terracotta floors count as natural ground. Keep the line away from them.
- Scroll is detected as a one-slot hotbar change, so pressing the next number key on a point also bends it.
- Undo keeps the last 10 paths, until the server stops.
- A path crossing itself on a slope may need a jump.
