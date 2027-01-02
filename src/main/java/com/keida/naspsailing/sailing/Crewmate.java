package com.keida.naspsailing.sailing;

import com.keida.naspsailing.core.Lines;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import net.runelite.api.Quest;

/** Someone to hire for the boat, which is free. */
public final class Crewmate
{
	private static final List<Crewmate> ALL = Collections.unmodifiableList(Lines.of("crew.txt").stream().map(Crewmate::new).collect(Collectors.toList()));

	private final int level;
	private final int hired;
	private final int x;
	private final int y;
	private final Quest quest;
	private final String name;
	private final String place;

	private Crewmate(String line)
	{
		String[] halves = line.split(" \\| ");
		String[] parts = halves[0].split(" ", 6);
		level = Integer.parseInt(parts[0]);
		hired = Integer.parseInt(parts[1]);
		x = Integer.parseInt(parts[2]);
		y = Integer.parseInt(parts[3]);
		quest = parts[4].equals("-") ? null : Quest.valueOf(parts[4]);
		name = parts[5];
		place = halves[1];
	}

	/** Everyone, lowest level first. */
	public static List<Crewmate> all()
	{
		return ALL;
	}

	public int getLevel()
	{
		return level;
	}

	/** The variable that's 1 once they've been hired. */
	public int getHired()
	{
		return hired;
	}

	public int getX()
	{
		return x;
	}

	public int getY()
	{
		return y;
	}

	/** What has to be done first, or null. */
	public Quest getQuest()
	{
		return quest;
	}

	public String getName()
	{
		return name;
	}

	/** Where they are, and what else they want. */
	public String getPlace()
	{
		return place;
	}
}
