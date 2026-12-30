package com.keida.nasp.farming;

import static com.keida.nasp.farming.Spells.Rune.AIR;
import static com.keida.nasp.farming.Spells.Rune.EARTH;
import static com.keida.nasp.farming.Spells.Rune.FIRE;
import static com.keida.nasp.farming.Spells.Rune.LAW;
import static com.keida.nasp.farming.Spells.Rune.WATER;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.gameval.ItemID;

/**
 * Teleports on the standard spellbook that go to the same place as a tab, so that one can stay home. Only for runes in a rune pouch, since
 * loose ones take up as many slots as the tabs would. Each spell's level and runes are from Shortest Path's data (BSD 2-Clause).
 */
public final class Spells
{
	/** What the game calls the standard spellbook. */
	public static final int SPELLBOOK = 0;
	/** How far along Plague City is once the player has read how to cast Ardougne Teleport, which is after finishing it. */
	public static final int KNOWS_ARDOUGNE = 30;

	private static final Map<Teleport, Spell> SPELLS = new EnumMap<>(Teleport.class);

	static
	{
		SPELLS.put(Teleport.VARROCK_TAB, new Spell(25, AIR, AIR, AIR, FIRE, LAW));
		SPELLS.put(Teleport.LUMBRIDGE_TAB, new Spell(31, AIR, AIR, AIR, EARTH, LAW));
		SPELLS.put(Teleport.FALADOR_TAB, new Spell(37, AIR, AIR, AIR, WATER, LAW));
		SPELLS.put(Teleport.HOUSE_TAB, new Spell(40, AIR, EARTH, LAW));
		SPELLS.put(Teleport.CAMELOT_TAB, new Spell(45, AIR, AIR, AIR, AIR, AIR, LAW));
		SPELLS.put(Teleport.KOUREND_TAB, new Spell(48, FIRE, WATER, LAW, LAW));
		SPELLS.put(Teleport.ARDOUGNE_TAB, new Spell(51, WATER, WATER, LAW, LAW));
		SPELLS.put(Teleport.CIVITAS_TAB, new Spell(54, EARTH, FIRE, LAW, LAW));
		SPELLS.put(Teleport.TROLLHEIM_TAB, new Spell(61, FIRE, FIRE, LAW, LAW));
	}

	/** Which runes will do, the plain one first. */
	enum Rune
	{
		AIR(ItemID.AIRRUNE, ItemID.MISTRUNE, ItemID.DUSTRUNE, ItemID.SMOKERUNE),
		WATER(ItemID.WATERRUNE, ItemID.MISTRUNE, ItemID.MUDRUNE, ItemID.STEAMRUNE),
		EARTH(ItemID.EARTHRUNE, ItemID.DUSTRUNE, ItemID.MUDRUNE, ItemID.LAVARUNE),
		FIRE(ItemID.FIRERUNE, ItemID.SMOKERUNE, ItemID.STEAMRUNE, ItemID.LAVARUNE),
		LAW(ItemID.LAWRUNE);

		private final int[] kinds;

		Rune(int... kinds)
		{
			this.kinds = kinds;
		}
	}

	private static final class Spell
	{
		private final int level;
		private final List<Rune> runes;

		private Spell(int level, Rune... runes)
		{
			this.level = level;
			this.runes = List.of(runes);
		}
	}

	private final int magic;
	private final boolean ardougne;
	private Map<Integer, Integer> runes;
	private boolean used;

	/** @param runes what's in the rune pouch @param ardougne whether the player has learned that one */
	public Spells(int magic, Map<Integer, Integer> runes, boolean ardougne)
	{
		this.magic = magic;
		this.runes = runes;
		this.ardougne = ardougne;
	}

	public static Spells none()
	{
		return new Spells(0, Map.of(), false);
	}

	/** Whether there are runes for one more in place of this tab. */
	public boolean canCast(Teleport tab)
	{
		return after(tab) != null;
	}

	/** Sets the runes for one aside, so a long run doesn't count on more than there are. @return whether there are enough */
	boolean cast(Teleport tab)
	{
		Map<Integer, Integer> left = after(tab);
		runes = left == null ? runes : left;
		used |= left != null;
		return left != null;
	}

	/** Whether the rune pouch has to come along. */
	public boolean isUsed()
	{
		return used;
	}

	/** What's left after a spell, or null if it can't be cast. One rune that counts as two kinds is only used for one here, which is on the safe side. */
	private Map<Integer, Integer> after(Teleport tab)
	{
		Spell spell = SPELLS.get(tab);
		if (spell == null || magic < spell.level || (tab == Teleport.ARDOUGNE_TAB && !ardougne))
		{
			return null;
		}
		Map<Integer, Integer> left = new HashMap<>(runes);
		for (Rune rune : spell.runes)
		{
			int kind = Arrays.stream(rune.kinds).filter(k -> left.getOrDefault(k, 0) > 0).findFirst().orElse(-1);
			if (kind == -1)
			{
				return null;
			}
			left.merge(kind, -1, Integer::sum);
		}
		return left;
	}
}
