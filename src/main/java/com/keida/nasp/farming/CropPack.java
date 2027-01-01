package com.keida.nasp.farming;

import com.keida.nasp.core.Need;
import com.keida.nasp.core.Option;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.api.Quest;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarbitID;

/**
 * Crops that join a tree run when the player wants them: herbs, and whatever the Farming Guild asks for.
 * Levels are from the OSRS Wiki (read 26 December 2026), patches and growth times from RuneLite. They stay out of
 * the road to the goal, which is trees.
 */
public final class CropPack
{
	public static final String HERB = "HERB";
	public static final String ALLOTMENT = "ALLOTMENT";
	public static final String FLOWER = "FLOWER";
	public static final String BUSH = "BUSH";
	public static final String CACTUS = "CACTUS";
	/** Not a patch: whoever hands out the contracts. */
	public static final String CONTRACT = "CONTRACT";

	/** Level for the first contract. */
	public static final int CONTRACT_LEVEL = 45;
	/** What a composted herb patch gives on average, close enough to compare herbs with. */
	static final int HERBS_PER_PATCH = 8;
	private static final int GUILD = 4922;
	/** More than enough for whatever Amelia sells for a contract. */
	public static final int SEED_MONEY = 30;
	/** What she always has in stock, and nobody needs to go to the Grand Exchange for. */
	private static final Set<Integer> AMELIA_SELLS = Set.of(ItemID.POTATO_SEED, ItemID.ONION_SEED, ItemID.CABBAGE_SEED, ItemID.MARIGOLD_SEED, ItemID.ROSEMARY_SEED);

	public static final Slot JANE = new Slot("guildmaster.jane", "Guildmaster Jane", CONTRACT, CONTRACT_LEVEL, 1247, 3727);
	/** She looks different depending on quests. */
	public static final List<Integer> JANE_IDS = List.of(NpcID.FARMING_GUILD_MASTER, NpcID.FARMING_GUILD_MASTER_1OP, NpcID.FARMING_GUILD_MASTER_2OP);

	/** Best first. */
	public static final List<Integer> COMPOST = List.of(ItemID.BOTTOMLESS_COMPOST_BUCKET_FILLED, ItemID.BUCKET_ULTRACOMPOST,
		ItemID.BUCKET_SUPERCOMPOST, ItemID.BUCKET_COMPOST);

	/** Best first, and open before closed. */
	private static final List<Integer> HERB_SACKS = List.of(ItemID.SLAYER_HERB_SACK_SILK_OPEN, ItemID.SLAYER_HERB_SACK_SILK, ItemID.SLAYER_HERB_SACK_OPEN,
		ItemID.SLAYER_HERB_SACK);

	/** What a contract is saved as in Time Tracking, the item the crop gives, by option key. */
	private static final Map<Integer, String> PRODUCE = new HashMap<>();
	private static final Map<String, Integer> PRODUCE_OF = new HashMap<>();

	private static final List<Option> OPTIONS = Collections.unmodifiableList(Arrays.asList(
		herb("GUAM", "Guam", 9, 11, 12.5, ItemID.GUAM_SEED, ItemID.GUAM_LEAF),
		herb("MARRENTILL", "Marrentill", 14, 13.5, 15, ItemID.MARRENTILL_SEED, ItemID.MARENTILL),
		herb("TARROMIN", "Tarromin", 19, 16, 18, ItemID.TARROMIN_SEED, ItemID.TARROMIN),
		herb("HARRALANDER", "Harralander", 26, 21.5, 24, ItemID.HARRALANDER_SEED, ItemID.HARRALANDER),
		herb("RANARR", "Ranarr", 32, 27, 30.5, ItemID.RANARR_SEED, ItemID.RANARR_WEED),
		herb("TOADFLAX", "Toadflax", 38, 34, 38.5, ItemID.TOADFLAX_SEED, ItemID.TOADFLAX),
		herb("IRIT", "Irit", 44, 43, 48.5, ItemID.IRIT_SEED, ItemID.IRIT_LEAF),
		herb("AVANTOE", "Avantoe", 50, 54.5, 61.5, ItemID.AVANTOE_SEED, ItemID.AVANTOE),
		herb("KWUARM", "Kwuarm", 56, 69, 78, ItemID.KWUARM_SEED, ItemID.KWUARM),
		herb("SNAPDRAGON", "Snapdragon", 62, 87.5, 98.5, ItemID.SNAPDRAGON_SEED, ItemID.SNAPDRAGON),
		herb("HUASCA", "Huasca", 65, 86.5, 110, ItemID.HUASCA_SEED, ItemID.HUASCA),
		herb("CADANTINE", "Cadantine", 67, 106.5, 120, ItemID.CADANTINE_SEED, ItemID.CADANTINE),
		herb("LANTADYME", "Lantadyme", 73, 134.5, 151.5, ItemID.LANTADYME_SEED, ItemID.LANTADYME),
		herb("DWARF_WEED", "Dwarf weed", 79, 170.5, 192, ItemID.DWARF_WEED_SEED, ItemID.DWARF_WEED),
		herb("TORSTOL", "Torstol", 85, 199.5, 224.5, ItemID.TORSTOL_SEED, ItemID.TORSTOL),

		crop("POTATO", "Potato", ALLOTMENT, 40, 3, ItemID.POTATO_SEED, ItemID.POTATO),
		crop("ONION", "Onion", ALLOTMENT, 40, 3, ItemID.ONION_SEED, ItemID.ONION),
		crop("CABBAGE", "Cabbage", ALLOTMENT, 40, 3, ItemID.CABBAGE_SEED, ItemID.CABBAGE),
		crop("TOMATO", "Tomato", ALLOTMENT, 40, 3, ItemID.TOMATO_SEED, ItemID.TOMATO),
		crop("SWEETCORN", "Sweetcorn", ALLOTMENT, 60, 3, ItemID.SWEETCORN_SEED, ItemID.SWEETCORN),
		crop("STRAWBERRY", "Strawberry", ALLOTMENT, 60, 3, ItemID.STRAWBERRY_SEED, ItemID.STRAWBERRY),
		crop("WATERMELON", "Watermelon", ALLOTMENT, 80, 3, ItemID.WATERMELON_SEED, ItemID.WATERMELON),
		crop("SNAPE_GRASS", "Snape grass", ALLOTMENT, 70, 3, ItemID.SNAPE_GRASS_SEED, ItemID.SNAPE_GRASS),
		crop("MARIGOLD", "Marigold", FLOWER, 20, 1, ItemID.MARIGOLD_SEED, ItemID.MARIGOLD),
		crop("ROSEMARY", "Rosemary", FLOWER, 20, 1, ItemID.ROSEMARY_SEED, ItemID.ROSEMARY),
		crop("NASTURTIUM", "Nasturtium", FLOWER, 20, 1, ItemID.NASTURTIUM_SEED, ItemID.NASTURTIUM),
		crop("WOAD", "Woad", FLOWER, 20, 1, ItemID.WOAD_SEED, ItemID.WOADLEAF),
		crop("LIMPWURT", "Limpwurt", FLOWER, 20, 1, ItemID.LIMPWURT_SEED, ItemID.LIMPWURT_ROOT),
		crop("WHITE_LILY", "White lily", FLOWER, 20, 1, ItemID.WHITE_LILY_SEED, ItemID.WHITELILLY),
		crop("REDBERRIES", "Redberry", BUSH, 100, 1, ItemID.REDBERRY_BUSH_SEED, ItemID.REDBERRIES),
		crop("CADAVABERRIES", "Cadavaberry", BUSH, 120, 1, ItemID.CADAVABERRY_BUSH_SEED, ItemID.CADAVABERRIES),
		crop("DWELLBERRIES", "Dwellberry", BUSH, 140, 1, ItemID.DWELLBERRY_BUSH_SEED, ItemID.DWELLBERRIES),
		crop("JANGERBERRIES", "Jangerberry", BUSH, 160, 1, ItemID.JANGERBERRY_BUSH_SEED, ItemID.JANGERBERRIES),
		crop("WHITEBERRIES", "Whiteberry", BUSH, 160, 1, ItemID.WHITEBERRY_BUSH_SEED, ItemID.WHITE_BERRIES),
		crop("POISON_IVY", "Poison ivy", BUSH, 160, 1, ItemID.POISONIVY_BUSH_SEED, ItemID.POISONIVY_BERRIES),
		crop("CACTUS", "Cactus", CACTUS, 560, 1, ItemID.CACTUS_SEED, ItemID.CACTUS_SPINE),
		crop("POTATO_CACTUS", "Potato cactus", CACTUS, 70, 1, ItemID.POTATO_CACTUS_SEED, ItemID.CACTUS_POTATO)
	));

	static
	{
		tree(ItemID.OAK_LOGS, "OAK");
		tree(ItemID.WILLOW_LOGS, "WILLOW");
		tree(ItemID.MAPLE_LOGS, "MAPLE");
		tree(ItemID.YEW_LOGS, "YEW");
		tree(ItemID.MAGIC_LOGS, "MAGIC");
		tree(ItemID.COOKING_APPLE, "APPLE");
		tree(ItemID.BANANA, "BANANA");
		tree(ItemID.ORANGE, "ORANGE");
		tree(ItemID.CURRY_LEAF, "CURRY");
		tree(ItemID.PINEAPPLE, "PINEAPPLE");
		tree(ItemID.PAPAYA, "PAPAYA");
		tree(ItemID.COCONUT, "PALM");
		tree(ItemID.DRAGONFRUIT, "DRAGONFRUIT");
		tree(ItemID.BATTLESTAFF, "CELASTRUS");
		tree(ItemID.REDWOOD_LOGS, "REDWOOD");
	}

	private static final Slot GUILD_HERBS = herbs("Farming Guild", 65, GUILD, VarbitID.FARMING_TRANSMIT_E, 1237, 3726);
	/** Needs the elite Morytania diary, which only the game can tell. */
	public static final Slot HARMONY = herbs("Harmony Island", 1, 15148, VarbitID.FARMING_TRANSMIT_B, 3788, 2837);

	private static final List<Slot> HERB_PATCHES = List.of(
		GUILD_HERBS,
		herbs("Ardougne", 1, 10548, VarbitID.FARMING_TRANSMIT_D, 2669, 3374),
		herbs("Catherby", 1, 11062, VarbitID.FARMING_TRANSMIT_D, 2812, 3463),
		herbs("Falador farm", 1, 12083, VarbitID.FARMING_TRANSMIT_D, 3057, 3311),
		herbs("Hosidius", 1, 6967, VarbitID.FARMING_TRANSMIT_D, 1737, 3550),
		herbs("Morytania", 1, 14391, VarbitID.FARMING_TRANSMIT_D, 3604, 3529, Need.quest(Quest.PRIEST_IN_PERIL)),
		herbs("Civitas illa Fortis", 1, 6192, VarbitID.FARMING_TRANSMIT_D, 1582, 3093, Need.quest(Quest.CHILDREN_OF_THE_SUN)),
		herbs("Troll Stronghold", 1, 11321, VarbitID.FARMING_TRANSMIT_A, 2825, 3694, Need.quest(Quest.MY_ARMS_BIG_ADVENTURE)),
		herbs("Weiss", 1, 11325, VarbitID.FARMING_TRANSMIT_A, 2847, 3934, Need.quest(Quest.MAKING_FRIENDS_WITH_MY_ARM)),
		HARMONY);

	/** Patches in the guild that only matter for a contract. */
	private static final List<Slot> CONTRACT_PATCHES = List.of(
		GUILD_HERBS,
		guild(ALLOTMENT, VarbitID.FARMING_TRANSMIT_C, 1269, 3730),
		guild(ALLOTMENT, VarbitID.FARMING_TRANSMIT_D, 1269, 3730),
		guild(FLOWER, VarbitID.FARMING_TRANSMIT_H, 1259, 3729),
		guild(BUSH, VarbitID.FARMING_TRANSMIT_B, 1259, 3729),
		guild(CACTUS, VarbitID.FARMING_TRANSMIT_F, 1264, 3745));

	private CropPack()
	{
	}

	public static List<Option> options()
	{
		return OPTIONS;
	}

	public static List<Slot> herbPatches()
	{
		return HERB_PATCHES;
	}

	public static List<Slot> contractPatches()
	{
		return CONTRACT_PATCHES;
	}

	/** Every patch here once. The guild's herb patch is good for both. */
	public static Set<Slot> slots()
	{
		Set<Slot> slots = new HashSet<>(HERB_PATCHES);
		slots.addAll(CONTRACT_PATCHES);
		return slots;
	}

	/** The herb sack to bring, the one that's carried already if there is one, or -1 without any. */
	public static int herbSack(Map<Integer, Integer> carried, Map<Integer, Integer> owned)
	{
		return Stream.of(carried, owned).flatMap(from -> HERB_SACKS.stream().filter(from::containsKey)).findFirst().orElse(-1);
	}

	/** Herbs only go into an open one by themselves. */
	public static boolean isOpenSack(int sack)
	{
		return sack == ItemID.SLAYER_HERB_SACK_OPEN || sack == ItemID.SLAYER_HERB_SACK_SILK_OPEN;
	}

	/** Crops a gardener can't be paid for, or isn't worth paying for. Compost keeps most of them alive. */
	public static boolean isComposted(String kind)
	{
		return kind.equals(HERB) || kind.equals(ALLOTMENT) || kind.equals(FLOWER) || kind.equals(BUSH) || kind.equals(CACTUS);
	}

	/** Whether an item is what the guild's patches give, apart from herbs. */
	public static boolean isPickedCrop(int item)
	{
		return OPTIONS.stream().anyMatch(o -> !o.getKind().equals(HERB) && PRODUCE_OF.get(o.getKey()) == item);
	}

	/** Everything that comes out of these patches. */
	public static Set<Integer> produce()
	{
		return new HashSet<>(PRODUCE_OF.values());
	}

	/** What one patch of the best herb makes after its seed. */
	public static long herbProfit(int level, Map<Integer, Long> prices)
	{
		Option herb = bestHerb(level, prices, o -> true);
		return herb == null ? 0 : HERBS_PER_PATCH * prices.getOrDefault(PRODUCE_OF.get(herb.getKey()), 0L) - prices.getOrDefault(herb.getPlant().getItemId(), 0L);
	}

	/** Whether a grown crop is picked straight away. Trees, bushes and cacti have their health checked first. */
	public static boolean isPicked(String kind)
	{
		return kind.equals(HERB) || kind.equals(ALLOTMENT) || kind.equals(FLOWER);
	}

	/**
	 * The herb that makes the most, or gives the most XP when prices don't say.
	 *
	 * @param usable leaves out herbs the player can't get seeds for
	 */
	public static Option bestHerb(int level, Map<Integer, Long> prices, Predicate<Option> usable)
	{
		Option best = null;
		long most = 0;
		for (Option herb : OPTIONS)
		{
			if (!herb.getKind().equals(HERB) || herb.getLevel() > level || !usable.test(herb))
			{
				continue;
			}
			long profit = HERBS_PER_PATCH * prices.getOrDefault(PRODUCE_OF.get(herb.getKey()), 0L)
				- prices.getOrDefault(herb.getPlant().getItemId(), 0L);
			if (best == null || profit >= most)
			{
				best = herb;
				most = profit;
			}
		}
		return best;
	}

	/** The key of the crop a contract asks for, from what Time Tracking saved, or null if there's no contract. */
	public static String contractKey(String saved)
	{
		return saved == null || !saved.matches("\\d{1,9}") ? null : PRODUCE.get(Integer.parseInt(saved));
	}

	/** Whether the seed shop in the guild sells what this needs. */
	public static boolean isSoldInGuild(Option crop)
	{
		return AMELIA_SELLS.contains(crop.getPlant().getItemId());
	}

	/** The same crop, but with coins to bring in place of seeds if those can be bought in the guild and the player has none. */
	public static Option orCoins(Option crop, Map<Integer, Integer> owned)
	{
		Supply seeds = crop.getPlant();
		return !isSoldInGuild(crop) || owned.getOrDefault(seeds.getItemId(), 0) >= seeds.getQuantity() || owned.getOrDefault(ItemID.COINS, 0) < SEED_MONEY ? crop
			: new Option(crop.getKey(), crop.getName(), crop.getKind(), crop.getLevel(), crop.getXp(), crop.getMinutes(), Supply.stacking(ItemID.COINS, "Coins", SEED_MONEY), ItemID.COINS, null);
	}

	/** The herb this gives, or null if it isn't one. */
	public static Integer produceOf(Option crop)
	{
		return crop.getKind().equals(HERB) ? PRODUCE_OF.get(crop.getKey()) : null;
	}

	/** Seeds to buy and herbs to price. */
	public static Set<Integer> items()
	{
		Set<Integer> items = OPTIONS.stream().map(o -> o.getPlant().getItemId()).collect(Collectors.toSet());
		OPTIONS.stream().filter(o -> o.getKind().equals(HERB)).forEach(o -> items.add(PRODUCE_OF.get(o.getKey())));
		items.addAll(COMPOST);
		items.addAll(HERB_SACKS);
		return items;
	}

	public static Set<Quest> quests()
	{
		return HERB_PATCHES.stream().flatMap(s -> s.getNeeds().stream()).map(Need::getQuest).collect(Collectors.toSet());
	}

	private static Option herb(String key, String name, int level, double plantXp, double pickXp, int seed, int herb)
	{
		remember(key, herb);
		return new Option(key, name, HERB, level, plantXp + pickXp * HERBS_PER_PATCH, 80, Supply.stacking(seed, name + " seed", 1), seed, null);
	}

	/** Level and XP don't matter: a contract is only given for something the player can grow. */
	private static Option crop(String key, String name, String kind, int minutes, int seeds, int seed, int produce)
	{
		remember(key, produce);
		return new Option(key, name, kind, 1, 0, minutes, Supply.stacking(seed, name + " seed", seeds), seed, null);
	}

	private static void tree(int produce, String key)
	{
		remember(key, produce);
	}

	private static void remember(String key, int produce)
	{
		PRODUCE.put(produce, key);
		PRODUCE_OF.put(key, produce);
	}

	private static Slot herbs(String place, int level, int region, int varbit, int x, int y, Need... needs)
	{
		return new Slot(region + "." + varbit, place, HERB, level, x, y, needs);
	}

	private static Slot guild(String kind, int varbit, int x, int y)
	{
		return new Slot(GUILD + "." + varbit, "Farming Guild", kind, CONTRACT_LEVEL, x, y);
	}
}
