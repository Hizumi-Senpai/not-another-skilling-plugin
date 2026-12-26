package com.keida.nasp;

import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.hunter.BirdHouses;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.function.Predicate;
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
	private static final int GUIDE_TILES = 15;
	private static final int DOOR_TILES = 5;

	private final Client client;
	private final ItemManager itemManager;
	private final NaspPlugin plugin;
	private final NaspConfig config;
	private GameObject patch;
	private NPC gardener;
	/** Who or what to use for the next jump on the way, if they're in sight. */
	private NPC guide;
	private GameObject door;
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
			guide = null;
			door = null;
			clearArrow();
			return;
		}
		// On the way, whoever or whatever to use next comes before the patch.
		Hop next = run.arrived ? null : run.next;
		boolean clickable = next != null && next.id > 0 && next.from != null;
		guide = clickable ? findNpc(next.id, next.from) : null;
		door = clickable && guide == null ? findObject(next.from, DOOR_TILES, o -> isObject(o, next.id)) : null;
		patch = run.packing == null ? findPatch(run.stop) : null;
		gardener = run.packing == null ? findPerson(run) : null;
		if (run.packing != null && run.arrived)
		{
			clearArrow();
			return;
		}
		NPC person = guide != null ? guide : gardener;
		if (person != null)
		{
			if (person != arrowNpc)
			{
				clearArrow();
				client.setHintArrow(person);
				arrowNpc = person;
			}
			return;
		}
		WorldPoint target = door != null ? door.getWorldLocation() : patch == null ? WayFinder.tile(run.stop) : patch.getWorldLocation();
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

	/** Whoever to talk to for this step, or null if it isn't that kind of step. */
	private NPC findPerson(RunView run)
	{
		if (run.step == RunGuide.Step.PAY)
		{
			return findNpc(FarmingPack.gardener(run.stop), null);
		}
		if (run.step == RunGuide.Step.TALK)
		{
			return CropPack.JANE_IDS.stream().map(id -> findNpc(id, null)).filter(n -> n != null).findFirst().orElse(null);
		}
		return null;
	}

	/** @param near only count one around here, or null for anywhere in sight */
	private NPC findNpc(int id, WorldPoint near)
	{
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			if (npc == null || (near != null && npc.getWorldLocation().distanceTo(near) > GUIDE_TILES))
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

	private boolean isObject(GameObject object, int id)
	{
		if (object.getId() == id)
		{
			return true;
		}
		ObjectComposition shape = client.getObjectDefinition(object.getId());
		ObjectComposition now = shape == null || shape.getImpostorIds() == null ? null : shape.getImpostor();
		return now != null && now.getId() == id;
	}

	/**
	 * Patches all change shape with a varbit, so the right one is the closest object that uses this patch's varbit.
	 * Bird houses do the same with a player variable.
	 */
	private GameObject findPatch(Slot slot)
	{
		if (slot.getKind().equals(CropPack.CONTRACT))
		{
			return null;
		}
		boolean house = slot.getKind().equals(BirdHouses.KIND);
		int varbit = FarmingPack.varbit(slot);
		return findObject(WayFinder.tile(slot), SEARCH_TILES, object ->
		{
			ObjectComposition shape = client.getObjectDefinition(object.getId());
			return shape != null && (house ? shape.getVarPlayerId() : shape.getVarbitId()) == varbit;
		});
	}

	/** The closest matching object around a tile, or null if there's none in sight. */
	private GameObject findObject(WorldPoint around, int range, Predicate<GameObject> matches)
	{
		LocalPoint middle = LocalPoint.fromWorld(client, around);
		if (middle == null)
		{
			return null;
		}
		Tile[][] tiles = client.getTopLevelWorldView().getScene().getTiles()[around.getPlane()];
		GameObject best = null;
		int bestDistance = Integer.MAX_VALUE;
		for (int x = Math.max(0, middle.getSceneX() - range); x <= Math.min(tiles.length - 1, middle.getSceneX() + range); x++)
		{
			for (int y = Math.max(0, middle.getSceneY() - range); y <= Math.min(tiles[x].length - 1, middle.getSceneY() + range); y++)
			{
				if (tiles[x][y] == null)
				{
					continue;
				}
				int distance = Math.max(Math.abs(x - middle.getSceneX()), Math.abs(y - middle.getSceneY()));
				for (GameObject object : tiles[x][y].getGameObjects())
				{
					if (object != null && distance < bestDistance && matches.test(object))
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
		if (guide != null && run.next != null)
		{
			outline(graphics, guide.getConvexHull());
			Point spot = Perspective.localToCanvas(client, guide.getLocalLocation(), 0, guide.getLogicalHeight());
			if (spot != null)
			{
				Sign.draw(graphics, null, null, run.next.label, spot.getX(), spot.getY());
			}
			return null;
		}
		if (door != null && run.next != null)
		{
			outline(graphics, door.getClickbox());
			Point spot = Perspective.localToCanvas(client, door.getLocalLocation(), 0);
			if (spot != null)
			{
				Sign.draw(graphics, null, null, run.next.label, spot.getX(), spot.getY());
			}
			return null;
		}
		if (run.packing != null)
		{
			return null;
		}
		if (gardener != null && (run.step == RunGuide.Step.PAY || run.step == RunGuide.Step.TALK))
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
