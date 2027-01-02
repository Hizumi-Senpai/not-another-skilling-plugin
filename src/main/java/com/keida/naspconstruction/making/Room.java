package com.keida.naspconstruction.making;

import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** A room for training in or for what gets the player around. The coins are from the OSRS Wiki, and what's in them from RuneLite's list of objects. */
public enum Room
{
	PARLOUR("parlour", 1, 1_000, 4515, 4522, 6752, 6758),
	KITCHEN("kitchen", 5, 5_000, 15398, 15405, 13528, 13580),
	DINING_ROOM("dining room", 10, 5_000, 15298, 15304, 13293, 13309),
	BEDROOM("bedroom", 20, 10_000),
	/** A servant takes two. */
	SECOND_BEDROOM("second bedroom", 20, 10_000),
	WORKSHOP("workshop", 15, 10_000, 15439, 15450, 6786, 6799),
	QUEST_HALL("quest hall", 35, 25_000, 15387, 15397, 13510, 13527),
	DUNGEON("dungeon", 70, 7_500, 15323, 15341, 13344, 13355),
	SUPERIOR_GARDEN("superior garden", 65, 75_000, 29120, 29139, 29227, 29277),
	/** One garden has room for a spirit tree or a fairy ring, and not both. */
	SECOND_GARDEN("second superior garden", 65, 75_000),
	PORTAL_NEXUS("portal nexus", 72, 200_000, 33346, 33353, 33408, 33420),
	ACHIEVEMENT_GALLERY("achievement gallery", 80, 200_000, 29140, 29145, 29151, 29222);

	/** The white doors in building mode, where a room can be added. Each style of house has its own. */
	public static final Set<Integer> DOORS = IntStream.of(15305, 27068, 37436, 37617, 40768, 56143, 56145).flatMap(i -> IntStream.rangeClosed(i, i == 15305 ? 15322 : i + 1)).boxed().collect(Collectors.toUnmodifiableSet());

	private final String label;
	private final int level;
	private final int cost;
	/** From and up to which numbers the spaces in it go, and then what can be built there. None for what's counted. */
	private final int[] objects;

	Room(String label, int level, int cost, int... objects)
	{
		this.label = label;
		this.level = level;
		this.cost = cost;
		this.objects = objects;
	}

	/** The one by this name, or null. */
	public static Room of(String label)
	{
		return Arrays.stream(values()).filter(r -> r.label.equals(label)).findFirst().orElse(null);
	}

	/** Whether any of what's around belongs in it. @param seen the names and numbers of objects, and the names of rooms that were counted */
	public boolean isIn(Collection<String> seen)
	{
		return objects.length == 0 ? seen.contains(label) : seen.stream().filter(s -> s.matches("\\d+")).mapToInt(Integer::parseInt).anyMatch(i -> (i >= objects[0] && i <= objects[1]) || (i >= objects[2] && i <= objects[3]));
	}

	public String getLabel()
	{
		return label;
	}

	/** "a kitchen", or "an achievement gallery". */
	public String getWithArticle()
	{
		return (label.startsWith("a") ? "an " : "a ") + label;
	}

	/** The ones the player keeps using once they're done training. The garden with the portal has four sides, so these are what goes around it. */
	public boolean isByPortal()
	{
		return this == QUEST_HALL || this == SUPERIOR_GARDEN || this == PORTAL_NEXUS || this == ACHIEVEMENT_GALLERY;
	}

	public int getLevel()
	{
		return level;
	}

	public int getCost()
	{
		return cost;
	}
}
