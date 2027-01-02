package com.keida.naspsailing;

import com.keida.naspsailing.sailing.RepairKit;

/** How the boat is holding up. Once it's low, it counts as hurt until it's mended as far as the player's kits go. */
class BoatHealth
{
	private volatile int now;
	private volatile int most;
	private volatile boolean hurt;
	private volatile RepairKit kit;

	/**
	 * @param now what's left, or 0 if it isn't known
	 * @param kit the best one the player has on them, or null
	 */
	void update(int now, int most, RepairKit kit)
	{
		this.now = now;
		this.most = most;
		this.kit = kit;
		if (now <= 0 || now >= most)
		{
			hurt = false;
		}
		else if (now * 2 <= most)
		{
			hurt = true;
		}
		else if (kit == null || kit.getMends() > getDamage())
		{
			hurt = false;
		}
	}

	boolean isHurt()
	{
		return hurt;
	}

	int getDamage()
	{
		return most - now;
	}

	/** The kit to use, or null if there's none to hand. */
	RepairKit getKit()
	{
		return kit;
	}

	/** "8 / 20". */
	String getLabel()
	{
		return now + " / " + most;
	}
}
