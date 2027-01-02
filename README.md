# NASP-Sailing

**N**ot **A**nother **S**killing **P**lugin. Yes, another one. This one is for Sailing.

Pick a goal level, press **Show me the way**, and follow the line. It picks what's fastest at your level, takes you there and helps you on board.

## What it does

- **Sea charting:** one sea at a time, starting with the one that gives the most for the least sailing. It knows where ducks stop, where to use a weather station, and the answers to the mermaids' riddles.
- **Courier tasks:** sends you to the notice board that pays best, outlines the tasks to take, and shows where each crate goes. If there's something to chart on the way and it pays, you do that too.
- **Barracuda Trials:** from level 30. A green line shows where to sail, around rocks and clouds and from crate to crate.
- **Shipwreck salvaging:** takes you to the biggest wrecks you can do, and to a salvaging station when you're full. Slower but easy going, so it starts switched off.
- **Deep sea trawling:** takes you to a shoal and says what to do with your net. It starts switched off.
- **Bounty tasks:** takes you hunting for the ones you've taken, and back to hand them in. It starts switched off.

You can turn each of them on or off in the side panel.

## Getting started

1. Do the **Pandemonium** quest. It gives you your first boat.
2. Get **[Shortest Path](https://runelite.net/plugin-hub/show/shortest-path)** from the Plugin Hub. It draws the line to follow.
3. Open your bank once, so it knows what you have.
4. Open NASP-Sailing in the side panel, set your goal level and press **Show me the way**.

## On board

It points out:

- **What to click next:** the helm, the sails, the cargo hold or the gangplank
- **When to trim your sails**, and how long the speed boost lasts
- **Danger:** rapids your boat can't take, and storm clouds about to strike
- **Spots to chart** as you sail past, and when you're close enough
- **The right crate** to take out of the cargo hold
- **Repairs,** when your boat needs mending
- **Finds at sea:** castaways, clams, lost crates, clues and more
- **Motes** to harvest from your crystal extractor, and where to release them in a trial

The line always goes by water, and only to ports you can dock at.

## The side panel

- **XP an hour:** what to expect, next to what you're really getting. Yours shows up after about five minutes.
- **Worth unlocking:** quests that give Sailing XP and that you have the level for.
- **Next for your boat:** which upgrade helps most right now, how much time it saves, and what's missing for it. **Get this now** takes you through it, hidden plans included.
- **Boat parts:** every part your levels allow that beats the one on your boat, and the next ones on the way to your goal, with prices. One button buys it all in one go and takes you to the shipwright, in as few trips as your bag allows. What's for later waits in your bank.
- **Crew you can hire:** who's next, and the way there.
- **Your boats:** where each one is.
- **Road to your goal:** what to do from which level, and how long it takes.

## Options worth knowing

- **Easier clicks:** a left click can do what's up next, like taking the helm, setting the sails or opening the cargo hold. They're off until you press **Turn on** in the side panel. Hold shift for the usual click.
- **Boats and charting on the map** marks your boats on the world map, and what's left to chart while you're being shown the way. It starts on.
- **Cargo count** shows how full your cargo hold is. It starts on.
- **Cut corners in trials** draws the shortest line, right along the rocks. Off gives you one that's easier to sail.
- **Show where you're heading** marks the tile your boat is really on and where it's going.
- **Quiet crews** hides what crewmates say above their heads.

## Good to know

- Need something from the bank? You go there first, and a bank tab shows just what to take.
- Tasks you've already taken are finished first, even if something else is faster.
- Suggested XP rates are from the OSRS Wiki, except for couriers and for charting below level 22, which are estimates.
- **Used Sailing in Not Another Skilling Plugin before?** Your settings and progress are taken over the first time.
- With NASP-Farming on too, only one leads the way at a time. Start a farming run, and Sailing waits until it's over.
- It goes on where you were after a restart.
- It never clicks or types for you, and makes no network requests of its own.

## How the code works

For reviewers, and anyone curious.

| | |
|---|---|
| **Reads** | Levels, XP, quests, inventory, worn gear, the bank while it's open, and the boats, objects and NPCs around you |
| **Saves** | Its own settings, your bank contents and how far you got, through RuneLite |
| **Never** | Clicks, types, moves or trades for you, or changes another plugin's settings |
| **Doesn't use** | Network requests, telemetry, files, reflection, native code or extra libraries |

- **Start here:** [`NaspSailingPlugin.onGameTick`](src/main/java/com/keida/naspsailing/NaspSailingPlugin.java) is what happens every tick, in order.
- **Menus:** only [`TeleportClick`](src/main/java/com/keida/naspsailing/TeleportClick.java) and [`DeckClicks`](src/main/java/com/keida/naspsailing/DeckClicks.java) change them.
- **Full guide:** [How the code works](docs/ARCHITECTURE.md) has every file in one line, and what is tested.
- **Checked on every push:** a script searches the source for anything that would break the table above.

## Building

`./gradlew build` compiles and runs the tests, and `./gradlew run` starts RuneLite with the plugin loaded. Gradle needs Java 17 to 23 here.

Data and ideas from other projects are credited in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).
