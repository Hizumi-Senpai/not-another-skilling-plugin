package com.keida.naspsailing;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup(SailingConfig.GROUP)
public interface SailingConfig extends Config
{
	String GROUP = "naspsailing";

	@ConfigSection(name = "Sailing", description = "What to train Sailing with", position = 0)
	String SAILING = "sailing";

	@Range(min = 2, max = 99)
	@ConfigItem(keyName = "sailingGoal", name = "Goal level", description = "The Sailing level to plan for", position = 1, section = SAILING)
	default int sailingGoal()
	{
		return 30;
	}

	@ConfigItem(keyName = "sailCharting", name = "Sea charting", description = "Suggest sea charting, and mark spots you can chart as you sail past", position = 2, section = SAILING)
	default boolean sailCharting()
	{
		return true;
	}

	@ConfigItem(keyName = "sailCouriers", name = "Courier tasks", description = "Suggest courier tasks", position = 3, section = SAILING)
	default boolean sailCouriers()
	{
		return true;
	}

	@ConfigItem(keyName = "sailTrials", name = "Barracuda Trials", description = "Suggest the Barracuda Trials", position = 4, section = SAILING)
	default boolean sailTrials()
	{
		return true;
	}

	@ConfigItem(keyName = "sailSalvaging", name = "Shipwreck salvaging", description = "Suggest shipwreck salvaging, which is slower but easy going, and mark the wrecks you can salvage", position = 5, section = SAILING)
	default boolean sailSalvaging()
	{
		return false;
	}

	@ConfigItem(keyName = "sailTrawling", name = "Deep sea trawling", description = "Suggest deep sea trawling, take you to the shoals, and say what to do with your net. Needs a trawling net and 69 Fishing.", position = 6, section = SAILING)
	default boolean sailTrawling()
	{
		return false;
	}

	@ConfigItem(keyName = "sailBounties", name = "Bounty tasks", description = "Take you hunting for bounties you have taken from a notice board, outline the best one on the board, and mark the animals. Needs a cannon.", position = 7, section = SAILING)
	default boolean sailBounties()
	{
		return false;
	}

	@ConfigItem(keyName = "sailAlert", name = "Charting alert", description = "Light up the screen and show a sign when you reach something to chart", position = 8, section = SAILING)
	default boolean sailAlert()
	{
		return true;
	}

	@ConfigItem(keyName = "sailBoost", name = "Speed boost timer", description = "Count down the burst of speed after you trim the sails", position = 9, section = SAILING)
	default boolean sailBoost()
	{
		return true;
	}

	@ConfigItem(keyName = "sailRapids", name = "Mark rapids and lightning", description = "Show where rapids are: red if they would damage your boat, green if your helm can take them. Storm clouds turn red when they're about to strike.", position = 10, section = SAILING)
	default boolean sailRapids()
	{
		return true;
	}

	@ConfigItem(keyName = "sailHealth", name = "Boat health warning", description = "Warn you when your boat is down to half its health, and point out your repair kits", position = 11, section = SAILING)
	default boolean sailHealth()
	{
		return true;
	}

	@ConfigItem(keyName = "sailTrialMarks", name = "Trial line and crates", description = "In the Barracuda Trials, draw the line to sail and mark the crates, the rum, and the rocks that need a toad", position = 12, section = SAILING)
	default boolean sailTrialMarks()
	{
		return true;
	}

	@ConfigItem(keyName = "sailFast", name = "Cut corners in trials", description = "Draw the shortest line, right along the rocks. Off gives you a wider line that's easier to sail.", position = 13, section = SAILING)
	default boolean sailFast()
	{
		return false;
	}

	@ConfigItem(keyName = "sailRocks", name = "Outline rocks in trials", description = "Outline the rocks and other things to stay clear of in the Barracuda Trials", position = 14, section = SAILING)
	default boolean sailRocks()
	{
		return false;
	}

	@ConfigItem(keyName = "sailCargo", name = "Cargo count", description = "Show how full your cargo hold is. Open it once for the count to start.", position = 15, section = SAILING)
	default boolean sailCargo()
	{
		return true;
	}

	@ConfigItem(keyName = "sailFinds", name = "Finds at sea", description = "Say when there's a castaway, giant clam, lost crate, clue or something else to grab near your boat, when your crystal extractor has a mote, and when the cargo hold is full", position = 16, section = SAILING)
	default boolean sailFinds()
	{
		return true;
	}

	@ConfigItem(keyName = "sailMap", name = "Boats and charting on the map", description = "Show your boats on the world map, and what's left to chart while you're being shown the way", position = 17, section = SAILING)
	default boolean sailMap()
	{
		return true;
	}

	@ConfigItem(keyName = "sailClicks", name = "Easier clicks aboard",
		description = "Puts the cargo hold on top when you're not steering, keeps the sails out of the way until you are, and in a trial keeps everything on deck you don't need out of the way, so you can't let go of the helm by accident. Hold shift for the usual click.",
		position = 18, section = SAILING)
	default boolean sailClicks()
	{
		return false;
	}

	@ConfigItem(keyName = "sailQuiet", name = "Quiet crews", description = "Hides what crewmates say above their heads, on your boat and others", position = 19, section = SAILING)
	default boolean sailQuiet()
	{
		return false;
	}

	@ConfigItem(keyName = "sailCourse", name = "Show where you're heading", description = "Mark the tile your boat is really on, and draw a line to where it will be in five ticks", position = 20, section = SAILING)
	default boolean sailCourse()
	{
		return false;
	}

	@ConfigSection(name = "Showing the way", description = "What you see and click on the way", position = 20)
	String GUIDE = "guide";

	@ConfigItem(keyName = "drawPath", name = "Draw the way",
		description = "Have the Shortest Path plugin draw the way to the next stop", position = 21, section = GUIDE)
	default boolean drawPath()
	{
		return true;
	}

	@ConfigItem(keyName = "highlightPatch", name = "Outline where to go",
		description = "Outline docks, helms, caves and whatever else to click next, and point the game's arrow at it", position = 22, section = GUIDE)
	default boolean highlightPatch()
	{
		return true;
	}

	@ConfigItem(keyName = "showBox", name = "Show the next step on screen",
		description = "A small box with what to do next", position = 23, section = GUIDE)
	default boolean showBox()
	{
		return true;
	}

	@ConfigItem(keyName = "highlightItems", name = "Point out items",
		description = "Show what to take or use in your bank and inventory while you're being shown the way", position = 24, section = GUIDE)
	default boolean highlightItems()
	{
		return true;
	}

	@ConfigItem(keyName = "itemStyle", name = "How to point them out",
		description = "An outline, a word like Use, Drop or Wear, or both", position = 25, section = GUIDE)
	default ItemStyle itemStyle()
	{
		return ItemStyle.BOTH;
	}

	@ConfigItem(keyName = "openBankTab", name = "Open the item tab in the bank",
		description = "Switch the bank to just what you need when it's time to take it out. The button in the bank's title bar always works.",
		position = 26, section = GUIDE)
	default boolean openBankTab()
	{
		return true;
	}

	@ConfigItem(keyName = "packTeleports", name = "Use tabs and jewellery",
		description = "Have Shortest Path use the teleports you carry on the way to your boat, and bring one from the bank when that's quicker", position = 27, section = GUIDE)
	default boolean packTeleports()
	{
		return true;
	}

	@ConfigItem(keyName = "leftClickTeleports", name = "Left-click the next step",
		description = "While you're being shown the way, a left click opens the bank, takes out the right amount, uses the teleport to the next stop, travels with whoever has the boat and dials fairy rings. At sea it takes the helm, sets and trims the sails, opens the cargo hold, gets on and off, picks up crates, asks the shipwright for your boat and starts a trial. Hold shift for the usual click.",
		position = 28, section = GUIDE)
	default boolean leftClickTeleports()
	{
		return false;
	}

	@ConfigItem(keyName = "minigameTeleports", name = "Allow minigame teleports",
		description = "Let Shortest Path use minigame teleports", position = 29, section = GUIDE)
	default boolean minigameTeleports()
	{
		return false;
	}
}
