package com.keida.nasp;

import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.Teleport;
import com.keida.nasp.hunter.BirdHouses;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Locale;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.TileObject;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.NpcID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/** Outlines the patch to work on, or the gardener when it's time to pay, with an arrow and a sign saying what to use. */
class GuideOverlay extends Overlay
{
	/** How far from the map icon's tile the patch itself can be. Fossil Island's three patches share one icon. */
	private static final int SEARCH_TILES = 20;
	private static final int DOOR_TILES = 5;
	private static final int BANK_TILES = 10;
	static final String LEPRECHAUN = "Tool leprechaun";
	/** How close to where a boat leaves to look for the way on or off it. */
	private static final int DOCK_TILES = 12;

	private final Client client;
	private final ItemManager itemManager;
	private final NaspPlugin plugin;
	private final NaspConfig config;
	private GameObject patch;
	private NPC gardener;
	/** Who or what to use for the next jump on the way, if they're in sight. */
	private NPC guide;
	private TileObject door;
	/** What to say about them. */
	private String saying;
	/** Doors, stairs and the like in between. */
	private final NextClick between;
	/** Whether one of those is the next thing to click. */
	private boolean first;
	/** What our arrow points at: a tile or a gardener. */
	private WorldPoint arrow;
	private NPC arrowNpc;

	private TileObject inside;
	private Hop insideFor;

	@Inject
	GuideOverlay(Client client, ItemManager itemManager, NaspPlugin plugin, NaspConfig config)
	{
		this.client = client;
		this.itemManager = itemManager;
		this.plugin = plugin;
		this.config = config;
		between = new NextClick(client);
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	/** Who to click at the patch right now, or null if they aren't in sight. */
	NPC getGardener()
	{
		return gardener;
	}

	/** Finds the patch and gardener again and moves the arrow. Call on the client thread, once a tick is plenty. */
	void refresh()
	{
		RunView run = plugin.getRun();
		between.refresh(run == null || run.arrived || !config.highlightPatch() ? List.of() : plugin.getShortClicks());
		if (run == null || !config.highlightPatch())
		{
			first = false;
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
		if (plugin.getPoolGuide().getPool() != null)
		{
			guide = null;
			door = plugin.getPoolGuide().getPool();
			saying = "Drink here first";
		}
		if (door == null && guide == null && !run.arrived)
		{
			// The crew of some boats is on deck, where they can't be seen from the dock.
			Player player = client.getLocalPlayer();
			WorldPoint here = player == null || client.getTopLevelWorldView().isInstance() ? null : player.getWorldLocation();
			boolean aboard = here != null && here.getPlane() > 0;
			boolean boarding = here != null && !aboard && clickable && here.distanceTo2D(next.from) <= DOCK_TILES;
			door = aboard || boarding ? Scenery.findGangplank(client, boarding ? next.from : here, DOCK_TILES) : null;
			saying = door == null ? saying : aboard ? "Leave the ship" : "Board the ship";
		}
		boolean banking = run.packing != null || run.isFetching();
		if (banking && next == null && door == null && !plugin.isBankOpen())
		{
			boolean buying = run.packing != null && run.packing.getStep() == Packing.Step.BUY;
			Player player = client.getLocalPlayer();
			WorldPoint bank = run.packing != null || player == null ? WayFinder.tile(run.stop) : Teleport.areaOf(run.stop).equals(Teleport.areaOf(CropPack.JANE)) ? WayFinder.tile(Banks.GUILD) : player.getWorldLocation();
			guide = Scenery.findTeller(client, bank, BANK_TILES, buying ? "Exchange" : "Bank");
			door = guide != null || buying ? null : Scenery.findBank(client, bank, BANK_TILES);
			saying = buying ? "Buy what's missing here" : run.isFetching() ? "Get " + run.getUseName().toLowerCase(Locale.ENGLISH) + " here" : "Open your bank";
		}
		patch = banking ? null : findPatch(run.stop);
		gardener = banking ? null : findPerson(run);
		if (banking && (run.arrived || run.isFetching()) && guide == null && door == null)
		{
			clearArrow();
			return;
		}
		first = between.isFirst(next);
		if (first)
		{
			point(between.getPlace());
			return;
		}
		NPC person = guide != null ? guide : gardener;
		if (guide == null && plugin.isHerbFirst())
		{
			clearArrow();
			return;
		}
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
		point(door != null ? door.getWorldLocation() : patch == null ? WayFinder.tile(run.stop) : patch.getWorldLocation());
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

	/** Whoever to talk to for this step, or null if it isn't that kind of step. */
	private NPC findPerson(RunView run)
	{
		if (run.isAtLeprechaun())
		{
			return Scenery.findNamed(client, WayFinder.tile(run.stop), n -> n.equalsIgnoreCase(LEPRECHAUN));
		}
		if (run.step == RunGuide.Step.PAY || (run.step == RunGuide.Step.CLEAR && run.use != null && !run.fetching))
		{
			int id = FarmingPack.gardener(run.stop);
			return id <= 0 ? null : Scenery.findGardener(client, id, WayFinder.tile(run.stop));
		}
		if (run.isBuyingSeeds())
		{
			return Scenery.findNpc(client, NpcID.KEBOS_SEED_MERCHANT, null);
		}
		if (run.seller != null)
		{
			return Scenery.findFarmer(client, WayFinder.tile(run.stop));
		}
		if (run.step == RunGuide.Step.TALK)
		{
			return CropPack.JANE_IDS.stream().map(id -> Scenery.findNpc(client, id, null)).filter(n -> n != null).findFirst().orElse(null);
		}
		return null;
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
		return Scenery.find(client, WayFinder.tile(slot), SEARCH_TILES, object ->
		{
			ObjectComposition shape = client.getObjectDefinition(object.getId());
			return shape != null && (house ? shape.getVarPlayerId() : shape.getVarbitId()) == varbit;
		});
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		GameObject station = plugin.getMaking().getStation();
		if (station != null && config.highlightPatch())
		{
			outline(graphics, station.getClickbox());
			Point spot = Perspective.localToCanvas(client, station.getLocalLocation(), 0);
			if (spot != null)
			{
				Sign.draw(graphics, null, null, plugin.getMaking().getView().now().recipe.getName(), spot.getX(), spot.getY());
			}
			return null;
		}
		RunView run = plugin.getRun();
		if (run == null || !config.highlightPatch())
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
				Sign.draw(graphics, null, null, plugin.getStaffToWield() != null ? "Wield your staff first" : saying, spot.getX(), spot.getY());
			}
			return null;
		}
		if (run.packing != null || run.isFetching())
		{
			return null;
		}
		if (gardener != null)
		{
			if (!plugin.isHerbFirst())
			{
				outline(graphics, gardener.getConvexHull());
			}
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
		List<Visit.Step> steps = plugin.getVisit();
		if (!steps.isEmpty())
		{
			// Once his window is open, they're above that.
			if (steps.get(0).spot == 0)
			{
				Sign.steps(graphics, steps, plugin.getVisitNumber(), plugin.getVisitStep(), spot.getX(), spot.getY() - Sign.LIFT);
			}
			return;
		}
		boolean using = run.isNaming();
		BufferedImage icon = using ? itemManager.getImage(run.use.getItemId()) : null;
		Sign.draw(graphics, icon, using ? run.getUseName() : null, run.getSign(), spot.getX(), spot.getY());
	}

	private static void outline(Graphics2D graphics, Shape shape)
	{
		if (shape != null)
		{
			OverlayUtil.renderPolygon(graphics, shape, Sign.GOLD);
		}
	}
}
