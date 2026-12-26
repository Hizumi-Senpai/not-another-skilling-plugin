package com.keida.nasp;

import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.FarmingPack;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.image.BufferedImage;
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
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/** Outlines the patch to work on, or the gardener once it's time to pay, with an arrow and a sign saying what to use. */
class GuideOverlay extends Overlay
{
	/** How far from the map icon's tile the patch itself can be. Fossil Island's three patches share one icon. */
	private static final int SEARCH_TILES = 20;

	private final Client client;
	private final ItemManager itemManager;
	private final NaspPlugin plugin;
	private final NaspConfig config;
	private GameObject patch;
	private NPC gardener;
	/** What our arrow points at: a tile or a gardener. */
	private WorldPoint arrow;
	private NPC arrowNpc;

	@Inject
	GuideOverlay(Client client, ItemManager itemManager, NaspPlugin plugin, NaspConfig config)
	{
		this.client = client;
		this.itemManager = itemManager;
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	/** Finds the patch and gardener again and moves the arrow. Call on the client thread, once a tick is plenty. */
	void refresh()
	{
		RunView run = plugin.getRun();
		if (run == null || !config.highlightPatch())
		{
			patch = null;
			gardener = null;
			clearArrow();
			return;
		}
		patch = run.packing == null ? findPatch(run.stop) : null;
		gardener = run.packing == null && run.step == RunGuide.Step.PAY ? findGardener(run.stop) : null;
		if (run.packing != null && run.arrived)
		{
			clearArrow();
			return;
		}
		if (gardener != null)
		{
			if (gardener != arrowNpc)
			{
				clearArrow();
				client.setHintArrow(gardener);
				arrowNpc = gardener;
			}
			return;
		}
		WorldPoint target = patch == null ? WayFinder.tile(run.stop) : patch.getWorldLocation();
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

	private NPC findGardener(Slot slot)
	{
		int id = FarmingPack.gardener(slot);
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			if (npc == null)
			{
				continue;
			}
			NPCComposition now = npc.getTransformedComposition();
			if (npc.getId() == id || (now != null && now.getId() == id))
			{
				return npc;
			}
		}
		return null;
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
		if (run == null || run.packing != null || !config.highlightPatch())
		{
			return null;
		}
		if (gardener != null && run.step == RunGuide.Step.PAY)
		{
			outline(graphics, gardener.getConvexHull());
			sign(graphics, run, Perspective.localToCanvas(client, gardener.getLocalLocation(), 0, gardener.getLogicalHeight()));
			return null;
		}
		LocalPoint middle = patch == null ? LocalPoint.fromWorld(client, WayFinder.tile(run.stop)) : patch.getLocalLocation();
		if (middle != null)
		{
			// The ground the patch covers, and not its model, which for bare soil is too flat to outline.
			outline(graphics, Perspective.getCanvasTileAreaPoly(client, middle, patch == null ? 1 : patch.sizeX()));
			sign(graphics, run, Perspective.localToCanvas(client, middle, 0));
		}
		return null;
	}

	private void sign(Graphics2D graphics, RunView run, Point spot)
	{
		if (spot == null)
		{
			return;
		}
		BufferedImage icon = run.use == null ? null : itemManager.getImage(run.use.getItemId());
		Sign.draw(graphics, icon, run.getUseName(), run.step.getLabel(), spot.getX(), spot.getY());
	}

	private static void outline(Graphics2D graphics, Shape shape)
	{
		if (shape != null)
		{
			OverlayUtil.renderPolygon(graphics, shape, Sign.GOLD);
		}
	}
}
