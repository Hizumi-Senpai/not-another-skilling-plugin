package com.keida.nasp;

import com.keida.nasp.farming.Stamina;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Skill;
import net.runelite.api.TileObject;

/** Run energy from the pool in the player's own house, for who'd rather not bring stamina potions. */
class PoolGuide
{
	/** Goes in place of the next teleport until the player is home. */
	static final Hop HOME = new Hop("Teleport to House tablet or Construction cape: Tele to POH", null, -1, null, null);
	static final Hop HOME_SPELL = new Hop("Teleport to House", null, -1, null, null);
	/** Below this it's worth a few steps for who's in the house anyway. */
	private static final int THIRSTY = 7_000;

	private final Client client;
	private TileObject pool;
	private boolean goingHome;
	/** Whether the player has been home and there was no pool to be seen. */
	private boolean missing;

	@Inject
	PoolGuide(Client client)
	{
		this.client = client;
	}

	void reset()
	{
		pool = null;
		goingHome = false;
		missing = false;
	}

	/**
	 * Call once a tick on the way to a stop.
	 *
	 * @param next the jump to make, or null
	 * @param tiles how far that stop is on foot, teleports aside
	 * @param atHome whether the player is in their house
	 * @param able whether they have something to get there with
	 */
	void refresh(Hop next, int tiles, boolean atHome, boolean able)
	{
		if (atHome)
		{
			goingHome = false;
			pool = pool == null ? Scenery.findPool(client) : pool;
			missing = pool == null;
			return;
		}
		pool = null;
		// Only in place of another teleport, since that works just as well from home. The way there can also go through the house already.
		boolean leaving = next != null && next.id <= 0 && !Scenery.isHouse(next.to);
		goingHome = leaving && able && !missing
			&& (goingHome || Stamina.isTooFar(tiles, client.getEnergy(), client.getRealSkillLevel(Skill.AGILITY), client.getWeight()));
	}

	/** Whether there's one in the house the player is in. */
	boolean hasPool()
	{
		return pool != null;
	}

	/** Whether to go home for a drink before the next stop. */
	boolean isGoingHome()
	{
		return goingHome;
	}

	/** The pool to drink from now, or null. */
	TileObject getPool()
	{
		return client.getEnergy() < THIRSTY ? pool : null;
	}
}
