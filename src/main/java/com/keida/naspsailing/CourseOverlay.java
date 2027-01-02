package com.keida.naspsailing;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Shape;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.WorldEntity;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/** Where the boat really is, a tick ahead of how it's drawn, and where it will be in a few ticks if it keeps going. */
class CourseOverlay extends Overlay
{
	private static final Color COLOR = new Color(120, 200, 255, 200);
	private static final int TICKS = 5;
	/** What the game sets while the player is steering. */
	private static final int STEERING = 2;

	private final Client client;
	private final SailingConfig config;

	@Inject
	CourseOverlay(Client client, SailingConfig config)
	{
		this.client = client;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		Player player = config.sailCourse() ? client.getLocalPlayer() : null;
		WorldEntity boat = player == null || player.getWorldView().isTopLevel() ? null : client.getTopLevelWorldView().worldEntities().byIndex(player.getWorldView().getId());
		LocalPoint now = boat == null ? null : boat.getTargetLocation();
		if (now == null)
		{
			return null;
		}
		Shape tile = Perspective.getCanvasTilePoly(client, now);
		if (tile != null)
		{
			OverlayUtil.renderPolygon(graphics, tile, COLOR);
		}
		if (client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_HELM_STATUS) != STEERING || client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_MOVE_MODE) == 0)
		{
			return null;
		}
		LocalPoint then = ahead(now, boat.getTargetOrientation(), client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_BASESPEED) * TICKS);
		Point from = Perspective.localToCanvas(client, now, 0);
		Point to = Perspective.localToCanvas(client, then, 0);
		if (from != null && to != null)
		{
			graphics.setColor(COLOR);
			graphics.setStroke(new BasicStroke(2));
			graphics.drawLine(from.getX(), from.getY(), to.getX(), to.getY());
		}
		return null;
	}

	/** @param orientation as the game has it: 2048 to a full turn, from south towards west */
	static LocalPoint ahead(LocalPoint from, int orientation, int distance)
	{
		double angle = Math.toRadians(270 - orientation * 360.0 / 2048);
		return from.plus((int) Math.round(Math.cos(angle) * distance), (int) Math.round(Math.sin(angle) * distance));
	}
}
