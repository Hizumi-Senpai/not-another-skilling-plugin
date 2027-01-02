package com.keida.naspconstruction;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.TileObject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/** Outlines what to click next, with an arrow and a sign saying what to do: furniture, a door, a servant, a banker, or whatever is on the way. */
class GuideOverlay extends Overlay
{
	private static final int DOOR_TILES = 5;
	private static final int BANK_TILES = 10;
	/** How close to where a boat leaves to look for the way on or off it. */
	private static final int DOCK_TILES = 12;

	private final Client client;
	private final NaspConstructionPlugin plugin;
	private final ConstructionConfig config;
	/** Who or what to use for the next jump on the way, if they're in sight. */
	private NPC guide;
	private TileObject door;
	/** What to say about them. */
	private String saying;
	/** Doors, stairs and the like in between. */
	private final NextClick between;
	/** Whether one of those is the next thing to click. */
	private boolean first;
	/** What our arrow points at: a tile or a person. */
	private WorldPoint arrow;
	private NPC arrowNpc;

	private TileObject inside;
	private Hop insideFor;

	@Inject
	GuideOverlay(Client client, NaspConstructionPlugin plugin, ConstructionConfig config)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		between = new NextClick(client);
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	/** Finds what to click again and moves the arrow. Call on the client thread, once a tick is plenty. */
	void refresh()
	{
		MakeGuide making = plugin.getMaking();
		boolean guiding = config.highlightPatch() && making.isGuiding() && making.getView() != null;
		between.refresh(guiding ? plugin.getShortClicks() : List.of());
		if (!guiding)
		{
			first = false;
			guide = null;
			door = null;
			clearArrow();
			return;
		}
		Hop next = making.getNextHop();
		findNext(next);
		WayFinder.Way way = making.getWay();
		if (way != null)
		{
			findShip(next);
		}
		if (making.getStation() != null || making.getPerson() != null)
		{
			door = making.getStation();
			guide = door == null ? making.getPerson() : null;
			saying = making.getSign();
		}
		Player player = client.getLocalPlayer();
		if (next == null && door == null && guide == null && player != null && plugin.getTeller() != null && !plugin.isBankOpen())
		{
			boolean buying = making.isBuying();
			findTeller(buying ? WayFinder.tile(Banks.EXCHANGE) : player.getWorldLocation(), buying, "Open your bank");
		}
		first = between.isFirst(next);
		if (!first && guide != null)
		{
			point(guide);
		}
		else if (first || door != null || way != null)
		{
			point(first ? between.getPlace() : door != null ? door.getWorldLocation() : WayFinder.tile(way.slot));
		}
		else
		{
			clearArrow();
		}
	}

	/** Whoever or whatever to use for the next jump, if it's in sight. */
	private void findNext(Hop next)
	{
		boolean clickable = next != null && next.id > 0 && next.from != null;
		guide = clickable ? Scenery.findNpc(client, next) : null;
		door = clickable && guide == null ? Scenery.findFor(client, next, DOOR_TILES) : null;
		if (next != null && Scenery.isHouse(next.from) && client.getTopLevelWorldView().isInstance())
		{
			// That goes through the whole house, so only until it's found.
			inside = next == insideFor && inside != null ? inside : Scenery.inHouse(client, next);
			insideFor = next;
			door = inside;
		}
		saying = next == null ? null : next.getText();
	}

	/** The crew of some boats is on deck, where they can't be seen from the dock. */
	private void findShip(Hop next)
	{
		Player player = client.getLocalPlayer();
		if (door != null || guide != null || player == null || client.getTopLevelWorldView().isInstance())
		{
			return;
		}
		WorldPoint here = player.getWorldLocation();
		boolean aboard = here.getPlane() > 0;
		boolean boarding = !aboard && next != null && next.id > 0 && next.from != null && here.distanceTo2D(next.from) <= DOCK_TILES;
		door = aboard || boarding ? Scenery.findGangplank(client, boarding ? next.from : here, DOCK_TILES) : null;
		saying = door == null ? saying : aboard ? "Leave the ship" : "Board the ship";
	}

	/** Who or what to click for the bank or the Exchange. @param text what to say there when it's the bank */
	private void findTeller(WorldPoint bank, boolean buying, String text)
	{
		guide = Scenery.findTeller(client, bank, BANK_TILES, buying ? NaspConstructionPlugin.EXCHANGE : "Bank");
		door = guide != null || buying ? null : Scenery.findBank(client, bank, BANK_TILES);
		saying = buying ? "Buy what's missing here" : text;
	}

	private void point(NPC person)
	{
		if (person != arrowNpc)
		{
			clearArrow();
			client.setHintArrow(person);
			arrowNpc = person;
		}
	}

	private void point(WorldPoint target)
	{
		if (!target.equals(arrow))
		{
			clearArrow();
			client.setHintArrow(target);
			arrow = target;
		}
	}

	/** Takes the arrow away, unless something else has moved it since. */
	private void clearArrow()
	{
		if (client.hasHintArrow() && ((arrow != null && arrow.equals(client.getHintArrowPoint()))
			|| (arrowNpc != null && arrowNpc == client.getHintArrowNpc())))
		{
			client.clearHintArrow();
		}
		arrow = null;
		arrowNpc = null;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.highlightPatch())
		{
			return null;
		}
		between.draw(graphics);
		if (first)
		{
			// One thing at a time: what's behind it is only a click away once that's done.
			return null;
		}
		if (guide != null && saying != null)
		{
			outline(graphics, guide.getConvexHull());
			Point spot = Perspective.localToCanvas(client, guide.getLocalLocation(), 0, guide.getLogicalHeight());
			if (spot != null)
			{
				Sign.draw(graphics, null, null, saying, spot.getX(), spot.getY());
			}
			return null;
		}
		if (door != null && saying != null)
		{
			outline(graphics, door.getClickbox());
			Point spot = Perspective.localToCanvas(client, door.getLocalLocation(), 0);
			if (spot != null)
			{
				Sign.draw(graphics, null, null, saying, spot.getX(), spot.getY());
			}
			return null;
		}
		return null;
	}

	private static void outline(Graphics2D graphics, Shape shape)
	{
		if (shape != null)
		{
			OverlayUtil.renderPolygon(graphics, shape, Sign.GOLD);
		}
	}
}
