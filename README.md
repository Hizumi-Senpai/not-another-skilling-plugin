# NASP-Construction

**N**ot **A**nother **S**killing **P**lugin. Yes, another one. This one is for Construction.

Pick a goal level and what you want in your house, press **Start**, and follow along. It tells you what to build, gets you the supplies and points at what to click.

*This is an early version, still being tested.*

## What it does

- **Training:** what's fastest at your level with the rooms you have, and how much of everything it takes.
- **Your house:** pick the pool, jewellery box, portal nexus and other teleports you want. Your goal level follows from that, and everything to build comes up in order.
- **One trip for it:** what you can build for your house now goes on one list, as far as it fits.
- **New rooms:** you take the coins along, and the door to put a room behind is outlined. Rooms go where they're best in the end, so you don't have to move them later.
- **A butler:** it takes you through the two bedrooms and the bell he needs, then to the Servants' Guild to hire him. After that he brings your planks. From level 50 you can switch to a demon butler, who's faster.
- **Nexus teleports:** pick what goes in. The runes are on your list, and you're shown how to put them in.
- **Mahogany Homes:** cheaper but slower. Pick it under *Make something else*, and it takes you to the right house and shows what to fix.

## Getting started

1. Have a house. The **Daddy's Home** miniquest gives you one for free.
2. Get **[Shortest Path](https://runelite.net/plugin-hub/show/shortest-path)** from the Plugin Hub. It draws the line to follow.
3. Open your bank once, so it knows what you have.
4. Go into your house in building mode once, so it knows what's there.
5. Open NASP-Construction in the side panel, set your goal level and press **Start**.

## The side panel

- **What's next:** your training and everything for your house in one list, with the level, the cost and any room it needs.
- **Cheaper route:** shows what you'd save and how many more inventories it takes. You choose.
- **For your house:** switch on what you want. You can stop a pool, nexus or jewellery box at an earlier one.
- **Worth unlocking:** what you can't buy for it and how to get it.
- **Everything to your goal:** one shopping list, for who'd rather go shopping once.

## Options worth knowing

- **Left-click the next step** is off until you turn it on. A left click then opens the bank, takes out the right amount, uses your teleport, builds and removes the furniture you're on, and talks to your servant. In the furniture menu, press 1 for the one that's outlined. Hold shift for the usual click.
- **Spending:** *Fastest*, *Balanced* or *Thrifty*.

## Good to know

- At the Grand Exchange, type the start of a name and only what's missing comes up.
- **Used Construction in Not Another Skilling Plugin before?** Your goal, your house and your settings are taken over the first time.
- With other NASP plugins on too, only one leads the way at a time. Start a farming run, and Construction goes on once it's over.
- It goes on where you were after a restart.
- It never clicks or types for you, and makes no network requests of its own.

## How the code works

For reviewers, and anyone curious.

| | |
|---|---|
| **Reads** | Levels, XP, quests, inventory, worn gear, the bank while it's open, and the objects and NPCs around you |
| **Saves** | Its own settings, your bank contents and what's in your house, through RuneLite |
| **Never** | Clicks, types, moves or trades for you, or changes another plugin's settings |
| **Doesn't use** | Network requests, telemetry, files, reflection, native code or extra libraries |

- **Start here:** [`NaspConstructionPlugin.onGameTick`](src/main/java/com/keida/naspconstruction/NaspConstructionPlugin.java) is what happens every tick, in order.
- **Menus:** only [`TeleportClick`](src/main/java/com/keida/naspconstruction/TeleportClick.java) changes them.
- **Full guide:** [How the code works](docs/ARCHITECTURE.md) has every file in one line, and what is tested.
- **Checked on every push:** a script searches the source for anything that would break the table above.

## Building

`./gradlew build` compiles and runs the tests, and `./gradlew run` starts RuneLite with the plugin loaded. Gradle needs Java 17 to 23 here.

Data and ideas from other projects are credited in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).
