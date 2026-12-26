package com.keida.nasp;

import com.keida.nasp.SailingView.Stop;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Shape;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/** Points at the notice board, ledger table or charting spot to go to for Sailing. */
class SailingOverlay extends Overlay
{
	private static final int SEARCH_TILES = 45;

	private final Client client;
	private final SailingGuide guide;
	private final NaspConfig config;
	private GameObject object;
	private WorldPoint arrow;

	@Inject
	SailingOverlay(Client client, SailingGuide guide, NaspConfig config)
	{
		this.client = client;
		this.guide = guide;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	/** Finds the object again and moves the arrow. Call on the client thread. */
	void refresh()
	{
		SailingView view = guide.getView();
		Stop stop = view == null || !guide.isGuiding() || !config.highlightPatch() ? null : view.stop;
		WorldPoint target = null;
		object = null;
		if (stop != null)
		{
			target = new WorldPoint(stop.spotX, stop.spotY, 0);
			object = stop.object < 0 ? null : Scenery.find(client, target, SEARCH_TILES, o -> o.getId() == stop.object);
			target = object == null ? target : object.getWorldLocation();
		}
		if (target == null ? arrow == null : target.equals(arrow))
		{
			return;
		}
		if (arrow != null && client.hasHintArrow() && arrow.equals(client.getHintArrowPoint()))
		{
			client.clearHintArrow();
		}
		arrow = target;
		if (target != null)
		{
			client.setHintArrow(target);
		}
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		SailingView view = guide.getView();
		if (view == null || view.stop == null || arrow == null || !guide.isGuiding())
		{
			return null;
		}
		LocalPoint middle = object == null ? LocalPoint.fromWorld(client, arrow) : object.getLocalLocation();
		if (middle == null)
		{
			return null;
		}
		Shape shape = object == null ? Perspective.getCanvasTileAreaPoly(client, middle, 1) : object.getClickbox();
		if (shape != null)
		{
			OverlayUtil.renderPolygon(graphics, shape, Sign.GOLD);
		}
		Point spot = Perspective.localToCanvas(client, middle, 0);
		if (spot != null)
		{
			Sign.draw(graphics, null, null, view.stop.title, spot.getX(), spot.getY());
		}
		return null;
	}
}
