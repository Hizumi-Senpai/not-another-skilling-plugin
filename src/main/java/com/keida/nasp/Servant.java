package com.keida.nasp;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.util.Text;

/** Whoever works in the player's house. What they cost and what they say is from the OSRS Wiki. */
enum Servant
{
	RICK("Rick", 20, 500), MAID("Maid", 25, 1_000), COOK("Cook", 30, 3_000), BUTLER("Butler", 40, 5_000), DEMON("Demon butler", 50, 10_000);

	/** What can be fetched, and what it's called when asking for it. */
	private static final Map<Integer, String> PLANKS = Map.of(ItemID.WOODPLANK, "wooden planks", ItemID.PLANK_OAK, "oak planks", ItemID.PLANK_TEAK, "teak planks", ItemID.PLANK_MAHOGANY, "mahogany planks");

	private final String label;
	private final int level;
	/** To hire them, and again after every eight trips. */
	private final int pay;

	Servant(String label, int level, int pay)
	{
		this.label = label;
		this.level = level;
		this.pay = pay;
	}

	String getLabel()
	{
		return label;
	}

	int getLevel()
	{
		return level;
	}

	int getPay()
	{
		return pay;
	}

	/** The best one who's worth having at a level or soon after: the ones before the butler are slower than walking. */
	static Servant bestFor(int level)
	{
		return level >= DEMON.level ? DEMON : BUTLER;
	}

	/** Whoever is in sight, or null. */
	static NPC find(Client client)
	{
		Set<String> names = Arrays.stream(values()).map(s -> s.label).collect(Collectors.toSet());
		return Scenery.findNamed(client, client.getLocalPlayer().getWorldLocation(), n -> names.contains(n) || n.equalsIgnoreCase(DEMON.label));
	}

	static boolean isFetching(int item)
	{
		return PLANKS.containsKey(item);
	}

	static String nameOf(int item)
	{
		return PLANKS.get(item);
	}

	/** Which option to pick to have something brought from the bank, or to pay them for it. */
	static Set<Integer> answer(List<String> options, int item)
	{
		List<String> texts = options.stream().map(o -> Text.removeTags(o).toLowerCase(Locale.ENGLISH)).collect(Collectors.toList());
		return Stream.of(nameOf(item), "bring something from the bank", "go to the bank", "okay, here's").filter(Objects::nonNull)
			.map(w -> IntStream.range(0, texts.size()).filter(i -> texts.get(i).contains(w)).boxed().findFirst().orElse(-1)).filter(i -> i >= 0).limit(1).collect(Collectors.toSet());
	}
}
