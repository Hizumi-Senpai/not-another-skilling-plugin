package com.keida.naspconstruction;

import com.keida.naspconstruction.core.SpendStyle;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(ConstructionConfig.GROUP)
public interface ConstructionConfig extends Config
{
	String GROUP = "naspconstruction";

	@ConfigItem(keyName = "spendStyle", name = "Spending",
		description = "Fastest: the most XP an hour. Balanced: pays extra only where it saves real time. Thrifty: the lowest cost that still gets there, with Mahogany Homes.", position = 1)
	default SpendStyle spendStyle()
	{
		return SpendStyle.FASTEST;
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
		description = "Outline furniture, doors, your servant and whatever else to click next, and point the game's arrow at it", position = 22, section = GUIDE)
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
		description = "Pack a teleport to your house and one back to a bank, and have Shortest Path use them", position = 27, section = GUIDE)
	default boolean packTeleports()
	{
		return true;
	}

	@ConfigItem(keyName = "leftClickTeleports", name = "Left-click the next step",
		description = "While you're being shown the way, a left click opens the bank or the Exchange, takes out the right amount, uses the teleport to the next stop, builds and removes the furniture you're training with (and 1 on your keyboard picks it in the furniture menu), and talks to your servant when you need planks. Hold shift for the usual click.",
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
