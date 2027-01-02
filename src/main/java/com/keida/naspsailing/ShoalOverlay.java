package com.keida.naspsailing;

import com.keida.naspsailing.sailing.Shoal;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.WorldEntity;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * For trawling: outlines the closest shoal and says how deep it is, what to do with the net and when it will move on. How to tell is from
 * the Deep Sea Trawling plugin.
 */
class ShoalOverlay extends Overlay
{
	private static final String[] FISH = {"Giant krill", "Haddock", "Yellowfin", "Halibut", "Bluefin", "Marlin", "Shimmering shoal", "Glistening shoal", "Vibrant shoal"};
	private static final String[] DEPTHS = {"", "shallow", "moderate", "deep"};
	private static final int[] NETS = {VarbitID.SAILING_SIDEPANEL_BOAT_TRAWLING_NET_0_DEPTH, VarbitID.SAILING_SIDEPANEL_BOAT_TRAWLING_NET_1_DEPTH};
	private static final int[] FITTED = {VarbitID.SAILING_SIDEPANEL_BOAT_TRAWLING_NET_0_HOTSPOT_ID, VarbitID.SAILING_SIDEPANEL_BOAT_TRAWLING_NET_1_HOTSPOT_ID};
	private static final double TICK = 0.6;
	private static final int SIGN_HEIGHT = 34;

	private final Client client;
	private final SailingGuide guide;
	private final SailingConfig config;
	private volatile GameObject shoal;
	private volatile String fish;
	private volatile String todo;
	private LocalPoint last;
	private int still;

	@Inject
	ShoalOverlay(Client client, SailingGuide guide, SailingConfig config)
	{
		this.client = client;
		this.guide = guide;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	/** Looks for the closest shoal. Call once a tick on the client thread. */
	void refresh()
	{
		WorldPoint here = config.sailTrawling() && guide.isAboard() ? guide.where() : null;
		WorldEntity closest = null;
		GameObject best = null;
		int least = Integer.MAX_VALUE;
		for (WorldEntity entity : here == null ? List.<WorldEntity>of() : client.getTopLevelWorldView().worldEntities())
		{
			WorldView view = entity == null ? null : entity.getWorldView();
			int away = view == null || view.getScene() == null ? least : WorldPoint.fromLocal(client, entity.getLocalLocation()).distanceTo(here);
			GameObject fish = away >= least ? null : Scenery.all(view, o -> isShoal(o.getId())).stream().findFirst().orElse(null);
			if (fish != null)
			{
				closest = entity;
				best = fish;
				least = away;
			}
		}
		shoal = best;
		if (best == null)
		{
			last = null;
			return;
		}
		LocalPoint now = closest.getLocalLocation();
		still = now.equals(last) ? still + 1 : 0;
		last = now;
		fish = FISH[best.getId() - ObjectID.SAILING_SHOAL_CLICKBOX_GIANT_KRILL];
		int depth = depth(closest.getWorldView());
		int stays = still < 2 ? 0 : Shoal.ticks(fish) - still;
		todo = (depth > 0 ? DEPTHS[depth] + ". " + net(depth) : "") + (stays > 0 ? " Moves in " + Math.round(stays * TICK) + " s" : "");
	}

	static boolean isShoal(int id)
	{
		return id >= ObjectID.SAILING_SHOAL_CLICKBOX_GIANT_KRILL && id <= ObjectID.SAILING_SHOAL_CLICKBOX_VIBRANT;
	}

	/** From 1 for shallow to 3 for deep, or 0 if it doesn't show. */
	private static int depth(WorldView view)
	{
		for (NPC npc : view.npcs())
		{
			if (npc != null && npc.getId() == NpcID.SAILING_SHOAL_RIPPLES)
			{
				int moving = npc.getAnimation();
				return moving >= AnimationID.DEEP_SEA_TRAWLING_SHOAL_SHALLOW && moving <= AnimationID.DEEP_SEA_TRAWLING_SHOAL_DEEP_NOSOUND
					? (moving - AnimationID.DEEP_SEA_TRAWLING_SHOAL_SHALLOW) % 3 + 1 : 0;
			}
		}
		return 0;
	}

	/** What to do so the nets are as deep as the shoal. */
	private String net(int depth)
	{
		for (int i = 0; i < NETS.length; i++)
		{
			int now = client.getVarbitValue(NETS[i]);
			if (client.getVarbitValue(FITTED[i]) != 0 && now != depth)
			{
				return now < depth ? "Lower your net." : "Raise your net.";
			}
		}
		return "Your net is right.";
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		GameObject now = shoal;
		Shape shape = now == null ? null : now.getClickbox();
		if (shape == null)
		{
			return null;
		}
		boolean right = todo.contains("right");
		Color color = right ? Ui.GREEN : Sign.GOLD;
		graphics.setColor(color);
		graphics.setStroke(new BasicStroke(2));
		graphics.draw(shape);
		Rectangle bounds = shape.getBounds();
		Point top = new Point((int) bounds.getCenterX(), bounds.y - SIGN_HEIGHT);
		Sign.drawAt(graphics, fish + (todo.isEmpty() ? "" : ", " + todo), top.x, top.y);
		return null;
	}
}
