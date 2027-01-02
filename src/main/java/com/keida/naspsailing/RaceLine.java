package com.keida.naspsailing;

import com.keida.naspsailing.sailing.Method;
import com.keida.naspsailing.sailing.RaceProgress;
import com.keida.naspsailing.sailing.RaceProgress.Goal;
import com.keida.naspsailing.sailing.RaceSearch;
import com.keida.naspsailing.sailing.RaceSpot;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.CollisionData;
import net.runelite.api.CollisionDataFlag;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.WorldEntity;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.Text;

/**
 * Draws the line to sail in a Barracuda Trial. The routes, and how to tell from the game what's in the way and what's done, are
 * from the Barracuda Trials Pathfinder plugin.
 */
class RaceLine extends Overlay
{
	private static final Method[] TRIALS = {Method.TEMPOR, Method.JUBBLY, Method.GWENITH};
	private static final int[] STATES = {VarbitID.SAILING_BT_TEMPOR_TANTRUM_MASTER_STATE, VarbitID.SAILING_BT_JUBBLY_JIVE_MASTER_STATE,
		VarbitID.SAILING_BT_GWENITH_GLIDE_MASTER_STATE};
	private static final int RACING = 2;
	/** The picture of the rank on the trial's panel, for Swordfish. The others come right after it. */
	private static final int SWORDFISH = 7027;
	private static final int RANKS = 3;
	private static final int IN_SIGHT = 60;
	/** What's in the way mostly doesn't move. */
	private static final int LOOK_TICKS = 3;
	/** A crate only shows whether it's still there from this close. */
	private static final int CRATE_SHOWS = 7;
	/** How far the boat can be from the line before it's worked out again, and the same right after a new one. */
	private static final int OFF_LINE = 3;
	private static final int JOINING = 5;
	/** Tiles past a goal until it counts as missed. */
	private static final int MISSED = 4;
	/** How much of the line the boat can cover before it's next looked at. */
	private static final int STRETCH = 8;
	private static final int CLOUD_TILES = 3;
	/** How close to a good spot for saved up wind to say so, and how many ticks one burst of it takes. */
	private static final int GUST_TILES = 8;
	private static final int GUST_TICKS = 20;
	/** A cloud that's doing nothing, or fading. */
	private static final Set<Integer> HARMLESS = Set.of(-1, 8879);
	/** The clock going back this many seconds means the trial was started over. */
	private static final int STARTED_OVER = 5;
	/** Edges of what's loaded don't have the right terrain yet. */
	private static final int EDGE = 5;
	private static final int NEXT_ROCK = ObjectID.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_1_PARENT - ObjectID.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_0_PARENT;
	private static final int ROCKS = 8;
	/** The middle of the island in Tempor Tantrum, which has too little water around it to cut across. */
	private static final int[] ISLAND = {3009, 2820, 3057, 2873};
	/** Tiles the line starts ahead of the boat, and how many on each side go into rounding off its corners. */
	private static final int AHEAD = 2;
	private static final int SMOOTH = 2;
	private static final Color COLOR = new Color(120, 220, 90, 200);

	private final Client client;
	private final ClientThread clientThread;
	private final SailingGuide guide;
	private final Deck deck;
	private final SailingConfig config;
	private final ScheduledExecutorService executor;

	private Method trial;
	private int rank;
	private int seconds;
	private RaceProgress progress;
	/** What was seen in the way so far, which stays known for the next try. */
	private final BitSet solid = new BitSet();
	private final Set<Integer> boosts = new HashSet<>();
	private final boolean[] fed = new boolean[ROCKS];
	private int ticks;

	/** Counts lines asked for, so an old one can't replace a newer one. */
	private int request;
	private boolean searching;
	private List<Goal> goals = List.of();
	private volatile List<int[]> line = List.of();
	/** What was in the way when the line was made. */
	private BitSet known = new BitSet();
	private volatile int at;
	/** Where along the line the next goal is. Well past that without it being done, it was missed. */
	private int due;
	/** Where to let go of some saved up wind, or null, and when the player last did. */
	private volatile RaceSpot gust;
	private int released = -GUST_TICKS;
	/** How far the player got and how long that took, such as "2 / 3 Jubblies lured" and "1:24.60". Stays until the next race. */
	private volatile Map<String, String> times = Map.of();

	@Inject
	RaceLine(Client client, ClientThread clientThread, SailingGuide guide, Deck deck, SailingConfig config, ScheduledExecutorService executor)
	{
		this.client = client;
		this.clientThread = clientThread;
		this.guide = guide;
		this.deck = deck;
		this.config = config;
		this.executor = executor;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	/** Keeps up with the race. Call once a tick on the client thread. */
	void refresh()
	{
		Method now = config.sailTrialMarks() && guide.isAboard() ? current() : null;
		WorldPoint here = now == null ? null : guide.where();
		if (here == null)
		{
			stop();
			return;
		}
		if (now != trial)
		{
			solid.clear();
			boosts.clear();
			trial = now;
		}
		readRank();
		if (progress == null)
		{
			return;
		}
		if (ticks++ % LOOK_TICKS == 0)
		{
			look(here);
		}
		progress.collect(s -> s.distanceTo(here.getX(), here.getY()) <= CRATE_SHOWS && isGone(s));
		readRocks();
		progress.pass(here.getX(), here.getY());
		plan(here);
		readTime();
		RaceSpot next = goals.isEmpty() ? null : goals.get(0).getSpot();
		gust = next != null && next.getKind() == RaceSpot.GUST && next.distanceTo(here.getX(), here.getY()) <= GUST_TILES && ticks - released >= GUST_TICKS
			&& client.getVarbitValue(VarbitID.SAILING_SIDEPANEL_BOAT_WIND_CHARGES) > 0 ? next : null;
	}

	/** Notes the time whenever the panel says there's another part done. */
	private void readTime()
	{
		Widget far = client.getWidget(InterfaceID.SailingBtHud.BT_TRACKER_PROGRESS);
		Widget time = client.getWidget(InterfaceID.SailingBtHud.BT_CURRENT_TIME);
		String now = far == null || far.getText() == null ? "" : Text.removeTags(far.getText());
		if (time == null || !now.matches("[1-9].*") || times.containsKey(now))
		{
			return;
		}
		Map<String, String> more = new LinkedHashMap<>(times);
		more.put(now, Text.removeTags(time.getText()));
		times = more;
	}

	Map<String, String> getTimes()
	{
		return times;
	}

	/** Forgets the race, but not the water. */
	void stop()
	{
		request++;
		searching = false;
		progress = null;
		rank = 0;
		seconds = 0;
		goals = List.of();
		line = List.of();
		gust = null;
	}

	/** The trial that's going on, or null. */
	private Method current()
	{
		for (int i = 0; i < TRIALS.length; i++)
		{
			if (client.getVarbitValue(STATES[i]) == RACING)
			{
				return TRIALS[i];
			}
		}
		return null;
	}

	/** The panel shows which rank it's for. It can come up a moment after the start. */
	private void readRank()
	{
		Widget time = client.getWidget(InterfaceID.SailingBtHud.BT_CURRENT_TIME);
		int clock = time == null ? seconds : seconds(time.getText());
		if (progress != null && clock < seconds - STARTED_OVER)
		{
			stop();
		}
		seconds = clock;
		Widget picture = client.getWidget(InterfaceID.SailingBtHud.BT_RANK_GFX);
		int shown = picture == null || picture.isHidden() ? 0 : picture.getSpriteId() - SWORDFISH + 1;
		if (shown >= 1 && shown <= RANKS && shown != rank && (progress == null || !progress.isStarted()))
		{
			rank = shown;
			progress = new RaceProgress(RaceSpot.route(trial, rank));
			goals = List.of();
			times = Map.of();
			Arrays.fill(fed, true);
		}
	}

	/** @param clock such as "1:48.60" */
	static int seconds(String clock)
	{
		int seconds = 0;
		for (String part : (clock == null ? "" : clock).replaceAll("<[^>]*>|\\..*", "").trim().split(":"))
		{
			seconds = seconds * 60 + (part.matches("\\d{1,4}") ? Integer.parseInt(part) : 0);
		}
		return seconds;
	}

	/** Notes land, rocks, bad water and rapids. */
	private void look(WorldPoint here)
	{
		int helm = deck.getHelmTier();
		for (GameObject object : Scenery.around(client, here, IN_SIGHT, o -> isRock(o.getId()) || isBoost(o.getId())))
		{
			WorldPoint middle = object.getWorldLocation();
			// Without knowing the helm, assume it's good enough, since the trial doesn't start with one that isn't.
			if (isBoost(object.getId()) && (helm < 0 || SeaOverlay.isSafe(object.getId(), helm)))
			{
				boosts.add(RaceSearch.key(middle.getX(), middle.getY()));
				continue;
			}
			int minX = middle.getX() - object.sizeX() / 2;
			int minY = middle.getY() - object.sizeY() / 2;
			block(minX, minY, minX + object.sizeX() - 1, minY + object.sizeY() - 1);
		}
		if (trial == Method.TEMPOR)
		{
			block(ISLAND[0], ISLAND[1], ISLAND[2], ISLAND[3]);
		}
		WorldView world = client.getTopLevelWorldView();
		CollisionData[] maps = world.getCollisionMaps();
		int[][] flags = maps == null || maps[world.getPlane()] == null ? new int[0][] : maps[world.getPlane()].getFlags();
		for (int x = EDGE; x < flags.length - EDGE; x++)
		{
			for (int y = EDGE; y < flags[x].length - EDGE; y++)
			{
				if ((flags[x][y] & CollisionDataFlag.BLOCK_MOVEMENT_FLOOR) != 0)
				{
					solid.set(RaceSearch.key(world.getBaseX() + x, world.getBaseY() + y));
				}
			}
		}
	}

	private void block(int minX, int minY, int maxX, int maxY)
	{
		for (int x = minX; x <= maxX; x++)
		{
			solid.set(RaceSearch.key(x, minY), RaceSearch.key(x, maxY) + 1);
		}
	}

	private static boolean isBoost(int id)
	{
		return id >= ObjectID.SAILING_RAPIDS && id <= ObjectID.SAILING_RAPIDS_DEADLY;
	}

	static boolean isRock(int id)
	{
		return (id >= ObjectID.OCEAN_OUTCROP_ROCK01 && id <= ObjectID.OCEAN_OUTCROP_ROCK09)
			|| (id >= ObjectID.SAILING_FETID_POOL && id <= ObjectID.SAILING_FETID_POOL_3X3C)
			|| (id >= ObjectID.BOATS_CRYSTAL01_HULL01 && id <= ObjectID.BOATS_CRYSTAL01_OUTCROP05)
			|| (id >= ObjectID.ROCK_CRYSTAL02_FLECKED01 && id <= ObjectID.ROCK_CRYSTAL01_FLECKED05)
			|| id == ObjectID.SAILING_CHARTING_GENERIC_DESERT_TROUT || id == ObjectID.SAILING_CHARTING_GENERIC_LIGHTNING_ROD || id == ObjectID.SAILING_BARRACUDA_SHIPWRECK
			|| rock(id) >= 0;
	}

	/** Which of the rocks for toads this is, or -1. */
	private static int rock(int id)
	{
		int from = id - ObjectID.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_0_PARENT;
		return from >= 0 && from % NEXT_ROCK == 0 && from / NEXT_ROCK < ROCKS ? from / NEXT_ROCK : -1;
	}

	/** Whether a crate has been picked up: its place is still there, but there's nothing on it. */
	private boolean isGone(RaceSpot crate)
	{
		GameObject object = Scenery.find(client, new WorldPoint(crate.getX(), crate.getY(), 0), 0, o -> SeaOverlay.isCrate(o.getId()));
		return object != null && !SeaOverlay.isThere(client, object);
	}

	/** A rock changes when a toad lands on it, and changes back once the jubbly has eaten it. */
	private void readRocks()
	{
		for (int i = 0; trial == Method.JUBBLY && i < ROCKS; i++)
		{
			ObjectComposition now = Scenery.turned(client, ObjectID.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_0_PARENT + i * NEXT_ROCK);
			if (now == null)
			{
				continue;
			}
			boolean toad = now.getId() == ObjectID.SAILING_BT_JUBBLY_JIVE_PILLAR_CLICKBOX_0_NOOP + i * NEXT_ROCK;
			if (toad && !fed[i])
			{
				int rock = i;
				progress.finish(s -> s.getKind() == RaceSpot.ROCK && s.getNumber() == rock);
			}
			fed[i] = toad;
		}
	}

	/** Rum, toads and portals are only told in the chat. */
	void onChat(ChatMessage event)
	{
		if (progress == null || (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM))
		{
			return;
		}
		released = event.getMessage().contains("You release the wind mote") ? ticks : released;
		char kind = told(event.getMessage());
		if (kind != 0)
		{
			progress.finish(s -> s.getKind() == kind);
		}
	}

	/** What a message says was just done, or 0. */
	static char told(String message)
	{
		return message.contains("You collect the rum") ? RaceSpot.RUM : message.contains("You deliver the rum") ? RaceSpot.DELIVERY
			: message.contains("balloon toads. Time to lure") ? RaceSpot.TOADS : message.contains("through the portal") ? RaceSpot.PORTAL : 0;
	}

	/** Works out a new line when there's somewhere else to go, when the boat has left it, or when something got in the way. */
	private void plan(WorldPoint here)
	{
		List<Goal> next = progress.ahead();
		boolean moved = !next.equals(goals);
		BitSet bad = (BitSet) solid.clone();
		clouds(bad);
		List<int[]> now = line;
		at = closest(now, here, at);
		boolean lost = now.isEmpty() || at > due + MISSED || (at == now.size() - 1 && at > 0) || distance(now.get(at), here) > (at == 0 ? JOINING : OFF_LINE);
		if (next.isEmpty())
		{
			request++;
			searching = false;
			goals = next;
			line = List.of();
			return;
		}
		if (searching ? !moved : !moved && !lost && !isBlocked(now, bad))
		{
			return;
		}
		goals = next;
		searching = true;
		int number = ++request;
		int heading = heading();
		Set<Integer> rapids = new HashSet<>(boosts);
		boolean cutting = config.sailFast();
		executor.submit(() ->
		{
			List<int[]> found = new RaceSearch(bad, rapids, cutting).find(here.getX(), here.getY(), heading, next);
			clientThread.invokeLater(() ->
			{
				if (number == request)
				{
					searching = false;
					known = bad;
					at = 0;
					due = due(found, next);
					line = found;
				}
			});
		});
	}

	/** Storm clouds that are up to something, and the water around them. */
	private void clouds(BitSet bad)
	{
		for (NPC npc : client.getTopLevelWorldView().npcs())
		{
			if (npc == null || (npc.getId() != NpcID.SAILING_SEA_STORMY_CLOUD && npc.getId() != NpcID.SAILING_SEA_STORMY_LIGHTNING_STRIKE) || HARMLESS.contains(npc.getAnimation()))
			{
				continue;
			}
			WorldPoint middle = npc.getWorldLocation();
			for (int dx = -CLOUD_TILES; dx <= CLOUD_TILES; dx++)
			{
				int dy = (int) Math.sqrt(CLOUD_TILES * CLOUD_TILES - dx * dx);
				bad.set(RaceSearch.key(middle.getX() + dx, middle.getY() - dy), RaceSearch.key(middle.getX() + dx, middle.getY() + dy) + 1);
			}
		}
	}

	/** Whether something is in the way that wasn't when the line was made. There isn't always a way around. */
	private boolean isBlocked(List<int[]> now, BitSet bad)
	{
		return now.stream().skip(at).map(t -> RaceSearch.key(t[0], t[1])).anyMatch(k -> bad.get(k) && !known.get(k));
	}

	private static double distance(int[] tile, WorldPoint here)
	{
		return Math.max(Math.abs(tile[0] - here.getX()), Math.abs(tile[1] - here.getY()));
	}

	/** The first tile that's close enough to the next goal. */
	private static int due(List<int[]> line, List<Goal> goals)
	{
		RaceSpot spot = goals.stream().map(Goal::getSpot).filter(s -> !s.isHelper()).findFirst().orElse(goals.get(0).getSpot());
		int i = 0;
		while (i < line.size() && spot.distanceTo(line.get(i)[0], line.get(i)[1]) > spot.getReach())
		{
			i++;
		}
		return i;
	}

	/** How far along the line the boat is. A line can cross itself or come back close by, so only look a bit ahead. */
	static int closest(List<int[]> line, WorldPoint here, int from)
	{
		int best = Math.min(from, Math.max(0, line.size() - 1));
		for (int i = best; i < line.size() && i <= from + STRETCH; i++)
		{
			best = Math.hypot(line.get(i)[0] - here.getX(), line.get(i)[1] - here.getY()) < Math.hypot(line.get(best)[0] - here.getX(), line.get(best)[1] - here.getY()) ? i : best;
		}
		return best;
	}

	private WorldEntity boat()
	{
		Player player = client.getLocalPlayer();
		return player == null || player.getWorldView().isTopLevel() ? null : client.getTopLevelWorldView().worldEntities().byIndex(player.getWorldView().getId());
	}

	private int heading()
	{
		WorldEntity boat = boat();
		return boat == null ? -1 : RaceSearch.heading(boat.getTargetOrientation());
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		List<int[]> now = line;
		WorldEntity boat = now.isEmpty() ? null : boat();
		if (boat == null)
		{
			return null;
		}
		WorldView world = client.getTopLevelWorldView();
		List<Point> points = new ArrayList<>();
		points.add(Perspective.localToCanvas(client, boat.getLocalLocation(), world.getPlane()));
		for (int i = at + AHEAD; i < now.size(); i++)
		{
			LocalPoint tile = LocalPoint.fromWorld(world, now.get(i)[0], now.get(i)[1]);
			points.add(tile == null ? null : Perspective.localToCanvas(client, tile, world.getPlane()));
		}
		graphics.setColor(COLOR);
		graphics.setStroke(new BasicStroke(3, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		graphics.draw(smooth(points));
		RaceSpot windy = gust;
		LocalPoint there = windy == null ? null : LocalPoint.fromWorld(world, windy.getX(), windy.getY());
		Point spot = there == null ? null : Perspective.localToCanvas(client, there, world.getPlane());
		if (spot != null)
		{
			Sign.drawAt(graphics, "Release a wind mote", spot.getX(), spot.getY());
		}
		return null;
	}

	/** @param points on screen, with null for what's out of sight, where the line breaks off */
	static Path2D smooth(List<Point> points)
	{
		Path2D path = new Path2D.Double();
		boolean drawing = false;
		for (int i = 0; i < points.size(); i++)
		{
			if (points.get(i) == null)
			{
				drawing = false;
				continue;
			}
			// The same number on both sides, so the ends stay where they are.
			int reach = Math.min(SMOOTH, Math.min(i, points.size() - 1 - i));
			while (points.subList(i - reach, i + reach + 1).contains(null))
			{
				reach--;
			}
			double x = 0;
			double y = 0;
			for (Point point : points.subList(i - reach, i + reach + 1))
			{
				x += point.getX() / (reach * 2.0 + 1);
				y += point.getY() / (reach * 2.0 + 1);
			}
			if (drawing)
			{
				path.lineTo(x, y);
			}
			else
			{
				path.moveTo(x, y);
			}
			drawing = true;
		}
		return path;
	}
}
