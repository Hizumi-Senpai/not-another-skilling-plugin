package com.keida.nasp;

import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.FarmingPack;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Shape;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.Tile;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/** Outlines the patch to work on, or the gardener once it's time to pay, and points the game's arrow at the patch. */
class GuideOverlay extends Overlay
{
	private static final Color GOLD = new Color(240, 200, 90);
	/** How far from the map icon's tile the patch itself can be. Fossil Island's three patches share one icon. */
	private static final int SEARCH_TILES = 20;

	private final Client client;
	private final NaspPlugin plugin;
	private final NaspConfig config;
	private GameObject patch;
	private WorldPoint arrow;

	@Inject
	GuideOverlay(Client client, NaspPlugin plugin, NaspConfig config)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	/** Finds the patch again and moves the arrow. Call on the client thread, once a tick is plenty. */
	void refresh()
	{
		RunView run = plugin.getRun();
		if (run == null || !config.highlightPatch())
		{
			patch = null;
			clearArrow();
			return;
		}
		patch = run.packing == null ? findPatch(run.stop) : null;
		if (run.packing != null && run.arrived)
		{
			clearArrow();
			return;
		}
		WorldPoint target = patch == null ? WayFinder.tile(run.stop) : patch.getWorldLocation();
		if (!target.equals(arrow))
		{
			client.setHintArrow(target);
			arrow = target;
		}
	}

	/** Takes the arrow away, unless something else has moved it since. */
	private void clearArrow()
	{
		if (arrow != null && client.hasHintArrow() && arrow.equals(client.getHintArrowPoint()))
		{
			client.clearHintArrow();
		}
		arrow = null;
	}

	/** Patches all change shape with a varbit, so the right one is the closest object that uses this patch's varbit. */
	private GameObject findPatch(Slot slot)
	{
		LocalPoint middle = LocalPoint.fromWorld(client, WayFinder.tile(slot));
		if (middle == null)
		{
			return null;
		}
		int varbit = FarmingPack.varbit(slot);
		Tile[][] tiles = client.getTopLevelWorldView().getScene().getTiles()[0];
		GameObject best = null;
		int bestDistance = Integer.MAX_VALUE;
		for (int x = Math.max(0, middle.getSceneX() - SEARCH_TILES); x <= Math.min(tiles.length - 1, middle.getSceneX() + SEARCH_TILES); x++)
		{
			for (int y = Math.max(0, middle.getSceneY() - SEARCH_TILES); y <= Math.min(tiles[x].length - 1, middle.getSceneY() + SEARCH_TILES); y++)
			{
				if (tiles[x][y] == null)
				{
					continue;
				}
				int distance = Math.max(Math.abs(x - middle.getSceneX()), Math.abs(y - middle.getSceneY()));
				for (GameObject object : tiles[x][y].getGameObjects())
				{
					if (object == null || distance >= bestDistance)
					{
						continue;
					}
					ObjectComposition shape = client.getObjectDefinition(object.getId());
					if (shape != null && shape.getVarbitId() == varbit)
					{
						best = object;
						bestDistance = distance;
					}
				}
			}
		}
		return best;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		RunView run = plugin.getRun();
		if (run == null || !config.highlightPatch())
		{
			return null;
		}
		if (run.step == RunGuide.Step.PAY && outlineGardener(graphics, run))
		{
			return null;
		}
		if (patch != null)
		{
			draw(graphics, patch.getClickbox(), patch.getCanvasTextLocation(graphics, run.todo, 100), run.todo);
			return null;
		}
		LocalPoint tile = LocalPoint.fromWorld(client, WayFinder.tile(run.stop));
		if (tile != null && run.packing == null)
		{
			draw(graphics, Perspective.getCanvasTilePoly(client, tile), null, run.todo);
		}
		return null;
	}

	private boolean outlineGardener(Graphics2D graphics, RunView run)
	{
		int gardener = FarmingPack.gardener(run.stop);
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			if (npc == null)
			{
				continue;
			}
			NPCComposition now = npc.getTransformedComposition();
			if (npc.getId() == gardener || (now != null && now.getId() == gardener))
			{
				draw(graphics, npc.getConvexHull(), npc.getCanvasTextLocation(graphics, run.todo, npc.getLogicalHeight() + 40), run.todo);
				return true;
			}
		}
		return false;
	}

	private static void draw(Graphics2D graphics, Shape shape, Point text, String label)
	{
		if (shape != null)
		{
			OverlayUtil.renderPolygon(graphics, shape, GOLD);
		}
		if (text != null)
		{
			OverlayUtil.renderTextLocation(graphics, text, label, GOLD);
		}
	}
}
