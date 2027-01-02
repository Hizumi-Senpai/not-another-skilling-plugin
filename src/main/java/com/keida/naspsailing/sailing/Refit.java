package com.keida.naspsailing.sailing;

import com.keida.naspsailing.core.Supply;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.runelite.api.gameval.ItemID;

/**
 * The skiff and the parts worth putting on it for training: what the Barracuda Trials ask for, and what makes it faster.
 * Levels and materials are from the OSRS Wiki, and how the game numbers the parts from the Boat Upgrades plugin
 * (BSD 2-Clause).
 */
public final class Refit
{
	/** Before the first trial opens a raft does fine, as long as it can take the gentle rapids and a few knocks. */
	private static final int FIRST_TRIAL = 30;

	/** What kind of part it is, which is also the order the plugin reads them off a boat in. */
	public enum Part
	{
		BOAT, HULL, SAILS, HELM, KEEL, FACILITY
	}

	private static final List<Refit> ALL = Collections.unmodifiableList(Arrays.asList(
		new Refit("Skiff", Part.BOAT, 1, 15, 1, "The only boat the trials allow. Any shipwright sells it", new Supply(ItemID.COINS, "Coins", 15_000)),
		new Refit("Iron helm", Part.HELM, 1, 17, 14, "Needed for the Tempor Tantrum", new Supply(ItemID.PLANK_OAK, "Oak plank", 3),
			new Supply(ItemID.IRON_BAR, "Iron bar", 6)),
		new Refit("Oak mast and linen sails", Part.SAILS, 1, 24, 11, "Needed for the Tempor Tantrum", new Supply(ItemID.OAK_LOGS, "Oak logs", 10),
			new Supply(ItemID.NAILS_IRON, "Iron nails", 40), new Supply(ItemID.BOLT_OF_LINEN, "Bolt of linen", 5)),
		new Refit("Teak hull", Part.HULL, 2, 31, 23, "A third faster", new Supply(ItemID.SAILING_BOAT_HULL_PART_TEAK, "Teak hull parts", 10),
			new Supply(ItemID.NAILS, "Steel nails", 300), new Supply(ItemID.SWAMP_TAR, "Swamp tar", 20), new Supply(ItemID.LEAD_BAR, "Lead bar", 5)),
		new Refit("Teak mast and canvas sails", Part.SAILS, 2, 36, 26, "Longer speed boosts", new Supply(ItemID.TEAK_LOGS, "Teak logs", 10),
			new Supply(ItemID.NAILS, "Steel nails", 40), new Supply(ItemID.BOLT_OF_CANVAS, "Bolt of canvas", 5)),
		new Refit("Mahogany mast and canvas sails", Part.SAILS, 3, 52, 45, "Longer speed boosts", new Supply(ItemID.MAHOGANY_LOGS, "Mahogany logs", 10),
			new Supply(ItemID.NAILS_MITHRIL, "Mithril nails", 40), new Supply(ItemID.BOLT_OF_CANVAS, "Bolt of canvas", 5)),
		new Refit("Mithril helm", Part.HELM, 3, 55, 47, "Needed for the Jubbly Jive, with an inoculation station", new Supply(ItemID.PLANK_MAHOGANY, "Mahogany plank", 3),
			new Supply(ItemID.MITHRIL_BAR, "Mithril bar", 6)),
		new Refit("Adamant keel", Part.KEEL, 4, 66, 62, "Needed for the Gwenith Glide", new Supply(ItemID.SAILING_BOAT_KEEL_PART_ADAMANT, "Adamant keel parts", 10),
			new Supply(ItemID.LEAD_BAR, "Lead bar", 5))));

	private static final String RAPIDS = "Gentle rapids damage your boat without it";
	private static final String STURDY = "Your boat can take more damage, and fitting it repairs the boat";
	private static final Refit RAFT_HELM = new Refit("Iron helm", Part.HELM, 1, 17, 14, RAPIDS, new Supply(ItemID.PLANK_OAK, "Oak plank", 2),
		new Supply(ItemID.IRON_BAR, "Iron bar", 4));
	private static final Refit SKIFF_HELM = new Refit("Iron helm", Part.HELM, 1, 17, 14, RAPIDS, new Supply(ItemID.PLANK_OAK, "Oak plank", 3),
		new Supply(ItemID.IRON_BAR, "Iron bar", 6));
	private static final Refit RAFT_BASE = new Refit("Oak base", Part.HULL, 1, 20, 8, STURDY, new Supply(ItemID.OAK_LOGS, "Oak logs", 10),
		new Supply(ItemID.ROPE, "Rope", 6), new Supply(ItemID.SWAMP_TAR, "Swamp tar", 10));
	private static final Refit SKIFF_HULL = new Refit("Oak hull", Part.HULL, 1, 20, 8, STURDY, new Supply(ItemID.SAILING_BOAT_HULL_PART_OAK, "Oak hull parts", 10),
		new Supply(ItemID.NAILS_IRON, "Iron nails", 300), new Supply(ItemID.SWAMP_TAR, "Swamp tar", 20));

	private final String name;
	private final Part part;
	private final int tier;
	private final int sailing;
	private final int construction;
	private final String why;
	private final List<Supply> materials;

	/** @param tier how the game numbers this version of the part, counting from 0 */
	private Refit(String name, Part part, int tier, int sailing, int construction, String why, Supply... materials)
	{
		this.name = name;
		this.part = part;
		this.tier = tier;
		this.sailing = sailing;
		this.construction = construction;
		this.why = why;
		this.materials = List.of(materials);
	}

	/**
	 * The next thing to get for the boat, or null if there's nothing more to do before the goal.
	 *
	 * @param raft what the raft has in {@link Part} order, or null without a raft
	 * @param skiff the same for the skiff
	 */
	public static Refit next(int[] raft, int[] skiff, int goal)
	{
		if (goal <= FIRST_TRIAL)
		{
			int[] boat = skiff != null ? skiff : raft;
			return boat == null ? null : (skiff != null ? Stream.of(SKIFF_HELM, SKIFF_HULL) : Stream.of(RAFT_HELM, RAFT_BASE))
				.filter(r -> boat[r.part.ordinal()] < r.tier && r.sailing <= goal).findFirst().orElse(null);
		}
		for (Refit refit : ALL)
		{
			boolean has = skiff != null && (refit.part == Part.BOAT || skiff[refit.part.ordinal()] >= refit.tier);
			// A better version of the same part makes this one pointless, so only the cheapest missing one is suggested.
			if (!has && refit.sailing <= goal)
			{
				return refit;
			}
		}
		return null;
	}

	public static Set<Integer> items()
	{
		Set<Integer> items = new HashSet<>();
		Stream.concat(ALL.stream(), Stream.of(RAFT_HELM, RAFT_BASE, SKIFF_HELM, SKIFF_HULL)).forEach(r -> r.materials.forEach(m -> items.add(m.getItemId())));
		return items;
	}

	public String getName()
	{
		return name;
	}

	public int getSailing()
	{
		return sailing;
	}

	public int getConstruction()
	{
		return construction;
	}

	public String getWhy()
	{
		return why;
	}

	public List<Supply> getMaterials()
	{
		return materials;
	}
}
