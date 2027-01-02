package com.keida.nasp.farming;

import com.keida.nasp.core.Need;
import com.keida.nasp.core.Option;
import com.keida.nasp.core.PackWrapper;
import com.keida.nasp.core.SkillPack;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.core.Unlock;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarbitID;

/**
 * Tree Farming. Levels, XP, growth times, payments and requirements are from the OSRS Wiki
 * (read 26 December 2026). Regions, varbits, gardeners and patch tiles are from RuneLite.
 */
public final class FarmingPack implements SkillPack
{
	public static final String TREE = "TREE";
	/** The tree with roots worth digging up, by its key, and the level for planting one or cutting one down. */
	public static final String MAGIC = "MAGIC";
	public static final int MAGIC_LEVEL = 75;
	public static final String FRUIT = "FRUIT_TREE";
	public static final String HARDWOOD = "HARDWOOD";
	public static final String CALQUAT = "CALQUAT";
	public static final String CELASTRUS = "CELASTRUS";
	public static final String REDWOOD = "REDWOOD";

	/** Who looks after each patch, by slot key. */
	private static final Set<String> PRUNED = Set.of(TREE, FRUIT, CALQUAT, CropPack.BUSH);
	private static final Map<String, Integer> GARDENERS = new HashMap<>();

	private static final List<Option> OPTIONS = Collections.unmodifiableList(Arrays.asList(
		tree("OAK", "Oak", TREE, 15, 481.3, 160, ItemID.PLANTPOT_OAK_SAPLING, ItemID.ACORN, ItemID.BASKET_TOMATO_5, "Tomatoes(5)", 1),
		tree("WILLOW", "Willow", TREE, 30, 1481.5, 240, ItemID.PLANTPOT_WILLOW_SAPLING, ItemID.WILLOW_SEED, ItemID.BASKET_APPLE_5, "Apples(5)", 1),
		tree("MAPLE", "Maple", TREE, 45, 3448.4, 320, ItemID.PLANTPOT_MAPLE_SAPLING, ItemID.MAPLE_SEED, ItemID.BASKET_ORANGE_5, "Oranges(5)", 1),
		tree("YEW", "Yew", TREE, 60, 7150.9, 400, ItemID.PLANTPOT_YEW_SAPLING, ItemID.YEW_SEED, ItemID.CACTUS_SPINE, "Cactus spine", 10),
		tree("MAGIC", "Magic", TREE, 75, 13913.8, 480, ItemID.PLANTPOT_MAGIC_TREE_SAPLING, ItemID.MAGIC_TREE_SEED, ItemID.COCONUT, "Coconut", 25),

		tree("APPLE", "Apple", FRUIT, 27, 1272.5, 960, ItemID.PLANTPOT_APPLE_SAPLING, ItemID.APPLE_TREE_SEED, ItemID.SWEETCORN, "Sweetcorn", 9),
		tree("BANANA", "Banana", FRUIT, 33, 1841.5, 960, ItemID.PLANTPOT_BANANA_SAPLING, ItemID.BANANA_TREE_SEED, ItemID.BASKET_APPLE_5, "Apples(5)", 4),
		tree("ORANGE", "Orange", FRUIT, 39, 2586.7, 960, ItemID.PLANTPOT_ORANGE_SAPLING, ItemID.ORANGE_TREE_SEED, ItemID.BASKET_STRAWBERRY_5, "Strawberries(5)", 3),
		tree("CURRY", "Curry", FRUIT, 42, 3036.9, 960, ItemID.PLANTPOT_CURRY_SAPLING, ItemID.CURRY_TREE_SEED, ItemID.BASKET_BANANA_5, "Bananas(5)", 5),
		tree("PINEAPPLE", "Pineapple", FRUIT, 51, 4791.7, 960, ItemID.PLANTPOT_PINEAPPLE_SAPLING, ItemID.PINEAPPLE_TREE_SEED, ItemID.WATERMELON, "Watermelon", 10),
		tree("PAPAYA", "Papaya", FRUIT, 57, 6380.4, 960, ItemID.PLANTPOT_PAPAYA_SAPLING, ItemID.PAPAYA_TREE_SEED, ItemID.PINEAPPLE, "Pineapple", 10),
		tree("PALM", "Palm", FRUIT, 68, 10509.6, 960, ItemID.PLANTPOT_PALM_SAPLING, ItemID.PALM_TREE_SEED, ItemID.PAPAYA, "Papaya fruit", 15),
		tree("DRAGONFRUIT", "Dragonfruit", FRUIT, 81, 17895, 960, ItemID.PLANTPOT_DRAGONFRUIT_SAPLING, ItemID.DRAGONFRUIT_TREE_SEED, ItemID.COCONUT, "Coconut", 15),

		tree("TEAK", "Teak", HARDWOOD, 35, 7325, 4480, ItemID.PLANTPOT_TEAK_SAPLING, ItemID.TEAK_SEED, ItemID.LIMPWURT_ROOT, "Limpwurt root", 15),
		tree("MAHOGANY", "Mahogany", HARDWOOD, 55, 15783, 5120, ItemID.PLANTPOT_MAHOGANY_SAPLING, ItemID.MAHOGANY_SEED, ItemID.YANILLIAN_HOPS, "Yanillian hops", 25),
		tree("CAMPHOR", "Camphor", HARDWOOD, 66, 17928, 5120, ItemID.PLANTPOT_CAMPHOR_SAPLING, ItemID.CAMPHOR_SEED, ItemID.WHITE_BERRIES, "White berries", 10),
		tree("IRONWOOD", "Ironwood", HARDWOOD, 80, 20525, 5120, ItemID.PLANTPOT_IRONWOOD_SAPLING, ItemID.IRONWOOD_SEED, ItemID.CURRY_LEAF, "Curry leaf", 10),
		tree("ROSEWOOD", "Rosewood", HARDWOOD, 92, 23352, 5760, ItemID.PLANTPOT_ROSEWOOD_SAPLING, ItemID.ROSEWOOD_SEED, ItemID.DRAGONFRUIT, "Dragonfruit", 8),

		tree("CALQUAT", "Calquat", CALQUAT, 72, 12225.5, 1280, ItemID.PLANTPOT_CALQUAT_SAPLING, ItemID.CALQUAT_TREE_SEED, ItemID.POISONIVY_BERRIES, "Poison ivy berries", 8),
		tree("CELASTRUS", "Celastrus", CELASTRUS, 85, 14334, 800, ItemID.PLANTPOT_CELASTRUS_TREE_SAPLING, ItemID.CELASTRUS_TREE_SEED, ItemID.CACTUS_POTATO, "Potato cactus", 8),
		tree("REDWOOD", "Redwood", REDWOOD, 90, 22680, 6400, ItemID.PLANTPOT_REDWOOD_TREE_SAPLING, ItemID.REDWOOD_TREE_SEED, ItemID.DRAGONFRUIT, "Dragonfruit", 6)
	));

	private static final Need SUN = Need.quest(Quest.CHILDREN_OF_THE_SUN);
	private static final Need VOYAGE = Need.quest(Quest.BONE_VOYAGE);

	/** Each with the tile that the line on the ground goes to. At a tree that is right beside the patch, on the side players come from. */
	private static final List<Slot> SLOTS = Collections.unmodifiableList(Arrays.asList(
		patch("Farming Guild", NpcID.FARMING_GARDENER_FARMGUILD_T2, TREE, 65, 4922, VarbitID.FARMING_TRANSMIT_G, 1234, 3736),
		patch("Varrock", NpcID.FARMING_GARDENER_TREE_3_02, TREE, 1, 12854, VarbitID.FARMING_TRANSMIT_A, 3226, 3457),
		patch("Lumbridge", NpcID.FARMING_GARDENER_TREE_4, TREE, 1, 12594, VarbitID.FARMING_TRANSMIT_A, 3194, 3229),
		patch("Falador", NpcID.FARMING_GARDENER_TREE_2, TREE, 1, 11828, VarbitID.FARMING_TRANSMIT_A, 3002, 3372),
		patch("Taverley", NpcID.FARMING_GARDENER_TREE_1, TREE, 1, 11573, VarbitID.FARMING_TRANSMIT_A, 2935, 3440),
		patch("Gnome Stronghold", NpcID.FARMING_GARDENER_TREE_GNOME, TREE, 1, 9781, VarbitID.FARMING_TRANSMIT_A, 2437, 3417),
		patch("Nemus Retreat", NpcID.FARMING_GARDENER_TREE_7, TREE, 1, 5427, VarbitID.FARMING_TRANSMIT_A, 1365, 3319, SUN),

		patch("Farming Guild", NpcID.FARMING_GARDENER_FARMGUILD_T3, FRUIT, 85, 4922, VarbitID.FARMING_TRANSMIT_K, 1242, 3755),
		patch("Gnome Stronghold", NpcID.FARMING_GARDENER_FRUIT_1, FRUIT, 1, 9781, VarbitID.FARMING_TRANSMIT_B, 2472, 3445),
		patch("Tree Gnome Village", NpcID.FARMING_GARDENER_FRUIT_2, FRUIT, 1, 9777, VarbitID.FARMING_TRANSMIT_A, 2490, 3181),
		patch("Catherby", NpcID.FARMING_GARDENER_FRUIT_4, FRUIT, 1, 11317, VarbitID.FARMING_TRANSMIT_A, 2858, 3432),
		patch("Brimhaven", NpcID.GARTH, FRUIT, 1, 11058, VarbitID.FARMING_TRANSMIT_A, 2766, 3212),
		patch("Lletya", NpcID.FARMING_GARDENER_FRUIT_TREE_5, FRUIT, 1, 9265, VarbitID.FARMING_TRANSMIT_A, 2342, 3161, Need.started(Quest.MOURNINGS_END_PART_I)),
		patch("Kastori", NpcID.FARMING_GARDENER_FRUIT_7, FRUIT, 1, 5423, VarbitID.FARMING_TRANSMIT_B, 1347, 3058, SUN),

		patch("Fossil Island east", NpcID.FOSSIL_SQUIRREL_GARDENER1, HARDWOOD, 1, 14651, VarbitID.FARMING_TRANSMIT_A, 3707, 3838, VOYAGE),
		patch("Fossil Island middle", NpcID.FOSSIL_SQUIRREL_GARDENER2, HARDWOOD, 1, 14651, VarbitID.FARMING_TRANSMIT_B, 3707, 3838, VOYAGE),
		patch("Fossil Island west", NpcID.FOSSIL_SQUIRREL_GARDENER3, HARDWOOD, 1, 14651, VarbitID.FARMING_TRANSMIT_C, 3707, 3838, VOYAGE),
		patch("Locus Oasis", NpcID.FROG_QUEST_MARCELLUS, HARDWOOD, 1, 6702, VarbitID.FARMING_TRANSMIT_A, 1683, 2971,
			Need.quest(Quest.THE_RIBBITING_TALE_OF_A_LILY_PAD_LABOUR_DISPUTE)),
		patch("Anglers' Retreat", NpcID.FARMING_GARDENER_HARDWOOD_TREE_5, HARDWOOD, 1, 9770, VarbitID.FARMING_TRANSMIT_A, 2472, 2705, Need.level(Skill.SAILING, 51)),

		patch("Tai Bwo Wannai", NpcID.FARMING_GARDENER_CALQUAT, CALQUAT, 1, 11056, VarbitID.FARMING_TRANSMIT_A, 2793, 3099),
		patch("Kastori", NpcID.FARMING_GARDENER_CALQUAT_2, CALQUAT, 1, 5423, VarbitID.FARMING_TRANSMIT_A, 1365, 3032, SUN),
		// The wiki says partway through is enough, but the game only tells us started or finished.
		patch("The Summer Shore", NpcID.FARMING_GARDENER_CALQUAT_3, CALQUAT, 1, 12581, VarbitID.FARMING_TRANSMIT_C, 3125, 2403, Need.quest(Quest.TROUBLED_TORTUGANS)),

		patch("Farming Guild", NpcID.FARMING_GARDENER_FARMGUILD_CELASTRUS, CELASTRUS, 85, 4922, VarbitID.FARMING_TRANSMIT_L, 1242, 3755),
		patch("Farming Guild", NpcID.FARMING_GARDENER_FARMGUILD_REDWOOD, REDWOOD, 90, 4922, VarbitID.FARMING_TRANSMIT_I, 1233, 3754)
	));

	private static final List<Unlock> UNLOCKS = Collections.unmodifiableList(Arrays.asList(
		quest(Quest.RECIPE_FOR_DISASTER__WARTFACE__BENTNOZE, 1, 1000, null),
		quest(Quest.FAIRYTALE_I__GROWING_PAINS, 1, 3500, null),
		quest(Quest.FORGETTABLE_TALE, 17, 5000, null),
		quest(Quest.THE_GARDEN_OF_DEATH, 20, 10000, null),
		quest(Quest.GARDEN_OF_TRANQUILLITY, 25, 5000, null),
		quest(Quest.MY_ARMS_BIG_ADVENTURE, 29, 5000, null),
		quest(Quest.ENLIGHTENED_JOURNEY, 30, 3000, null),
		quest(Quest.RUM_DEAL, 40, 7000, null),
		quest(Quest.GRIM_TALES, 45, 10000, null),
		quest(Quest.A_NEW_LEAF, 45, 10000, null),
		quest(Quest.WHILE_GUTHIX_SLEEPS, 65, 75000, null),
		quest(Quest.SONG_OF_THE_ELVES, 70, 40000, null),
		quest(Quest.BONE_VOYAGE, 1, 0, "3 hardwood patches on Fossil Island"),
		quest(Quest.CHILDREN_OF_THE_SUN, 1, 0, "Tree, fruit tree and calquat patches in Varlamore"),
		new Unlock(Need.started(Quest.MOURNINGS_END_PART_I), 1, 0, "Lletya fruit tree patch"),
		quest(Quest.THE_RIBBITING_TALE_OF_A_LILY_PAD_LABOUR_DISPUTE, 1, 0, "Locus Oasis hardwood patch"),
		quest(Quest.TROUBLED_TORTUGANS, 1, 0, "Summer Shore calquat patch"),
		new Unlock(Need.level(Skill.SAILING, 51), 1, 0, "Anglers' Retreat hardwood patch")
	));

	@Override
	public Skill skill()
	{
		return Skill.FARMING;
	}

	@Override
	public List<Option> options()
	{
		return OPTIONS;
	}

	@Override
	public List<Slot> slots()
	{
		return SLOTS;
	}

	@Override
	public List<Unlock> unlocks()
	{
		return UNLOCKS;
	}

	/** The same patches for who has the elite Falador diary: the tree in the park never gets diseased. */
	public static SkillPack safeInPark(SkillPack pack)
	{
		return new PackWrapper(pack)
		{
			@Override
			public boolean isSafe(Slot slot)
			{
				return isInPark(slot);
			}
		};
	}

	public static boolean isInPark(Slot slot)
	{
		return slot.getKind().equals(TREE) && slot.getPlace().equals("Falador");
	}

	/** The varbit that changes when this patch does. */
	public static int varbit(Slot slot)
	{
		return Integer.parseInt(slot.getKey().substring(slot.getKey().indexOf('.') + 1));
	}

	/** How many roots a magic tree leaves for who digs it up, going by the OSRS Wiki (read 1 January 2027): one more every eight levels. */
	public static int magicRoots(int level)
	{
		return Math.max(1, Math.min(4, 1 + (level - MAGIC_LEVEL) / 8));
	}

	public static boolean bearsFruit(String kind)
	{
		return kind.equals(FRUIT) || kind.equals(CALQUAT);
	}

	/** What the gardener asks to take a grown tree away, or 0 if they don't do that one. */
	public static int cuttingFee(Slot slot)
	{
		return gardener(slot) <= 0 || slot.getKind().equals(CELASTRUS) ? 0 : slot.getKind().equals(REDWOOD) ? 2000 : 200;
	}

	public static int gardener(Slot slot)
	{
		return GARDENERS.getOrDefault(slot.getKey(), -1);
	}

	/** What cures a crop, or null if we don't know. Going by the OSRS Wiki (read 27 December 2026), some trees are pruned and everything else takes plant cure. */
	public static Supply cure(String kind)
	{
		return kind.equals(REDWOOD) ? null : PRUNED.contains(kind) ? new Supply(ItemID.SECATEURS, "Secateurs", 1) : new Supply(ItemID.PLANT_CURE, "Plant cure", 1);
	}

	private static Option tree(String key, String name, String kind, int level, double xp, int minutes,
		int sapling, int seed, int payment, String paymentName, int paymentQuantity)
	{
		return new Option(key, name, kind, level, xp, minutes, new Supply(sapling, name + " sapling", 1), seed,
			new Supply(payment, paymentName, paymentQuantity));
	}

	/** The key is also where RuneLite's Time Tracking saves this patch: region.varbit. */
	private static Slot patch(String place, int gardener, String kind, int level, int region, int varbit, int x, int y, Need... needs)
	{
		String key = region + "." + varbit;
		GARDENERS.put(key, gardener);
		return new Slot(key, place, kind, level, x, y, needs);
	}

	private static Unlock quest(Quest quest, int level, int xp, String opens)
	{
		return new Unlock(Need.quest(quest), level, xp, opens);
	}
}
