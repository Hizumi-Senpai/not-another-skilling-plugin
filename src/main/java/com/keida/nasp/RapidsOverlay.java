package com.keida.nasp;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.ObjectComposition;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/** Marks the tiles rapids cover: red where they'd damage the boat, green where its helm can take them for some extra speed. */
class RapidsOverlay extends Overlay
{
	private static final int IN_SIGHT = 40;
	private static final Color DANGER = new Color(255, 70, 50);
	private static final int FILL = 70;
	/** They don't move, so there's no need to go over every tile around the boat every tick. */
	private static final int LOOK_TICKS = 3;

	private static final class Rapid
	{
		private final GameObject object;
		private final boolean safe;

		private Rapid(GameObject object, boolean safe)
		{
			this.object = object;
			this.safe = safe;
		}
	}

	private final Client client;
	private final SailingGuide guide;
	private final Deck deck;
	private final NaspConfig config;
	private volatile List<Rapid> rapids = List.of();
	private int ticks;

	@Inject
	RapidsOverlay(Client client, SailingGuide guide, Deck deck, NaspConfig config)
	{
		this.client = client;
		this.guide = guide;
		this.deck = deck;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	/** Looks for rapids around the boat. Call once a tick on the client thread. */
	void refresh()
	{
		if (ticks++ % LOOK_TICKS != 0)
		{
			return;
		}
		WorldPoint here = config.sailRapids() && guide.isAboard() ? guide.where() : null;
		if (here == null)
		{
			rapids = List.of();
			return;
		}
		int helm = deck.getHelmTier();
		List<Rapid> found = new ArrayList<>();
		for (GameObject object : Scenery.around(client, here, IN_SIGHT, o -> isRapid(o.getId())))
		{
			int kind = kind(object);
			if (kind > 0)
			{
				found.add(new Rapid(object, isSafe(kind, helm)));
			}
		}
		rapids = found;
	}

	/** Some are always there, and others only appear once the sea around them is charted. */
	private static boolean isRapid(int id)
	{
		return (id >= ObjectID.SAILING_RAPIDS && id <= ObjectID.SAILING_RAPIDS_DEADLY)
			|| (id >= ObjectID.SAILING_CHARTING_RAPIDS_KHARIDIAN_SEA && id <= ObjectID.SAILING_CHARTING_RAPIDS_WEISS_MELT);
	}

	/** Which rapids these are right now, or -1 if there's nothing there yet. */
	private int kind(GameObject object)
	{
		if (object.getId() >= ObjectID.SAILING_RAPIDS)
		{
			return object.getId();
		}
		ObjectComposition shape = client.getObjectDefinition(object.getId());
		ObjectComposition now = shape == null || shape.getImpostorIds() == null ? null : shape.getImpostor();
		return now != null && now.getId() >= ObjectID.SAILING_RAPIDS && now.getId() <= ObjectID.SAILING_RAPIDS_DEADLY ? now.getId() : -1;
	}

	/** @param helm from 0 for wood and bronze, then iron, steel, mithril, adamant, rune and dragon, or -1 if it isn't known */
	static boolean isSafe(int rapid, int helm)
	{
		int needed = rapid == ObjectID.SAILING_RAPIDS ? 1 : rapid == ObjectID.SAILING_RAPIDS_STRONG ? 3 : rapid == ObjectID.SAILING_RAPIDS_POWERFUL ? 5 : 6;
		return helm >= needed;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		for (Rapid rapid : rapids)
		{
			Polygon tiles = rapid.object.getCanvasTilePoly();
			if (tiles != null)
			{
				Color color = rapid.safe ? Ui.GREEN : DANGER;
				graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), FILL));
				graphics.fill(tiles);
				graphics.setColor(color);
				graphics.setStroke(new BasicStroke(2));
				graphics.draw(tiles);
			}
		}
		return null;
	}
}
