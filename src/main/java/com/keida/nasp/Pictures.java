package com.keida.nasp;

import com.keida.nasp.core.Option;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.sailing.Method;
import java.util.Map;
import net.runelite.api.gameval.ItemID;

/** Which item's picture stands for what. Saplings all look the same, so trees go by their logs or fruit. */
final class Pictures
{
	private static final Map<String, Integer> CROPS = Map.ofEntries(
		Map.entry("OAK", ItemID.OAK_LOGS),
		Map.entry("WILLOW", ItemID.WILLOW_LOGS),
		Map.entry("MAPLE", ItemID.MAPLE_LOGS),
		Map.entry("YEW", ItemID.YEW_LOGS),
		Map.entry("MAGIC", ItemID.MAGIC_LOGS),
		Map.entry("APPLE", ItemID.COOKING_APPLE),
		Map.entry("BANANA", ItemID.BANANA),
		Map.entry("ORANGE", ItemID.ORANGE),
		Map.entry("CURRY", ItemID.CURRY_LEAF),
		Map.entry("PINEAPPLE", ItemID.PINEAPPLE),
		Map.entry("PAPAYA", ItemID.PAPAYA),
		Map.entry("PALM", ItemID.COCONUT),
		Map.entry("DRAGONFRUIT", ItemID.DRAGONFRUIT),
		Map.entry("TEAK", ItemID.TEAK_LOGS),
		Map.entry("MAHOGANY", ItemID.MAHOGANY_LOGS),
		Map.entry("CAMPHOR", ItemID.CAMPHOR_LOGS),
		Map.entry("IRONWOOD", ItemID.IRONWOOD_LOGS),
		Map.entry("ROSEWOOD", ItemID.ROSEWOOD_LOGS),
		Map.entry("CALQUAT", ItemID.CALQUAT_FRUIT),
		Map.entry("REDWOOD", ItemID.REDWOOD_LOGS));

	private static final Map<String, Integer> KINDS = Map.of(
		FarmingPack.TREE, ItemID.OAK_LOGS,
		FarmingPack.FRUIT, ItemID.COOKING_APPLE,
		FarmingPack.HARDWOOD, ItemID.TEAK_LOGS,
		CropPack.CONTRACT, ItemID.SEED_BOX);

	private Pictures()
	{
	}

	/** @param crop what's there or will be, or null to go by the kind of patch */
	static int of(String kind, Option crop)
	{
		return crop == null ? KINDS.getOrDefault(kind, ItemID.SPADE) : CROPS.getOrDefault(crop.getKey(), crop.getPlant().getItemId());
	}

	static int of(Method method)
	{
		return method == Method.CHARTING ? ItemID.SAILING_CHARTING_SPYGLASS
			: method == Method.COURIERS ? ItemID.SAILING_CHARTING_DRINK_CRATE_PLATINUM_RUM
			: method == Method.TRAWLING ? ItemID.RAW_GIANT_KRILL
			: method == Method.BOUNTIES ? ItemID.SAILING_SKILLGUIDE_BRONZE_CANNON
			: method == Method.SALVAGING ? ItemID.SAILING_LARGE_SHIPWRECK_SALVAGE
			: ItemID.SAILING_BT_TEMPOR_TANTRUM_RUM_SUPPLIES;
	}
}
