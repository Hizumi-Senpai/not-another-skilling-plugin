package com.keida.naspconstruction;

import java.awt.Graphics2D;
import java.awt.Shape;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.TileObject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.OverlayUtil;

/** Points out the next thing to click on the way: a cave, a ladder, a door, or someone to talk to. */
final class NextClick
{
	/** From how far off to point something out. That's about as far as the game shows. */
	private static final int IN_SIGHT = 45;
	/** How far from its tile in the route something can be. */
	private static final int AROUND = 4;
	/** Close enough to have come out on the other side. */
	private static final int THROUGH = 3;

	private final Client client;
	private List<Hop> clicks = List.of();
	private int done;
	private Hop next;
	private TileObject object;
	private NPC person;

	NextClick(Client client)
	{
		this.client = client;
	}

	/** Call once a tick on the client thread. @param route everything to click on the way, in order */
	void refresh(List<Hop> route)
	{
		if (!route.equals(clicks))
		{
			clicks = route;
			done = 0;
		}
		Player player = client.getLocalPlayer();
		WorldPoint here = player == null ? null : player.getWorldLocation();
		next = null;
		object = null;
		person = null;
		if (here == null || clicks.isEmpty())
		{
			return;
		}
		done = passed(clicks, done, here);
		Hop hop = done < clicks.size() ? clicks.get(done) : null;
		if (hop == null || here.distanceTo(hop.from) > IN_SIGHT)
		{
			return;
		}
		// A door that's already open is a different object, so it isn't found and there's nothing to click.
		object = Scenery.findFor(client, hop, AROUND);
		person = object == null ? Scenery.findNpc(client, hop) : null;
		next = object == null && person == null ? null : hop;
	}

	/** How many are behind the player: the last one they've come out on the other side of, and everything before it. */
	static int passed(List<Hop> clicks, int done, WorldPoint here)
	{
		for (int i = done; i < clicks.size(); i++)
		{
			int beyond = here.distanceTo(clicks.get(i).to);
			if (beyond <= THROUGH && beyond < here.distanceTo(clicks.get(i).from))
			{
				done = i + 1;
			}
		}
		return done;
	}

	/** Whether there's one to click before the next big jump, or before getting there if there's none. After a teleport doesn't count. */
	boolean isFirst(Hop jump)
	{
		return next != null && (jump == null || jump.id > 0 && next.isBefore(jump));
	}

	/** Where it is, or null when there's nothing to click around here. */
	WorldPoint getPlace()
	{
		return next == null ? null : object != null ? object.getWorldLocation() : person.getWorldLocation();
	}

	void draw(Graphics2D graphics)
	{
		Hop hop = next;
		TileObject thing = object;
		NPC someone = person;
		if (hop == null || (thing == null && someone == null))
		{
			return;
		}
		Shape shape = thing != null ? thing.getClickbox() : someone.getConvexHull();
		if (shape != null)
		{
			OverlayUtil.renderPolygon(graphics, shape, Sign.GOLD);
		}
		Point spot = thing != null ? Perspective.localToCanvas(client, thing.getLocalLocation(), thing.getPlane())
			: Perspective.localToCanvas(client, someone.getLocalLocation(), 0, someone.getLogicalHeight());
		if (spot != null)
		{
			Sign.draw(graphics, null, null, hop.label, spot.getX(), spot.getY());
		}
	}
}
