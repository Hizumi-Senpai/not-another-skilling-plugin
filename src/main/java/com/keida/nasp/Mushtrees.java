package com.keida.nasp;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.util.Text;

/**
 * Which magic mushtrees on Fossil Island the player has found. Each one only works as a destination after that, and Shortest Path
 * takes all of them for found. The game only shows it in the mushtree's own window, so it's read there and kept.
 */
class Mushtrees
{
	/** In the order they're numbered in the window. */
	private static final List<String> PLACES = List.of("house on the hill", "verdant valley", "sticky swamp", "mushroom meadow");
	private static final int[] SPOTS = {InterfaceID.FossilMushtrees.TREE_LAYER_1, InterfaceID.FossilMushtrees.TREE_LAYER_2, InterfaceID.FossilMushtrees.TREE_LAYER_3,
		InterfaceID.FossilMushtrees.TREE_LAYER_4};
	private static final String VALLEY = PLACES.get(1);
	/** The ones by the bird houses. The other two aren't near any stop. */
	private static final Set<String> USED = Set.of(VALLEY, PLACES.get(3));
	private static final String SAVED = "mushtreesToFind";

	/** Where to stand for the ones in the meadow and the swamp, from Shortest Path (BSD 2-Clause). */
	static final WorldPoint MEADOW = new WorldPoint(3676, 3871, 0);
	static final List<WorldPoint> TREES = List.of(MEADOW, new WorldPoint(3676, 3755, 0));

	private final Client client;
	private final ConfigManager configManager;
	private boolean told;

	Mushtrees(Client client, ConfigManager configManager)
	{
		this.client = client;
		this.configManager = configManager;
	}

	/** The mushroom that throws you into the swamp. That's 40 damage or more, unless there are nine mushrooms in the pit there. */
	static boolean isJump(Hop hop)
	{
		return hop.id == ObjectID.FOSSIL_JUMPSHROOM;
	}

	/** Reads the window if it's open. @return whether that was news */
	boolean look()
	{
		List<String> texts = IntStream.of(SPOTS).mapToObj(id -> textOf(client.getWidget(id))).collect(Collectors.toList());
		if (texts.stream().anyMatch(String::isEmpty))
		{
			return false;
		}
		return save(missing(texts));
	}

	/** The game's answer to picking one that isn't found yet. @param choices the places the player was sent to @return whether that was news */
	boolean onChat(String message, Set<String> choices)
	{
		return message.contains("not found that Magic Mushtree") && spotOf(choices) != -1 && choices.stream().noneMatch(saved()::contains)
			&& save((saved() + "," + String.join(",", choices)).replaceFirst("^,", ""));
	}

	private boolean save(String missing)
	{
		boolean news = !missing.equals(saved());
		if (news)
		{
			configManager.setRSProfileConfiguration(NaspConfig.GROUP, SAVED, missing);
		}
		return news;
	}

	/** The places that still have to be found, going by what the four lines of the window say. */
	static String missing(List<String> texts)
	{
		return IntStream.range(0, PLACES.size()).filter(i -> texts.get(i).contains("not yet found")).mapToObj(PLACES::get).collect(Collectors.joining(","));
	}

	/** Whether there's one to find that a run would use. Before the window was ever seen, they all count as found. */
	boolean isMissing()
	{
		return USED.stream().anyMatch(saved()::contains);
	}

	/** Said once, in the valley: it's a long walk, and one click there saves it from then on. Null when there's nothing to say. */
	String getTip(String place)
	{
		if (told || !place.startsWith("Fossil Island valley") || !saved().contains(VALLEY))
		{
			return null;
		}
		told = true;
		return "Click the Magic Mushtree in this valley once, and your next runs can teleport straight here.";
	}

	/** Where in the window a place is, or -1 if it isn't one of these. */
	static int spotOf(Set<String> choices)
	{
		return IntStream.range(0, SPOTS.length).filter(i -> choices.contains(PLACES.get(i))).map(i -> SPOTS[i]).findFirst().orElse(-1);
	}

	private String saved()
	{
		String saved = configManager.getRSProfileConfiguration(NaspConfig.GROUP, SAVED);
		return saved == null ? "" : saved;
	}

	/** Everything it says in a part of a window. */
	private static String textOf(Widget widget)
	{
		return widget == null || widget.isHidden() ? "" : Stream.concat(Stream.of(widget.getText() == null ? "" : Text.removeTags(widget.getText()).toLowerCase(Locale.ENGLISH)),
			DestinationOverlay.children(widget).stream().map(Mushtrees::textOf)).collect(Collectors.joining(" ")).trim();
	}
}
