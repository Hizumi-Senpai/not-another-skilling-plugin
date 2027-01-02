package com.keida.naspconstruction;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
	RICK("Rick", 20, 500, 6, 100), MAID("Maid", 25, 1_000, 10, 50), COOK("Cook", 30, 3_000, 16, 28), BUTLER("Butler", 40, 5_000, 20, 20), DEMON("Demon butler", 50, 10_000, 26, 12);

	static final int TRIPS_PER_PAY = 8;
	/** What fits next to a saw, a hammer, a teleport and the coins. */
	private static final int ROOM = 24;
	/** Ticks it takes to talk to them. Someone who's back too soon holds on to what doesn't fit and has to be asked for it. */
	private static final int TALK = 5;
	/** What's kept in place of a name once the player has let theirs go. */
	static final String NOBODY = "NOBODY";
	/** How many of something the last task was for. */
	private static final Pattern TASK = Pattern.compile("(\\d{1,3}) x ");
	/** Who to see about that. */
	private static final String CHIEF = "Chief servant";

	/** What can be fetched, and what it's called when asking for it. */
	private static final Map<Integer, String> PLANKS = Map.of(ItemID.WOODPLANK, "wooden planks", ItemID.PLANK_OAK, "oak planks", ItemID.PLANK_TEAK, "teak planks", ItemID.PLANK_MAHOGANY, "mahogany planks");

	private final String label;
	private final int level;
	/** To hire them, and again after every eight trips. */
	private final int pay;
	private final int carries;
	/** Ticks until they're back. */
	private final int trip;

	Servant(String label, int level, int pay, int carries, int trip)
	{
		this.trip = trip;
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

	/** How many things to ask them for at a time. */
	int getCarries()
	{
		return Math.min(carries, ROOM);
	}

	int getTrip()
	{
		return trip;
	}

	/**
	 * How many to still have the planks for when sending them off, so that there's hardly any waiting. Having to talk again is fine if the wait
	 * would take longer than that.
	 *
	 * @param pace how many ticks the player takes to build one and take it out
	 */
	int getSpare(double pace)
	{
		return Math.max(1, (int) Math.ceil((trip - TALK) / pace));
	}

	/** Who works for the player now, or null. The game doesn't always say so right after hiring, or which one it is. @param saved who was last seen working for them, or null */
	static Servant hired(Client client, String saved)
	{
		return NOBODY.equals(saved) ? null : saved != null ? valueOf(saved) : client.getVarbitValue(VarbitID.POH_SERVANT_TYPE) > 0 ? BUTLER : null;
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
		return Scenery.findNamed(client, client.getLocalPlayer().getWorldLocation(), label::equalsIgnoreCase);
	}

	/** Who lets the player's servant go, or null if they aren't in sight. There can only be one servant at a time. */
	static NPC findChief(Client client)
	{
		return Scenery.findNamed(client, client.getLocalPlayer().getWorldLocation(), CHIEF::equalsIgnoreCase);
	}

	static boolean isLetGo(String said)
	{
		return plain(said).contains("no longer have a servant");
	}

	private static String plain(String said)
	{
		return said == null ? "" : Text.removeTags(said.replace("<br>", " ")).toLowerCase(Locale.ENGLISH);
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
		return Stream.of("do not pay me", "my fee is", "that are due me").anyMatch(plain(said)::contains) || options.stream().anyMatch(o -> o.contains("pay you later"));
	}

	static boolean isFetching(int item)
	{
		return PLANKS.containsKey(item);
	}

	static String nameOf(int item)
	{
		return PLANKS.get(item);
	}

	/**
	 * Which option to pick to have something brought from the bank, or to pay them for it.
	 *
	 * @param amount how many to ask for. Doing the last task again is no good if that was for fewer, or for something else.
	 */
	static Set<Integer> answer(List<String> options, int item, int amount)
	{
		List<String> texts = options.stream().map(o -> Text.removeTags(o).toLowerCase(Locale.ENGLISH)).collect(Collectors.toList());
		return Stream.of(nameOf(item) == null ? null : nameOf(item).replaceFirst("s$", ""), "bring something from the bank", "go to the bank", "okay, here's", "something else").filter(Objects::nonNull)
			.map(w -> IntStream.range(0, texts.size()).filter(i -> texts.get(i).contains(w) && !isTooFew(texts.get(i), amount)).boxed().findFirst().orElse(-1)).filter(i -> i >= 0).limit(1).collect(Collectors.toSet());
	}

	/** @param task such as "fetch from bank: 20 x oak plank" */
	private static boolean isTooFew(String task, int amount)
	{
		Matcher before = TASK.matcher(task);
		return before.find() && Integer.parseInt(before.group(1)) < amount;
	}
}
