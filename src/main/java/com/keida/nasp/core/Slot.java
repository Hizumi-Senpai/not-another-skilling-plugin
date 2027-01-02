package com.keida.nasp.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** A place that holds one Option at a time, such as the Falador tree patch. */
public final class Slot
{
	private final String key;
	private final String place;
	private final String kind;
	private final int level;
	private final int x;
	private final int y;
	private final int floor;
	private final List<Need> needs;

	/** @param level the level in the pack's own skill, which rises as the plan goes on */
	public Slot(String key, String place, String kind, int level, int x, int y, Need... needs)
	{
		this(key, place, kind, level, new int[]{x, y, 0}, needs);
	}

	/** @param tile x, y and the floor, for somewhere upstairs */
	public Slot(String key, String place, String kind, int level, int[] tile, Need... needs)
	{
		this.key = key;
		this.place = place;
		this.kind = kind;
		this.level = level;
		x = tile[0];
		y = tile[1];
		floor = tile[2];
		this.needs = Collections.unmodifiableList(Arrays.asList(needs));
	}

	public boolean isOpen(Account account)
	{
		return needs.stream().allMatch(n -> n.isMet(account));
	}

	public int getFloor()
	{
		return floor;
	}

	public String getKey()
	{
		return key;
	}

	public String getPlace()
	{
		return place;
	}

	public String getKind()
	{
		return kind;
	}

	public int getLevel()
	{
		return level;
	}

	public int getX()
	{
		return x;
	}

	public int getY()
	{
		return y;
	}

	public List<Need> getNeeds()
	{
		return needs;
	}
}
