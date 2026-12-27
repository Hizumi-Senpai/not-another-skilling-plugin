package com.keida.nasp.farming;

import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;

/**
 * The boss that's grown in a cave in the Farming Guild. It takes combat gear, so it gets a trip of its own and never joins a run.
 * Level, XP and growth time are from the OSRS Wiki (read 27 December 2026). The region and varbit are from RuneLite.
 */
public final class Hespori
{
	public static final String KIND = "HESPORI";
	public static final int LEVEL = 65;
	/** Where the cave's entrance leads. */
	public static final Slot SLOT = new Slot("5021." + VarbitID.FARMING_TRANSMIT_J, "Farming Guild cave", KIND, LEVEL, 1242, 10082);
	/** The seed can't be bought. */
	public static final Option SEED = new Option(KIND, "Hespori", KIND, LEVEL, 62 + 12600, 1920, Supply.stacking(ItemID.HESPORI_SEED, "Hespori seed", 1), ItemID.HESPORI_SEED, null);
	public static final String GEAR = "Bring combat gear and food. It's weak to slash and to fire spells.";

	private Hespori()
	{
	}
}
