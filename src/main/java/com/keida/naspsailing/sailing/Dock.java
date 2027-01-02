package com.keida.naspsailing.sailing;

import com.keida.naspsailing.core.Lines;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import net.runelite.api.Quest;

/** A place where boats are moored. */
public final class Dock
{
	/** About how far off a boat can be at a dock nobody has measured. */
	private static final int REACH = 8;
	private static final List<Dock> ALL = read();

	private final int id;
	private final int x;
	private final int y;
	private final int level;
	/** A quest to have done first, or null. */
	private final Quest quest;
	/** A variable that isn't 0 once the player can come here, or -1. */
	private final int visited;
	private final int gangplank;
	private final boolean shipwright;
	/** West, south, east and north, or null. */
	private final int[] area;
	/** A tile on the water by it that a boat can sail to. */
	private final int waterX;
	private final int waterY;
	private final int land;
	private final String name;

	private Dock(String[] parts)
	{
		id = Integer.parseInt(parts[0]);
		x = Integer.parseInt(parts[1]);
		y = Integer.parseInt(parts[2]);
		level = Integer.parseInt(parts[3]);
		boolean counted = Character.isDigit(parts[4].charAt(0));
		visited = counted ? Integer.parseInt(parts[4]) : -1;
		quest = counted || parts[4].equals("-") ? null : Quest.valueOf(parts[4]);
		gangplank = parts[5].equals("-") ? -1 : Integer.parseInt(parts[5]);
		shipwright = parts[6].equals("Y");
		area = parts[7].equals("-") ? null : Arrays.stream(parts[7].split(",")).mapToInt(Integer::parseInt).toArray();
		String[] water = parts[8].split(",");
		waterX = Integer.parseInt(water[0]);
		waterY = Integer.parseInt(water[1]);
		land = Integer.parseInt(parts[9]);
		name = parts[10];
	}

	private static List<Dock> read()
	{
		List<Dock> docks = new ArrayList<>();
		for (String line : Lines.of("docks.txt"))
		{
			docks.add(new Dock(line.split(" ", 11)));
		}
		return Collections.unmodifiableList(docks);
	}

	public static List<Dock> all()
	{
		return ALL;
	}

	/** @param id how the game numbers docks. @return null if there's no such dock, as for a boat that was lost. */
	public static Dock of(int id)
	{
		return ALL.stream().filter(d -> d.id == id).findFirst().orElse(null);
	}

	/** The dock where you step ashore on this tile. @return null if there's none */
	public static Dock at(int x, int y)
	{
		return ALL.stream().filter(d -> d.x == x && d.y == y).findFirst().orElse(null);
	}

	/** The dock closest to a tile, on any land or only on this one. @param land or -1 for any @return null if there's none */
	public static Dock closest(int x, int y, int land, int sailing)
	{
		return ALL.stream().filter(d -> d.level <= sailing && (land < 0 || d.land == land))
			.min(Comparator.comparingDouble(d -> Math.hypot(d.x - x, d.y - y))).orElse(null);
	}

	/** The Sailing level it takes to dock anywhere on this stretch of land. */
	static int levelFor(int land)
	{
		return ALL.stream().filter(d -> d.land == land).mapToInt(d -> d.level).min().orElse(1);
	}

	/** Where a boat can dock from: the furthest tiles west, south, east and north. */
	public int[] getArea()
	{
		return area == null ? new int[]{x - REACH, y - REACH, x + REACH, y + REACH} : area.clone();
	}

	/** Which stretch of land it's on. Anywhere on the same one can be walked to. */
	public int getLand()
	{
		return land;
	}

	public int getX()
	{
		return x;
	}

	public int getY()
	{
		return y;
	}

	/** Where to sail to for it. The tile on land would do for going there on foot from another dock too. */
	public int getWaterX()
	{
		return waterX;
	}

	public int getWaterY()
	{
		return waterY;
	}

	/** How the game numbers it. */
	public int getId()
	{
		return id;
	}

	public int getLevel()
	{
		return level;
	}

	public Quest getQuest()
	{
		return quest;
	}

	public int getVisited()
	{
		return visited;
	}

	/** The gangplank to board by, or -1 if it isn't known. */
	public int getGangplank()
	{
		return gangplank;
	}

	/** Whether someone here can bring a boat over from anywhere. */
	public boolean hasShipwright()
	{
		return shipwright;
	}

	public String getName()
	{
		return name;
	}
}
