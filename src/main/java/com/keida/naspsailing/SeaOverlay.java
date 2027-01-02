package com.keida.naspsailing;

import com.keida.naspsailing.SailingView.Stop;
import com.keida.naspsailing.sailing.Chart;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Perspective;
import net.runelite.api.Skill;
import net.runelite.api.WorldEntity;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Marks what's on the water around the boat: rapids and lightning to stay out of, what to pick up and use in a trial,
 * shipwrecks to salvage, spots that can be charted in passing, and what there is to find at sea.
 */
class SeaOverlay extends Overlay
{
	private static final int IN_SIGHT = 40;
	/** A trial is over quickly, so everything that's loaded counts. */
	private static final int IN_TRIAL = 60;
	private static final Color DANGER = new Color(255, 70, 50);
	private static final Color GONE = new Color(150, 150, 150);
	private static final int FILL = 70;
	/** Most of this doesn't move, so there's no need to go over every tile around the boat every tick. */
	private static final int LOOK_TICKS = 3;

	/** How many tiles across the boat can be to pick up a crate, or to salvage a wreck. */
	private static final int CRATE_TILES = 5;
	private static final int WRECK_TILES = 15;
	/** How many tiles across a toad can be thrown from, and how close the boat is before that shows. */
	private static final int TOAD_TILES = 23;
	private static final int NEAR_TOAD = 25;
	/** The level for each kind of wreck. In the game's list, each is followed by what's left of it once it's empty. */
	private static final int[] WRECK_LEVELS = {15, 26, 35, 53, 64, 73, 80, 87};
	/** What the trial's own panel shows while there's rum aboard, and for rocks that already have a toad or the jubbly on them. */
	private static final int RUM = 7022;
	private static final int JUBBLY = 6998;
	private static final int TOAD = 6999;
	private static final int ROCKS = 7;
	private static final int NEXT_ROCK = ObjectID.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_2_PARENT - ObjectID.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_PARENT;
	private static final int SIGN_HEIGHT = 34;
	private static final String TOAD_SIGN = "Needs a toad";

	private static final class Mark
	{
		private final GameObject object;
		private final Color color;
		/** Tiles across, or 0 for just the ones it's on, or -1 to outline the thing itself. */
		private final int tiles;
		private final String text;

		private Mark(GameObject object, Color color, int tiles, String text)
		{
			this.object = object;
			this.color = color;
			this.tiles = tiles;
			this.text = text;
		}
	}

	private final Client client;
	private final SailingGuide guide;
	private final Deck deck;
	private final SailingConfig config;
	private final SpotAlert alert;
	private volatile List<Mark> marks = List.of();
	private volatile List<Chart> charts = List.of();
	private volatile List<NPC> finds = List.of();
	/** What the player is hunting for a bounty. */
	private volatile List<NPC> prey = List.of();
	private int ticks;

	@Inject
	SeaOverlay(Client client, SailingGuide guide, Deck deck, SailingConfig config, SpotAlert alert)
	{
		this.client = client;
		this.guide = guide;
		this.deck = deck;
		this.config = config;
		this.alert = alert;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	/** Looks around the boat. Call once a tick on the client thread. */
	void refresh()
	{
		boolean racing = client.getVarbitValue(VarbitID.SAILING_BT_IN_TRIAL) != 0;
		if (ticks++ % LOOK_TICKS != 0 && !racing)
		{
			return;
		}
		WorldPoint here = guide.isAboard() ? guide.where() : null;
		if (here == null)
		{
			marks = List.of();
			charts = List.of();
			finds = List.of();
			prey = List.of();
			return;
		}
		int helm = deck.getHelmTier();
		int level = client.getBoostedSkillLevel(Skill.SAILING);
		List<Mark> found = new ArrayList<>();
		for (GameObject object : Scenery.around(client, here, racing ? IN_TRIAL : IN_SIGHT, o -> isOurs(o.getId()) || (racing && config.sailRocks() && RaceLine.isRock(o.getId()))))
		{
			int id = object.getId();
			int kind = config.sailRapids() && isRapid(id) ? kind(object) : -1;
			if (kind > 0)
			{
				found.add(new Mark(object, isSafe(kind, helm) ? Ui.GREEN : DANGER, 0, null));
			}
			else if (config.sailTrialMarks() && racing)
			{
				Mark mark = isCrate(id) ? isThere(client, object) ? new Mark(object, Ui.GOLD, CRATE_TILES, null) : null : target(object);
				if (mark != null)
				{
					found.add(mark);
				}
				if (mark != null && TOAD_SIGN.equals(mark.text) && object.getWorldLocation().distanceTo(here) <= NEAR_TOAD)
				{
					found.add(new Mark(object, Ui.GOLD, TOAD_TILES, null));
				}
				if (mark == null && config.sailRocks() && RaceLine.isRock(id))
				{
					found.add(new Mark(object, DANGER, -1, null));
				}
			}
			else if (config.sailSalvaging() && wreckLevel(id) <= level)
			{
				found.add(new Mark(object, isEmpty(id) ? GONE : Ui.GREEN, WRECK_TILES, null));
			}
		}
		if (racing && config.sailTrialMarks())
		{
			// The rum is on ships of its own.
			for (WorldEntity ship : client.getTopLevelWorldView().worldEntities())
			{
				WorldView deck = ship == null ? null : ship.getWorldView();
				if (deck != null && deck.getScene() != null)
				{
					Scenery.all(deck, o -> isRum(o.getId())).stream().map(this::target).filter(m -> m != null).forEach(found::add);
				}
			}
		}
		marks = found;
		List<NPC> out = new ArrayList<>();
		if (!racing && config.sailFinds())
		{
			for (NPC npc : client.getTopLevelWorldView().npcs())
			{
				String todo = npc == null ? null : find(npc.getId());
				if (todo != null)
				{
					out.add(npc);
					if (!finds.contains(npc))
					{
						alert.say("Something's out there!", todo);
					}
				}
			}
		}
		finds = out;
		List<NPC> game = new ArrayList<>();
		if (!racing && !guide.getHunts().isEmpty())
		{
			for (NPC npc : client.getTopLevelWorldView().npcs())
			{
				if (npc != null && hunt(npc.getId()) != null)
				{
					game.add(npc);
				}
			}
		}
		prey = game;
		// The one the player is being led to has a sign of its own.
		Stop stop = guide.isGuiding() && guide.getView() != null ? guide.getView().stop : null;
		charts = racing || !config.sailCharting() ? List.of() : guide.getOpenCharts().stream()
			.filter(c -> (stop == null || stop.chart == null || c.getVarbit() != stop.chart.getVarbit()) && new WorldPoint(c.getX(), c.getY(), 0).distanceTo(here) <= IN_SIGHT).collect(Collectors.toList());
	}

	/** What to do with someone or something that turns up at sea now and then, or null for anyone else. */
	static String find(int npc)
	{
		if (npc >= NpcID.SAILING_CHANCE_ENCOUNTERS_RESCUE_MAN1_ADRIFT && npc <= NpcID.SAILING_CHANCE_ENCOUNTERS_RESCUE_DOG1_ADRIFT)
		{
			// Each is followed by the same one as a passenger.
			return (npc - NpcID.SAILING_CHANCE_ENCOUNTERS_RESCUE_MAN1_ADRIFT) % 2 == 0 ? "Pick up the castaway" : null;
		}
		if (npc >= NpcID.SAILING_CHANCE_ENCOUNTER_LOST_GOODS_WOOD && npc <= NpcID.SAILING_CHANCE_ENCOUNTER_LOST_GOODS_CASKET_MASTER)
		{
			return npc >= NpcID.SAILING_CHANCE_ENCOUNTER_LOST_GOODS_CASKET_BEGINNER ? "Pick up the clue casket" : "Pick up the lost crate";
		}
		return npc == NpcID.SAILING_CHANCE_ENCOUNTERS_GLOW ? "Sail over the glow" : npc == NpcID.SAILING_CHANCE_ENCOUNTERS_CLAM_OPEN ? "Feed the giant clam"
			: npc == NpcID.SAILING_CHANCE_ENCOUNTERS_CLAM_PEARL ? "Take the clam's pearl" : npc == NpcID.SAILING_CHANCE_ENCOUNTER_CLUE_TURTLE ? "Get the turtle's clue"
			: npc == NpcID.SAILING_CHANCE_ENCOUNTERS_OCEAN_MAN ? "Talk to the Ocean Man" : null;
	}

	/** What to do with an animal the player has a bounty for, or null for any other. */
	private String hunt(int npc)
	{
		return guide.getHunts().entrySet().stream().filter(h -> h.getValue() > 0 && (h.getKey().getAlive() == npc || h.getKey().getDead() == npc)).findFirst()
			.map(h -> h.getKey().getDead() == npc ? "Take what it dropped" : h.getValue() + " to go").orElse(null);
	}

	private static boolean isRum(int id)
	{
		return id == ObjectID.SAILING_BT_TEMPOR_TANTRUM_SOUTH_LOC_PARENT || id == ObjectID.SAILING_BT_TEMPOR_TANTRUM_NORTH_LOC_PARENT;
	}

	private static boolean isOurs(int id)
	{
		return isRapid(id) || wreckLevel(id) < Integer.MAX_VALUE
			|| (id >= ObjectID.SAILING_BT_GWENITH_GLIDE_COLLECTABLE_1 && id <= ObjectID.SAILING_BT_TEMPOR_TANTRUM_COLLECTABLE_36);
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
		ObjectComposition now = Scenery.turned(client, object.getId());
		return now != null && now.getId() >= ObjectID.SAILING_RAPIDS && now.getId() <= ObjectID.SAILING_RAPIDS_DEADLY ? now.getId() : -1;
	}

	/** @param helm from 0 for wood and bronze, then iron, steel, mithril, adamant, rune and dragon, or -1 if it isn't known */
	static boolean isSafe(int rapid, int helm)
	{
		int needed = rapid == ObjectID.SAILING_RAPIDS ? 1 : rapid == ObjectID.SAILING_RAPIDS_STRONG ? 3 : rapid == ObjectID.SAILING_RAPIDS_POWERFUL ? 5 : 6;
		return helm >= needed;
	}

	/** Whether this is a crate to pick up in one of the trials. */
	static boolean isCrate(int id)
	{
		return (id >= ObjectID.SAILING_BT_GWENITH_GLIDE_COLLECTABLE_1 && id <= ObjectID.SAILING_BT_GWENITH_GLIDE_COLLECTABLE_96)
			|| (id >= ObjectID.SAILING_BT_JUBBLY_JIVE_COLLECTABLE_1 && id <= ObjectID.SAILING_BT_JUBBLY_JIVE_COLLECTABLE_56)
			|| (id >= ObjectID.SAILING_BT_TEMPOR_TANTRUM_COLLECTABLE_1 && id <= ObjectID.SAILING_BT_TEMPOR_TANTRUM_COLLECTABLE_36);
	}

	/** Crates that have been picked up turn into nothing, or into something other than supplies. */
	static boolean isThere(Client client, GameObject object)
	{
		ObjectComposition now = Scenery.turned(client, object.getId());
		return now != null && (now.getId() == ObjectID.SAILING_BT_TEMPOR_TANTRUM_COLLECTABLE_SUPPLIES || now.getId() == ObjectID.SAILING_BT_JUBBLY_JIVE_COLLECTABLE_SUPPLIES
			|| now.getId() == ObjectID.SAILING_BT_GWENITH_GLIDE_COLLECTABLE_SUPPLIES);
	}

	/** The level a wreck takes, or more than anyone has if it isn't one. */
	static int wreckLevel(int id)
	{
		return id < ObjectID.SAILING_SMALL_SHIPWRECK || id > ObjectID.SAILING_MERCHANT_SHIPWRECK_STUMP ? Integer.MAX_VALUE
			: WRECK_LEVELS[(id - ObjectID.SAILING_SMALL_SHIPWRECK) / 2];
	}

	static boolean isEmpty(int wreck)
	{
		return (wreck - ObjectID.SAILING_SMALL_SHIPWRECK) % 2 == 1;
	}

	/** Where to go for rum or with it in Tempor Tantrum, and the rocks that still need a toad in Jubbly Jive, or null for anything else. */
	private Mark target(GameObject object)
	{
		int id = object.getId();
		if (isRum(id))
		{
			Widget panel = client.getWidget(InterfaceID.SailingBtHud.BT_PARTIAL_GFX);
			boolean rum = panel != null && panel.getSpriteId() == RUM;
			return rum != (id == ObjectID.SAILING_BT_TEMPOR_TANTRUM_NORTH_LOC_PARENT) ? null : new Mark(object, Ui.GOLD, -1, rum ? "Drop off the rum" : "Get rum");
		}
		int rock = (id - ObjectID.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_PARENT) / NEXT_ROCK + 1;
		if (id != ObjectID.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_PARENT + (rock - 1) * NEXT_ROCK || rock < 1 || rock > ROCKS)
		{
			return null;
		}
		Widget panel = client.getWidget(InterfaceID.SailingBtHud.BT_MIDDLE_CONTENT);
		int now = sprite(panel, rock);
		// With one jubbly to go, the rocks it has passed don't matter any more.
		return now < 0 || now == JUBBLY || now == TOAD || (isLast() && rock <= jubbly(panel)) ? null : new Mark(object, Ui.GOLD, -1, TOAD_SIGN);
	}

	private static int sprite(Widget panel, int child)
	{
		Widget part = panel == null ? null : panel.getChild(child);
		return part == null ? -1 : part.getSpriteId();
	}

	/** The rock the jubbly is at, or -1. */
	private static int jubbly(Widget panel)
	{
		for (int i = 0; i <= ROCKS; i++)
		{
			if (sprite(panel, i) == JUBBLY)
			{
				return i;
			}
		}
		return -1;
	}

	private boolean isLast()
	{
		Widget progress = client.getWidget(InterfaceID.SailingBtHud.BT_TRACKER_PROGRESS);
		return progress != null && isLast(progress.getText());
	}

	/** @param progress such as "2 / 3 Jubblies lured" */
	static boolean isLast(String progress)
	{
		String[] parts = progress == null ? new String[0] : progress.split("\\D+");
		return parts.length > 1 && parts[0].matches("\\d{1,4}") && parts[1].matches("\\d{1,4}") && Integer.parseInt(parts[1]) - Integer.parseInt(parts[0]) == 1;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		for (Mark mark : marks)
		{
			LocalPoint middle = mark.object.getLocalLocation();
			draw(graphics, mark.tiles < 0 ? mark.object.getConvexHull() : mark.tiles == 0 ? mark.object.getCanvasTilePoly()
				: Perspective.getCanvasTileAreaPoly(client, middle, mark.tiles), mark.color, mark.tiles == 0, mark.text);
		}
		for (Chart chart : charts)
		{
			LocalPoint middle = LocalPoint.fromWorld(client, new WorldPoint(chart.getX(), chart.getY(), 0));
			draw(graphics, middle == null ? null : Perspective.getCanvasTileAreaPoly(client, middle, 1), Ui.GREEN, false, chart.getKind());
		}
		for (NPC find : finds)
		{
			draw(graphics, find.getConvexHull(), Ui.GREEN, false, find(find.getId()));
		}
		for (NPC npc : prey)
		{
			draw(graphics, npc.getConvexHull(), Ui.GOLD, false, hunt(npc.getId()));
		}
		if (config.sailRapids() && guide.isAboard())
		{
			for (NPC npc : client.getTopLevelWorldView().npcs())
			{
				if (npc != null && npc.getId() == NpcID.SAILING_SEA_STORMY_CLOUD && isStriking(npc.getAnimation()))
				{
					draw(graphics, npc.getConvexHull(), DANGER, true, null);
				}
			}
		}
		return null;
	}

	/** Whether a storm cloud is about to strike, going by how it moves. */
	private static boolean isStriking(int animation)
	{
		return animation == AnimationID.TEMPOROSS_LIGHTNING_CLOUD_CHARGING_IDLE || animation == AnimationID.SAILING_LIGHTNING_CLOUD_ATTACK;
	}

	private static void draw(Graphics2D graphics, Shape shape, Color color, boolean fill, String text)
	{
		if (shape == null)
		{
			return;
		}
		if (fill)
		{
			graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), FILL));
			graphics.fill(shape);
		}
		graphics.setColor(color);
		graphics.setStroke(new BasicStroke(2));
		graphics.draw(shape);
		if (text != null)
		{
			Rectangle bounds = shape.getBounds();
			Sign.drawAt(graphics, text, (int) bounds.getCenterX(), bounds.y - SIGN_HEIGHT);
		}
	}
}
