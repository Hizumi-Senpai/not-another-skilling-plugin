package com.keida.naspconstruction;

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
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.util.Text;

/** Whoever works in the player's house. What they cost and what they say is from the OSRS Wiki. */
enum Servant
{
	RICK("Rick", 20, 500, 6), MAID("Maid", 25, 1_000, 10), COOK("Cook", 30, 3_000, 16), BUTLER("Butler", 40, 5_000, 20), DEMON("Demon butler", 50, 10_000, 26);

	static final int TRIPS_PER_PAY = 8;

	/** What can be fetched, and what it's called when asking for it. */
	private static final Map<Integer, String> PLANKS = Map.of(ItemID.WOODPLANK, "wooden planks", ItemID.PLANK_OAK, "oak planks", ItemID.PLANK_TEAK, "teak planks", ItemID.PLANK_MAHOGANY, "mahogany planks");

	private final String label;
	private final int level;
	/** To hire them, and again after every eight trips. */
	private final int pay;
	private final int carries;

	Servant(String label, int level, int pay, int carries)
	{
		this.carries = carries;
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

	/** How many things they bring at a time. */
	int getCarries()
	{
		return carries;
	}

	/** Who works for the player now, or null. The game doesn't always say so right after hiring, or which one it is. @param saved who was last seen working for them, or null */
	static Servant hired(Client client, String saved)
	{
		return saved != null ? valueOf(saved) : client.getVarbitValue(VarbitID.POH_SERVANT_TYPE) > 0 ? BUTLER : null;
	}

	/** Who takes this much to be hired, or null. */
	static Servant paid(int coins)
	{
		return Arrays.stream(values()).filter(s -> s.pay == coins).findFirst().orElse(null);
	}

	/** Who's in sight, or null. */
	static Servant seen(Client client)
	{
		NPC npc = find(client);
		return npc == null ? null : Arrays.stream(values()).filter(s -> s.label.equalsIgnoreCase(npc.getName())).findFirst().orElse(null);
	}

	/** This one where they can be hired, or null if they aren't in sight. */
	NPC inGuild(Client client)
	{
		return Scenery.findNamed(client, client.getLocalPlayer().getWorldLocation(), label::equals);
	}

	/** Whoever is in sight, or null. */
	static NPC find(Client client)
	{
		Set<String> names = Arrays.stream(values()).map(s -> s.label).collect(Collectors.toSet());
		return Scenery.findNamed(client, client.getLocalPlayer().getWorldLocation(), n -> names.contains(n) || n.equalsIgnoreCase(DEMON.label));
	}

	/** Whether they won't do anything more until they're paid. @param said what they're saying, or null @param options what there is to answer */
	static boolean isAskingForPay(String said, List<String> options)
	{
		String text = said == null ? "" : Text.removeTags(said.replace("<br>", " ")).toLowerCase(Locale.ENGLISH);
		return Stream.of("do not pay me", "my fee is", "that are due me").anyMatch(text::contains) || options.stream().anyMatch(o -> o.contains("pay you later"));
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
		return Stream.of(nameOf(item) == null ? null : nameOf(item).replaceFirst("s$", ""), "bring something from the bank", "go to the bank", "okay, here's").filter(Objects::nonNull)
			.map(w -> IntStream.range(0, texts.size()).filter(i -> texts.get(i).contains(w)).boxed().findFirst().orElse(-1)).filter(i -> i >= 0).limit(1).collect(Collectors.toSet());
	}
}
