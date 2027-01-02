package com.keida.nasp;

import com.keida.nasp.farming.Revival;
import com.keida.nasp.making.Craft;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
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
 * Points out what to pick in a window during a guided run: a destination on the quetzal or glider map or in jewellery and spirit tree menus,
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
	/** The button that calls a servant, and how to get to it from the settings tab. */
	private static final int[] CALLING = {InterfaceID.PohOptions.CALL_SERVANT, InterfaceID.SettingsSide.HOUSEOPTIONS, InterfaceID.ToplevelOsrsStretch.STONE11,
		InterfaceID.ToplevelPreEoc.STONE11, InterfaceID.Toplevel.STONE11};
	/** When there can be a question to say yes to: about another contract, or whether to dig the patch up. */
	private static final Set<RunGuide.Step> ASKING = EnumSet.of(RunGuide.Step.TALK, RunGuide.Step.CLEAR, RunGuide.Step.BURY);
	/** How the player says yes to a gardener. */
	private static final List<String> AGREE = List.of("yes", "okay, it's a deal", "here's 200 coins", "would you chop", "would you look after");
	/** The tabs to open the inventory and worn equipment with, in each layout of the game. */
	private static final int[] BAG_TABS = {InterfaceID.ToplevelOsrsStretch.STONE3, InterfaceID.ToplevelPreEoc.STONE3, InterfaceID.Toplevel.STONE3};
	private static final int[] WORN_TABS = {InterfaceID.ToplevelOsrsStretch.STONE4, InterfaceID.ToplevelPreEoc.STONE4, InterfaceID.Toplevel.STONE4};
	/** The gnome glider's map: what to click for each place, and the picture under it. */
	private static final Map<String, int[]> GLIDERS = Map.of(
		"Ta Quir Priw", new int[]{InterfaceID.Glidermap.GRANDTREE_BUTTON, InterfaceID.Glidermap.GRANDTREE_MODEL},
		"Sindarpos", new int[]{InterfaceID.Glidermap.WHITEWOLFMOUNTAIN_BUTTON, InterfaceID.Glidermap.WHITEWOLFMOUNTAIN_MODEL},
		"Lemanto Andra", new int[]{InterfaceID.Glidermap.VARROCK_BUTTON, InterfaceID.Glidermap.VARROCK_MODEL},
		"Kar-Hewo", new int[]{InterfaceID.Glidermap.ALKHARID_BUTTON, InterfaceID.Glidermap.ALKHARID_MODEL},
		"Gandius", new int[]{InterfaceID.Glidermap.KARAMJA_BUTTON, InterfaceID.Glidermap.KARAMJA_MODEL},
		"Lemantolly Undri", new int[]{InterfaceID.Glidermap.OGREAREA_BUTTON, InterfaceID.Glidermap.OGREAREA_MODEL},
		"Ookookolly Undri", new int[]{InterfaceID.Glidermap.APEATOLL_BUTTON, InterfaceID.Glidermap.APEATOLL_MODEL});
	/** The fairy rings the player has been to, and their favourites. */
	private static final int[] RINGS = {InterfaceID.FairyringsLog.CONTENTS, InterfaceID.FairyringsLog.FAVES};
	private static final int MARGIN = 4;
	private static final int SIGN_HEIGHT = 34;

	private final Client client;
	private final NaspPlugin plugin;
	private final NaspConfig config;
	final BuildKey buildKey = new BuildKey();

	@Inject
	DestinationOverlay(Client client, NaspPlugin plugin, NaspConfig config)
	{
		this.config = config;
		this.client = client;
		this.plugin = plugin;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	/** The tab to open first when the next teleport is in one that's closed. */
	private void outlineTab(Graphics2D graphics)
	{
		RunItemOverlay items = plugin.getItemOverlay();
		boolean worn = items.isInWorn();
		if (config.highlightItems() && (worn || items.isInBag()) && bounds(worn ? InterfaceID.Wornitems.UNIVERSE : InterfaceID.Inventory.ITEMS) == null)
		{
			IntStream.of(worn ? WORN_TABS : BAG_TABS).filter(id -> bounds(id) != null).limit(1).forEach(id -> outline(graphics, id));
		}
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		outlineTab(graphics);
		if (!plugin.getMaking().isMaking())
		{
			buildKey.want(0);
		}
		if (plugin.getPouch() != null && plugin.getPouch().getStep() != null)
		{
			pouch(graphics, plugin.getPouch());
			return null;
		}
		RunView run = plugin.getRun();
		if (run != null && run.isAtLeprechaun())
		{
			leprechaun(graphics);
			return null;
		}
		if (run != null && run.arrived && run.step == RunGuide.Step.REVIVE)
		{
			Rectangle spell = outline(graphics, InterfaceID.MagicSpellbook.RESURRECT_CROPS);
			if (spell != null)
			{
				Sign.drawAt(graphics, "Cast this on the patch", (int) spell.getCenterX(), spell.y - SIGN_HEIGHT);
			}
			return null;
		}
		if (run != null && run.seller != null)
		{
			Widget shop = client.getWidget(InterfaceID.Shopmain.ITEMS);
			for (Widget item : shop == null || shop.isHidden() ? List.<Widget>of() : children(shop))
			{
				if (item.getItemId() == run.getWanted())
				{
					outline(graphics, item.getBounds());
				}
			}
			return null;
		}
		if (run != null && (run.isPaying() || run.arrived && ASKING.contains(run.step)))
		{
			outlineOption(graphics, client.getWidget(InterfaceID.Chatmenu.OPTIONS), DestinationOverlay::agree);
			return null;
		}
		if (plugin.getMaking().isMaking())
		{
			Set<Integer> answer = outlineOption(graphics, client.getWidget(InterfaceID.Chatmenu.OPTIONS), plugin.getMaking()::answer);
			MakeView now = plugin.getMaking().getView();
			if (plugin.getMaking().isCalling())
			{
				// Each of these opens the one before it.
				IntStream.of(CALLING).filter(id -> bounds(id) != null).limit(1).forEach(id -> outline(graphics, id));
			}
			if (now.craft == Craft.CONSTRUCTION)
			{
				Widget row = outlineRow(graphics, client.getWidget(InterfaceID.PohFurnitureCreation.LIST), now.now().recipe.getName());
				boolean swapped = row != null && config.leftClickTeleports();
				// The first option of a question is what it's called, so the numbers start after that.
				buildKey.want(swapped ? row.getId() - InterfaceID.PohFurnitureCreation.LIST : config.leftClickTeleports() ? answer.stream().findFirst().orElse(0) : 0);
				if (swapped)
				{
					// The game puts its own number there, such as "4:".
					children(row).stream().filter(w -> w.getText() != null && w.getText().matches("[2-9]: *")).forEach(w -> w.setText("1:"));
				}
				outlineRow(graphics, client.getWidget(InterfaceID.PohAddRoom.LIST), now.now().recipe.getRoom() == null ? null : now.now().recipe.getRoom().replace("second ", ""));
			}
			return null;
		}
		Hop next = plugin.getNextHop();
		if (next == null)
		{
			return null;
		}
		if (next == PoolGuide.HOME_SPELL)
		{
			// Shortest Path outlines the ones on its own way.
			outline(graphics, InterfaceID.MagicSpellbook.TELEPORT_TO_YOUR_HOUSE);
		}
		outlineChoice(graphics, next.getChoices());
		outline(graphics, Mushtrees.spotOf(next.getChoices()));
		glider(graphics, next.place);
		if (next.getFairyCode() != null)
		{
			fairyRing(graphics, next.getFairyCode());
		}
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

	/** What to do with the rune pouch at the bank. */
	private void pouch(Graphics2D graphics, PouchGuide pouch)
	{
		String text = pouch.getStep().text;
		Rectangle spot;
		if (pouch.getStep() == PouchGuide.Step.OPEN)
		{
			Widget items = client.getWidget(InterfaceID.Bankside.ITEMS);
			spot = items == null || items.isHidden() ? null : children(items).stream().filter(i -> !i.isHidden() && Revival.POUCHES.contains(i.getItemId()))
				.map(Widget::getBounds).findFirst().orElse(null);
		}
		else
		{
			Widget window = client.getWidget(InterfaceID.Bankside.RUNEPOUCH_CONTAINER);
			spot = window == null || window.isHidden() ? null : window.getBounds();
			if (pouch.getStep() == PouchGuide.Step.EMPTY)
			{
				outline(graphics, InterfaceID.Bankside.RUNEPOUCH_BANKALL);
			}
			else if (pouch.getStep() == PouchGuide.Step.LOAD)
			{
				Widget button = client.getWidget(pouch.getButton());
				Widget list = client.getWidget(InterfaceID.Bankside.RUNEPOUCH_LOADOUT_CONTAINER);
				Rectangle seen = button == null || button.isHidden() || list == null ? new Rectangle() : button.getBounds().intersection(list.getBounds());
				if (seen.isEmpty())
				{
					text = "Scroll to loadout " + (pouch.getLoadout() + 1);
				}
				else
				{
					outline(graphics, seen);
					text = "Load number " + (pouch.getLoadout() + 1);
				}
			}
		}
		if (spot != null)
		{
			Sign.drawAt(graphics, text, (int) spot.getCenterX(), Math.max(0, spot.y - SIGN_HEIGHT));
		}
	}

	private void leprechaun(Graphics2D graphics)
	{
		Widget store = client.getWidget(InterfaceID.FarmingTools.FRAME);
		if (store == null || store.isHidden())
		{
			return;
		}
		List<Visit.Step> steps = plugin.getVisit();
		if (steps.isEmpty())
		{
			return;
		}
		// One at a time, since the next one is often in the same place.
		int number = plugin.getVisitNumber();
		int next = steps.get(0).spot;
		Rectangle spot = next == Visit.CLOSE ? cross(store) : bounds(next);
		if (spot != null)
		{
			outline(graphics, spot);
			Sign.next(graphics, spot, number);
		}
		// Only that one where the whole list would cover the window.
		Rectangle window = store.getBounds();
		boolean fits = window.y > Sign.height(graphics, steps.size());
		Sign.steps(graphics, fits ? steps : steps.subList(0, 1), number, 0, (int) window.getCenterX(), Math.max(Sign.height(graphics, 1), window.y - 4));
	}

	/** What closes a window. */
	private static Rectangle cross(Widget window)
	{
		return children(window).stream().filter(w -> !w.isHidden() && w.getActions() != null && Arrays.asList(w.getActions()).contains("Close")).map(Widget::getBounds).findFirst().orElse(null);
	}

	/** Where in his window a tool is. */
	static int slotFor(String tool)
	{
		return tool.endsWith("cure") ? InterfaceID.FarmingTools.PLANTCURE : tool.endsWith("spade") ? InterfaceID.FarmingTools.SPADE
			: tool.endsWith("dibber") ? InterfaceID.FarmingTools.DIBBER : tool.endsWith("rake") ? InterfaceID.FarmingTools.RAKE : InterfaceID.FarmingTools.SECATEURS;
	}

	/** @return where it is, or null if it isn't on screen */
	private Rectangle outline(Graphics2D graphics, int id)
	{
		Rectangle spot = bounds(id);
		if (spot != null)
		{
			outline(graphics, spot);
		}
		return spot;
	}

	private Rectangle bounds(int id)
	{
		Widget spot = client.getWidget(id);
		return spot == null || spot.isHidden() ? null : spot.getBounds();
	}

	private void glider(Graphics2D graphics, String place)
	{
		for (int id : place == null ? new int[0] : GLIDERS.getOrDefault(place, new int[0]))
		{
			Rectangle spot = bounds(id);
			if (spot != null && !spot.isEmpty())
			{
				outline(graphics, spot);
				Sign.drawAt(graphics, "Fly to " + place, (int) spot.getCenterX(), Math.max(0, spot.y - SIGN_HEIGHT));
				return;
			}
		}
	}

	/** Points out the code in the list, and the button once it's dialled. */
	private void fairyRing(Graphics2D graphics, String code)
	{
		Widget button = client.getWidget(InterfaceID.Fairyrings.CONFIRM);
		if (button == null || button.isHidden())
		{
			return;
		}
		if (code.equals(dialled(client.getVarbitValue(VarbitID.FAIRYRING_1), client.getVarbitValue(VarbitID.FAIRYRING_2), client.getVarbitValue(VarbitID.FAIRYRING_3))))
		{
			outline(graphics, button.getBounds());
			return;
		}
		for (int id : RINGS)
		{
			Widget list = client.getWidget(id);
			for (Widget row : list == null || list.isHidden() ? List.<Widget>of() : children(list))
			{
				if (!row.isHidden() && row.getText() != null && isRow(row.getText(), code))
				{
					Rectangle spot = row.getBounds().intersection(list.getBounds());
					if (!spot.isEmpty())
					{
						outline(graphics, spot);
					}
				}
			}
		}
		Rectangle spot = button.getBounds();
		Sign.drawAt(graphics, "Dial " + code, (int) spot.getCenterX(), spot.y - SIGN_HEIGHT);
	}

	/** Whether a line of the list is this code. Shortest Path puts its own name in front of the one it wants. */
	static boolean isRow(String text, String code)
	{
		String shown = Text.removeTags(text).replace(" ", "");
		return shown.equals(code) || shown.startsWith("(ShortestPath)") && shown.endsWith(")" + code) || shown.endsWith("Dial:" + code);
	}

	/** What the three dials are at. The game counts them against the clock. */
	static String dialled(int left, int middle, int right)
	{
		return "" + "ADCB".charAt(left & 3) + "ILKJ".charAt(middle & 3) + "PSRQ".charAt(right & 3);
	}

	static List<Widget> children(Widget parent)
	{
		List<Widget> all = new ArrayList<>();
		for (Widget[] children : new Widget[][]{parent.getStaticChildren(), parent.getDynamicChildren(), parent.getNestedChildren()})
		{
			for (Widget child : children == null ? new Widget[0] : children)
			{
				if (child != null)
				{
					all.add(child);
				}
			}
		}
		return all;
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
			outlineOption(graphics, client.getWidget(id), texts -> matches(texts, choices));
		}
	}

	/** What to build, in the list of furniture or of rooms. Null if it isn't in there. */
	private static Widget outlineRow(Graphics2D graphics, Widget list, String name)
	{
		List<Widget> rows = list == null || list.isHidden() || name == null ? List.of() : children(list);
		int row = rows.isEmpty() ? -1 : rowOf(rows.stream().map(DestinationOverlay::textsIn).collect(Collectors.toList()), name);
		Rectangle spot = row < 0 ? new Rectangle() : rows.get(row).getBounds().intersection(list.getBounds());
		if (!spot.isEmpty())
		{
			outline(graphics, spot);
		}
		return row < 0 ? null : rows.get(row);
	}

	/** Everything a part of a window says, without the materials and the level. */
	private static String textsIn(Widget part)
	{
		String own = part.isHidden() || part.getText() == null ? "" : Text.removeTags(part.getText());
		return (own.matches("(?s).*: *\\d.*|Level.*") ? "" : own) + " " + children(part).stream().map(DestinationOverlay::textsIn).collect(Collectors.joining(" "));
	}

	/** Which row has the most words of this name, or -1 if none has over half of them. The game doesn't always say it the same way: "Pool of restoration". */
	static int rowOf(List<String> rows, String name)
	{
		List<String> words = List.of(name.toLowerCase(Locale.ENGLISH).split(" "));
		List<Long> shared = rows.stream().map(r -> List.of(r.toLowerCase(Locale.ENGLISH).split("[^a-z0-9']+"))).map(r -> words.stream().filter(r::contains).count()).collect(Collectors.toList());
		long most = shared.stream().mapToLong(n -> n).max().orElse(0);
		return most * 2 > words.size() ? shared.indexOf(most) : -1;
	}

	/** @param which picks from what the options say */
	private static Set<Integer> outlineOption(Graphics2D graphics, Widget menu, Function<List<String>, Set<Integer>> which)
	{
		Widget[] options = menu == null || menu.isHidden() || menu.getDynamicChildren() == null ? new Widget[0] : menu.getDynamicChildren();
		List<String> texts = Arrays.stream(options).map(o -> o == null || o.isHidden() || o.getText() == null ? "" : o.getText()).collect(Collectors.toList());
		Set<Integer> picked = which.apply(texts);
		for (int i : picked)
		{
			// Leaves nothing to draw when it's scrolled out of sight.
			Rectangle spot = options[i].getBounds().intersection(menu.getBounds());
			if (!spot.isEmpty())
			{
				outline(graphics, spot);
			}
		}
		return picked;
	}

	/** Which option says yes to a gardener, by way of Pay or of Talk-to, to another contract, or to digging up a patch. Only the first, since the next can be "Yes, and don't ask again". */
	static Set<Integer> agree(List<String> options)
	{
		List<String> texts = options.stream().map(o -> Text.removeTags(o).toLowerCase(Locale.ENGLISH).trim()).collect(Collectors.toList());
		return IntStream.range(0, texts.size()).filter(i -> AGREE.stream().anyMatch(texts.get(i)::startsWith)).limit(1).boxed().collect(Collectors.toSet());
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
		for (Widget child : children(parent))
		{
			if (!child.isHidden())
			{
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
