package com.keida.naspconstruction.making;

import java.awt.Color;
import java.util.Locale;
import java.util.Map;
import net.runelite.api.Skill;

/** A skill that comes down to buying things and using them up. */
public enum Craft
{
	CONSTRUCTION("Construction", Skill.CONSTRUCTION, 0xc4a15e, new Place("Your house", 2953, 3224), "Build the %3$s in your %4$s, take it out and build it again");

	/** Somewhere to stand. */
	public static final class Place
	{
		public final String name;
		public final int x;
		public final int y;

		public Place(String name, int x, int y)
		{
			this.name = name;
			this.x = x;
			this.y = y;
		}
	}

	/** The portal outside the player's house, by where the game says it is. Rimmington is where every house starts. */
	public static Place houseIn(int town)
	{
		int[] portal = PORTALS.getOrDefault(town, PORTALS.get(1));
		return new Place("Your house", portal[0], portal[1]);
	}

	/** Rimmington, Taverley, Pollnivneach, Rellekka, Brimhaven, Yanille, Hosidius, Prifddinas and Aldarin. */
	private static final Map<Integer, int[]> PORTALS = Map.of(1, new int[]{2953, 3224}, 2, new int[]{2893, 3465}, 3, new int[]{3340, 3003}, 4, new int[]{2670, 3631},
		5, new int[]{2757, 3178}, 6, new int[]{2544, 3096}, 8, new int[]{1743, 3517}, 9, new int[]{3239, 6076}, 13, new int[]{1422, 2963});

	/** Inside by the door, from the map on the OSRS Wiki. */
	public static final Place SERVANTS_GUILD = new Place("Servants' Guild", 2663, 3334);

	private final String label;
	private final Skill skill;
	private final Color color;
	private final Place place;
	private final String todo;

	Craft(String label, Skill skill, int color, Place place, String todo)
	{
		this.label = label;
		this.skill = skill;
		this.color = new Color(color);
		this.place = place;
		this.todo = todo;
	}

	public String getLabel()
	{
		return label;
	}

	public Skill getSkill()
	{
		return skill;
	}

	public Color getColor()
	{
		return color;
	}

	/** Where to do it, or null if that can be right at the bank. */
	public Place getPlace()
	{
		return place;
	}

	/** Whether it's done in the player's own house. */
	public boolean isAtHome()
	{
		return this == CONSTRUCTION;
	}

	/** What to do with a full inventory, in words. */
	public String describe(Recipe recipe)
	{
		String first = recipe.getInputs().get(0).getName().toLowerCase(Locale.ENGLISH);
		String last = recipe.getInputs().get(recipe.getInputs().size() - 1).getName().toLowerCase(Locale.ENGLISH);
		return String.format(Locale.ENGLISH, todo, first, last, recipe.getName().toLowerCase(Locale.ENGLISH), recipe.getRoom());
	}
}
