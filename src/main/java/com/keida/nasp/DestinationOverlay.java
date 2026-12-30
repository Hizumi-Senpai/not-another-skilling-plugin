package com.keida.nasp;

import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.Text;

/**
 * Points out what to pick in a window during a guided run: a destination on the quetzal map or in jewellery and spirit tree menus,
 * and what to store or take out at the tool leprechaun.
 */
class DestinationOverlay extends Overlay
{
	/** The bird's map and the whistle's map: the icons, then the window they're in. */
	private static final int[][] MAPS = {
		{InterfaceID.QuetzalMenu.ICONS, InterfaceID.QuetzalMenu.CONTENTS},
		{InterfaceID.QuetzalwhistleMenu.ICONS, InterfaceID.QuetzalwhistleMenu.CONTENTS}
	};
	/** Where the game lists destinations to choose from: the chatbox, the bigger menu for longer lists, and what's in a house. */
	private static final int[] MENUS = {InterfaceID.Chatmenu.OPTIONS, InterfaceID.Menu.LJ_LAYER1, InterfaceID.TelenexusTeleport.TEXT1, InterfaceID.TelenexusTeleport.EXTRAS,
		InterfaceID.PohJewelleryBox.SKILLS, InterfaceID.PohJewelleryBox.WEALTH};
	private static final int MARGIN = 4;
	private static final int SIGN_HEIGHT = 34;

	private final Client client;
	private final NaspPlugin plugin;

	@Inject
	DestinationOverlay(Client client, NaspPlugin plugin)
	{
		this.client = client;
		this.plugin = plugin;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		RunView run = plugin.getRun();
		if (run != null && run.isAtLeprechaun())
		{
			leprechaun(graphics, run);
			return null;
		}
		Hop next = plugin.getNextHop();
		if (next == null)
		{
			return null;
		}
		outlineChoice(graphics, next.getChoices());
		String stop = next.getQuetzalStop();
		if (stop == null)
		{
			return null;
		}
		for (int[] map : MAPS)
		{
			Widget icons = client.getWidget(map[0]);
			Widget window = client.getWidget(map[1]);
			if (icons != null && window != null && !icons.isHidden())
			{
				draw(graphics, icons, window.getBounds(), stop);
			}
		}
		return null;
	}

	private void leprechaun(Graphics2D graphics, RunView run)
	{
		Widget store = client.getWidget(InterfaceID.FarmingTools.FRAME);
		if (store == null || store.isHidden())
		{
			return;
		}
		Errand errand = run.errand;
		if (plugin.hasEmptyBuckets())
		{
			outline(graphics, InterfaceID.FarmingToolsSide.BUCKET);
		}
		if (errand == null)
		{
			outline(graphics, slotFor(run.tool));
		}
		else if (errand.kind == Errand.Kind.STORE)
		{
			outline(graphics, InterfaceID.FarmingTools.QUANTITY_ALL);
			outline(graphics, InterfaceID.FarmingToolsSide.ULTRACOMPOST);
		}
		else if (errand.kind == Errand.Kind.TAKE)
		{
			outline(graphics, client.getVarbitValue(VarbitID.FARMING_TOOLS_ULTRACOMPOST) > 0 ? InterfaceID.FarmingTools.ULTRACOMPOST : InterfaceID.FarmingTools.BOTTOMLESS_BUCKET);
		}
		String todo = errand == null ? "Take " + run.tool : errand.inside;
		Rectangle window = store.getBounds();
		Sign.drawAt(graphics, todo, (int) window.getCenterX(), Math.max(0, window.y - SIGN_HEIGHT));
	}

	/** Where in his window a tool is. */
	static int slotFor(String tool)
	{
		return tool.endsWith("spade") ? InterfaceID.FarmingTools.SPADE : tool.endsWith("dibber") ? InterfaceID.FarmingTools.DIBBER : InterfaceID.FarmingTools.SECATEURS;
	}

	private void outline(Graphics2D graphics, int id)
	{
		Widget spot = client.getWidget(id);
		if (spot != null && !spot.isHidden())
		{
			outline(graphics, spot.getBounds());
		}
	}

	private static void outline(Graphics2D graphics, Rectangle spot)
	{
		graphics.setColor(Sign.GOLD);
		graphics.setStroke(new BasicStroke(2));
		graphics.drawRect(spot.x, spot.y, spot.width - 1, spot.height - 1);
	}

	private void outlineChoice(Graphics2D graphics, Set<String> choices)
	{
		if (choices.isEmpty())
		{
			return;
		}
		for (int id : MENUS)
		{
			Widget menu = client.getWidget(id);
			Widget[] options = menu == null || menu.isHidden() || menu.getDynamicChildren() == null ? new Widget[0] : menu.getDynamicChildren();
			List<String> texts = Arrays.stream(options).map(o -> o == null || o.isHidden() || o.getText() == null ? "" : o.getText()).collect(Collectors.toList());
			for (int i : matches(texts, choices))
			{
				// Leaves nothing to draw when it's scrolled out of sight.
				Rectangle spot = options[i].getBounds().intersection(menu.getBounds());
				if (!spot.isEmpty())
				{
					outline(graphics, spot);
				}
			}
		}
	}

	/** Which options go to one of these places: the ones called exactly that, or else the ones that mention it. "Molch" isn't "Molch Island". */
	static Set<Integer> matches(List<String> options, Set<String> choices)
	{
		// Some are numbered or have a key, such as "6. Nemus Retreat" and "J: Falador".
		List<String> texts = options.stream().map(o -> Text.removeTags(o).toLowerCase(Locale.ENGLISH).trim()).collect(Collectors.toList());
		Set<Integer> found = new TreeSet<>();
		for (String choice : choices)
		{
			List<Integer> exact = IntStream.range(0, texts.size()).filter(i -> texts.get(i).replaceFirst("^\\w{1,2}[.:] *", "").equals(choice)).boxed().collect(Collectors.toList());
			found.addAll(!exact.isEmpty() ? exact : IntStream.range(0, texts.size()).filter(i -> texts.get(i).contains(choice)).boxed().collect(Collectors.toList()));
		}
		return found;
	}

	private static void draw(Graphics2D graphics, Widget parent, Rectangle window, String stop)
	{
		List<Rectangle> spots = new ArrayList<>();
		List<QuetzalMap.Icon> icons = new ArrayList<>();
		for (Widget[] children : new Widget[][]{parent.getStaticChildren(), parent.getDynamicChildren(), parent.getNestedChildren()})
		{
			for (Widget child : children == null ? new Widget[0] : children)
			{
				if (child == null || child.isHidden())
				{
					continue;
				}
				Rectangle spot = child.getBounds();
				spots.add(spot);
				icons.add(new QuetzalMap.Icon(child.getModelId(), child.getName(), (int) spot.getCenterX(), (int) spot.getCenterY()));
			}
		}

		int found = QuetzalMap.find(icons, stop);
		if (found >= 0 && window.contains(icons.get(found).x, icons.get(found).y))
		{
			Rectangle spot = spots.get(found);
			graphics.setColor(Sign.GOLD);
			graphics.setStroke(new BasicStroke(3));
			graphics.drawOval(spot.x - MARGIN, spot.y - MARGIN, spot.width + 2 * MARGIN, spot.height + 2 * MARGIN);
		}
		// The name is always there, even when the icon can't be told for sure or is scrolled out of sight.
		Sign.drawAt(graphics, "Fly to " + stop, (int) window.getCenterX(), window.y);
	}
}
