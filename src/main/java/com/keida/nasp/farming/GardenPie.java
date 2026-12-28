package com.keida.nasp.farming;

import com.keida.nasp.core.PackWrapper;
import com.keida.nasp.core.SkillPack;
import com.keida.nasp.core.Slot;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;

/** Three Farming levels for a moment: enough to get into the next part of the Farming Guild early, to plant a celastrus there, and to be given a harder contract. */
public final class GardenPie
{
	private static final int BOOST = 3;
	/** From what level the guildmaster gives out medium and hard contracts. She goes by the level at that moment. */
	private static final int[] CONTRACTS = {65, 85};
	/** The started one first. */
	public static final List<Integer> ITEMS = List.of(ItemID.HALF_GARDEN_PIE, ItemID.GARDEN_PIE);

	private GardenPie()
	{
	}

	/** The same patches and trees, with the ones a pie opens counted as open. */
	public static SkillPack on(SkillPack pack)
	{
		return new PackWrapper(pack)
		{
			@Override
			public int levelAt(Slot slot, int level)
			{
				return helps(slot) ? level + BOOST : level;
			}

			@Override
			public int levelFor(String kind, int level)
			{
				return kind.equals(FarmingPack.CELASTRUS) ? level + BOOST : level;
			}
		};
	}

	/** The level this takes: to get to a patch, or for the next kind of contract. */
	public static int opens(Slot slot, int level)
	{
		return !slot.getKind().equals(CropPack.CONTRACT) ? slot.getLevel() : Arrays.stream(CONTRACTS).filter(c -> c > level).findFirst().orElse(1);
	}

	/** Whether a pie opens something here that the player's own level doesn't. */
	public static boolean isNeeded(Slot slot, int level)
	{
		return (helps(slot) || slot.getKind().equals(CropPack.CONTRACT)) && level < opens(slot, level) && level + BOOST >= opens(slot, level);
	}

	/** Whether there's anything to use one for at this level. */
	public static boolean isUseful(int level)
	{
		return isNeeded(CropPack.JANE, level) || new FarmingPack().slots().stream().anyMatch(s -> isNeeded(s, level));
	}

	/** How many to bring. Each is two bites, but with no level to spare the boost can wear off between eating and using it. */
	public static int count(Slot slot, int level)
	{
		return level + BOOST == opens(slot, level) ? 2 : 1;
	}

	/** The one to eat, or -1 without any. */
	public static int carried(Map<Integer, Integer> bag)
	{
		return ITEMS.stream().filter(bag::containsKey).findFirst().orElse(-1);
	}

	/** The redwood is left out: it takes another five levels. */
	private static boolean helps(Slot slot)
	{
		return slot.getPlace().equals("Farming Guild") && !slot.getKind().equals(FarmingPack.REDWOOD);
	}
}
