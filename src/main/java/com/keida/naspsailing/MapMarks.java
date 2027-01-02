package com.keida.naspsailing;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;

/** Where the player's boats are and what's left to chart, on the world map. */
class MapMarks
{
	private static final int SIZE = 15;
	private static final int DOT = 7;
	/** The map doesn't have to be up to date to the second. */
	private static final int LOOK_TICKS = 10;

	private final WorldMapPointManager map;
	private final SailingGuide guide;
	private final SailingConfig config;
	private final Map<String, WorldMapPoint> shown = new HashMap<>();
	private final BufferedImage boat = boat();
	private final BufferedImage dot = dot();
	private int ticks;

	@Inject
	MapMarks(WorldMapPointManager map, SailingGuide guide, SailingConfig config)
	{
		this.map = map;
		this.guide = guide;
		this.config = config;
	}

	/** Call once a tick on the client thread. */
	void refresh()
	{
		if (ticks++ % LOOK_TICKS != 0)
		{
			return;
		}
		Map<String, WorldMapPoint> now = new HashMap<>();
		if (config.sailMap())
		{
			guide.boats().stream().filter(b -> b.getDock() != null).forEach(b -> add(now, b.getDock().getX(), b.getDock().getY(), boat, "Your " + b.getKind(), true));
			// Hundreds of dots would be in the way for anyone who isn't out to chart them.
			if (config.sailCharting() && guide.isGuiding())
			{
				guide.getOpenCharts().forEach(c -> add(now, c.getX(), c.getY(), dot, c.getKind(), false));
			}
		}
		shown.entrySet().removeIf(s ->
		{
			boolean gone = !now.containsKey(s.getKey());
			if (gone)
			{
				map.remove(s.getValue());
			}
			return gone;
		});
		now.forEach((key, point) ->
		{
			if (shown.putIfAbsent(key, point) == null)
			{
				map.add(point);
			}
		});
	}

	void stop()
	{
		shown.values().forEach(map::remove);
		shown.clear();
		ticks = 0;
	}

	/** @param sticks whether it stays at the edge of the map while it's out of view, where a click goes to it */
	private static void add(Map<String, WorldMapPoint> points, int x, int y, BufferedImage picture, String name, boolean sticks)
	{
		points.put(name + " " + x + " " + y, WorldMapPoint.builder().worldPoint(new WorldPoint(x, y, 0)).image(picture).name(name).tooltip(name).snapToEdge(sticks).jumpOnClick(sticks).build());
	}

	/** A hull with a sail. */
	private static BufferedImage boat()
	{
		BufferedImage picture = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = picture.createGraphics();
		shape(graphics, Ui.GOLD, new int[]{1, 13, 10, 4}, new int[]{9, 9, 13, 13});
		shape(graphics, Color.WHITE, new int[]{7, 7, 12}, new int[]{1, 7, 7});
		graphics.dispose();
		return picture;
	}

	private static BufferedImage dot()
	{
		BufferedImage picture = new BufferedImage(DOT, DOT, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = picture.createGraphics();
		shape(graphics, Ui.GREEN, new int[]{1, 5, 5, 1}, new int[]{1, 1, 5, 5});
		graphics.dispose();
		return picture;
	}

	private static void shape(Graphics2D graphics, Color color, int[] x, int[] y)
	{
		graphics.setColor(color);
		graphics.fillPolygon(x, y, x.length);
		graphics.setColor(Color.BLACK);
		graphics.drawPolygon(x, y, x.length);
	}
}
