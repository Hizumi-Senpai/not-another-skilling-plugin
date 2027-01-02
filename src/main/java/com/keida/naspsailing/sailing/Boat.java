package com.keida.naspsailing.sailing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/** One of the player's boats and where it is. */
public final class Boat
{
	public static final int RAFT = 0;
	public static final int SKIFF = 1;
	public static final int SLOOP = 2;
	private static final String[] KINDS = {"raft", "skiff", "sloop"};
	/** About what a shipwright asks to bring one over, before extras for better hulls. */
	private static final int[] RECOVERY = {250, 3_750, 50_000};
	/** Further off than this, it's worth paying a little to have it brought over. */
	private static final int FAR = 700;
	private static final int WORTH_PAYING = 5_000;

	private final int slot;
	private final int type;
	private final Dock dock;
	private final boolean summonable;
	private final boolean capsized;

	/**
	 * @param slot which of the player's boats, counting from 1
	 * @param type how the game numbers kinds of boats
	 * @param dock where it's moored, or null if it's lost, capsized or in a bottle
	 * @param summonable whether it has a teleport focus, so a spell can bring it over
	 * @param capsized whether it went down, which costs half as much again to put right
	 */
	public Boat(int slot, int type, Dock dock, boolean summonable, boolean capsized)
	{
		this.slot = slot;
		this.type = type;
		this.dock = dock;
		this.summonable = summonable;
		this.capsized = capsized;
	}

	/** One way to get aboard: a dock to go to, and which boat is or can be there. */
	public static final class Way
	{
		private final Boat boat;
		private final Dock dock;

		private Way(Boat boat, Dock dock)
		{
			this.boat = boat;
			this.dock = dock;
		}

		public Boat getBoat()
		{
			return boat;
		}

		public Dock getDock()
		{
			return dock;
		}

		/** Whether the boat has to be brought here by a shipwright first. */
		public boolean isRecovery()
		{
			return boat.dock != dock;
		}
	}

	/**
	 * Where the player can get aboard. The docks where the boats are, or shipwrights if none of them is anywhere near.
	 *
	 * @param open the docks the player can use
	 * @param loaded whether there are crates aboard, which would be lost if a shipwright moved the boat
	 * @param x and y where the player is
	 */
	public static List<Way> ways(Collection<Boat> boats, Collection<Dock> open, boolean loaded, int x, int y)
	{
		List<Way> ways = boats.stream().filter(b -> b.dock != null).map(b -> new Way(b, b.dock)).collect(Collectors.toList());
		boolean near = ways.stream().anyMatch(w -> Math.hypot(w.dock.getX() - x, w.dock.getY() - y) <= FAR);
		if (near || (loaded && !ways.isEmpty()))
		{
			return ways;
		}
		Boat cheapest = boats.stream().min((a, b) -> Integer.compare(a.getRecoveryCost(), b.getRecoveryCost())).orElse(null);
		if (cheapest != null && (ways.isEmpty() || cheapest.getRecoveryCost() <= WORTH_PAYING))
		{
			ways = new ArrayList<>(ways);
			for (Dock dock : open)
			{
				if (dock.hasShipwright() && dock != cheapest.dock)
				{
					ways.add(new Way(cheapest, dock));
				}
			}
		}
		return ways;
	}

	public int getSlot()
	{
		return slot;
	}

	public int getType()
	{
		return type;
	}

	public Dock getDock()
	{
		return dock;
	}

	public boolean isSummonable()
	{
		return summonable;
	}

	public boolean isCapsized()
	{
		return capsized;
	}

	/** "raft", "skiff" or "sloop". */
	public String getKind()
	{
		return type >= 0 && type < KINDS.length ? KINDS[type] : "boat";
	}

	public int getRecoveryCost()
	{
		int cost = RECOVERY[Math.min(Math.max(type, 0), RECOVERY.length - 1)];
		return capsized ? cost + cost / 2 : cost;
	}
}
