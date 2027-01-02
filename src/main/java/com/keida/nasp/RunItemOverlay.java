package com.keida.nasp;

import com.keida.nasp.core.Supply;
import com.keida.nasp.sailing.RepairKit;
import com.keida.nasp.farming.Revival;
import com.keida.nasp.farming.Stamina;
import com.keida.nasp.farming.Teleport;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.WidgetItemOverlay;
import net.runelite.client.ui.overlay.tooltip.Tooltip;
import net.runelite.client.ui.overlay.tooltip.TooltipManager;

/** Outlines what the next run needs in the bank and inventory. */
class RunItemOverlay extends WidgetItemOverlay
{
	/** How far into the bank Bank Tags' own buttons go. */
	private static final int TAG_BUTTONS = 41;

	private final ItemManager itemManager;
	private final NaspPlugin plugin;
	private final NaspConfig config;
	private final Client client;
	private final TooltipManager tooltips;
	/** What to click in the inventory and the word to put on it. Nothing stands for what the item does by itself, and null for no word. */
	private Map<Integer, String> items = Map.of();
	/** What still has to come out of the bank. */
	private Set<Integer> taking = Set.of();
	/** The packing list by item, while there's packing to do. */
	private Map<Integer, Packing.Line> lines = Map.of();
	/** The first item in the run tab, and the first below the second heading, or null. */
	private Packing.Line first;
	private Packing.Line second;
	/** The jump to make next when what it takes isn't one of the teleports we pack, or null. */
	private Hop other;
	/** Whether that, or the teleport to use, is in the inventory, or else worn. */
	private boolean inBag;
	private boolean inWorn;
	/** What to wield for the fairy rings, or null. */
	private Supply staff;
	/** Whether herbs or fruit have to go to the tool leprechaun to be noted. */
	private boolean noting;

	@Inject
	RunItemOverlay(ItemManager itemManager, NaspPlugin plugin, NaspConfig config, Client client, TooltipManager tooltips)
	{
		this.client = client;
		this.tooltips = tooltips;
		this.itemManager = itemManager;
		this.plugin = plugin;
		this.config = config;
		showOnBank();
		showOnInventory();
		showOnEquipment();
	}

	/** Whether the inventory has to be open for the next teleport. */
	boolean isInBag()
	{
		return inBag;
	}

	/** Whether the tab with worn equipment has to be open for it. */
	boolean isInWorn()
	{
		return inWorn;
	}

	private boolean isIn(Set<Integer> held, Set<Integer> teleports)
	{
		return other != null && held.stream().anyMatch(i -> teleports.contains(i) || isOther(i));
	}

	/** @param bag the items in the inventory @param worn the ones that are worn */
	void refresh(Set<Integer> bag, Set<Integer> worn)
	{
		RunView run = plugin.getRun();
		// On the way somewhere, point out the tab or jewellery to use, and stamina when it's needed.
		Hop next = plugin.isBankOpen() ? null : plugin.getNextHop();
		Set<Integer> teleports = new HashSet<>(next == null ? Set.of() : Teleport.itemsFor(next.getWays()));
		noting = run != null && run.isNoting();
		other = next != null && next.id <= 0 && (run == null || run.first == null) ? next : null;
		inBag = isIn(bag, teleports);
		inWorn = !inBag && isIn(worn, teleports);
		staff = plugin.getStaffToWield();
		if (staff != null)
		{
			teleports.add(staff.getItemId());
		}
		if (plugin.getPouch() != null && plugin.getPouch().getStep() == PouchGuide.Step.OPEN)
		{
			teleports.addAll(Revival.POUCHES);
		}
		if (plugin.shouldDrink())
		{
			teleports.addAll(Stamina.allItems());
		}
		Packing packing = plugin.getPackingList();
		if (packing != null)
		{
			List<Packing.Line> order = packing.inOrder(plugin::isWrongWay);
			first = order.stream().findFirst().orElse(null);
			second = order.stream().filter(l -> l.noted != first.noted).findFirst().orElse(null);
			lines = packing.getLines().stream().collect(Collectors.toMap(l -> l.need.getItemId(), l -> l));
			taking = packing.getToTake().stream().map(l -> l.need.getItemId()).collect(Collectors.toSet());
			items = say(teleports, "");
			return;
		}
		lines = Map.of();
		taking = Set.of();
		MakeView make = plugin.getMaking() == null ? null : plugin.getMaking().getView();
		if (make != null && make.now() != null)
		{
			items = make.step == MakeView.Step.MAKE ? say(plugin.getMaking().getUse(), plugin.getMaking().getWord()) : say(teleports, "");
			return;
		}
		SailingView sailing = plugin.getSailing();
		if (sailing != null)
		{
			Supply tool = plugin.getChartingTool();
			RepairKit kit = plugin.getRepairKit();
			items = say(tool != null ? Set.of(tool.getItemId()) : kit != null ? Set.of(kit.getItemId()) : teleports, "");
			return;
		}
		if (run != null && run.packing == null)
		{
			if (!run.arrived && run.first == null)
			{
				items = say(teleports, "");
				if (plugin.getLitter() != null)
				{
					items.putAll(say(Errand.JUNK, "Drop"));
				}
				return;
			}
			// At a patch, only point out the one thing to use, so a similar sapling can't be picked by mistake.
			items = plugin.getDropping() != null ? say(Errand.JUNK, "Drop") : run.isClickingItem() ? Map.of(run.use.getItemId(), run.getWord()) : Map.of();
			return;
		}
		// Nothing's going on, so nothing to point out.
		items = Map.of();
	}

	/** The same word for all of them, or null. */
	private static Map<Integer, String> say(Collection<Integer> items, String word)
	{
		Map<Integer, String> words = new HashMap<>();
		items.forEach(i -> words.put(i, word));
		return words;
	}

	private boolean isOther(int item)
	{
		return other != null && Teleport.isFor(itemManager.getItemComposition(item).getName(), other.getWays());
	}

	/** What to do with something that's pointed out: put it away in the bank, or what it's for. Null for no word. @param window where it is */
	private String wordFor(int itemId, int id, int window)
	{
		if (window != InterfaceID.INVENTORY && window != InterfaceID.WORNITEMS)
		{
			return window == InterfaceID.BANKSIDE ? "Deposit" : null;
		}
		String word = noting && window == InterfaceID.INVENTORY && plugin.isNotable(itemId) ? "Use" : staff != null && staff.getItemId() == id ? "Wield" : items.getOrDefault(id, isOther(id) ? "" : null);
		// What's worn lists the places it goes to.
		return window == InterfaceID.WORNITEMS && "".equals(word) ? "Teleport" : word;
	}

	/** @param word what to do with it, nothing for what the item does by itself, or null for only an outline */
	private void mark(Graphics2D graphics, int itemId, WidgetItem item, String word)
	{
		Rectangle spot = item.getCanvasBounds();
		if (word == null || config.itemStyle() != ItemStyle.WORD)
		{
			BufferedImage outline = itemManager.getItemOutline(itemId, item.getQuantity(), Ui.GREEN);
			graphics.drawImage(outline, spot.x, spot.y, null);
		}
		if (word != null && config.itemStyle() != ItemStyle.OUTLINE)
		{
			// A slot for worn equipment is narrower than some words, and would cut them off.
			Shape clip = graphics.getClip();
			graphics.setClip(WidgetUtil.componentToInterface(item.getWidget().getId()) == InterfaceID.WORNITEMS ? null : clip);
			BankLabels.word(graphics, spot, word.isEmpty() ? BankLabels.action(itemManager.getItemComposition(itemId).getInventoryActions()) : word);
			graphics.setClip(clip);
		}
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem item)
	{
		if (config.highlightItems() && WidgetUtil.componentToInterface(item.getWidget().getId()) == InterfaceID.BANKSIDE && (plugin.getWear().contains(itemId) || plugin.isTakenOff(itemId)))
		{
			mark(graphics, itemId, item, plugin.getWear().contains(itemId) ? "Wear" : "Deposit");
		}
		if ((items.isEmpty() && lines.isEmpty() && other == null && !noting) || plugin.getView() == null)
		{
			return;
		}
		int id = itemManager.canonicalize(itemId);
		Rectangle spot = item.getCanvasBounds();
		Packing.Line line = lines.get(id);
		// Clicking what's in the inventory would put it back in the bank. But saplings that are noted only leave an empty spot there, so the note is what to click.
		boolean swap = line != null && line.isSwap();
		boolean take = taking.contains(id) && plugin.isBankOpen() && swap != (item.getWidget().getId() == InterfaceID.Bankmain.ITEMS);
		if (config.highlightItems() && (take || items.containsKey(id) || isOther(id) || (noting && plugin.isNotable(itemId))) && (!lines.isEmpty() || itemId == id || !plugin.isUselessNote(itemId)))
		{
			mark(graphics, itemId, item, wordFor(itemId, id, WidgetUtil.componentToInterface(item.getWidget().getId())));
		}

		if (line == null || item.getWidget().getId() != InterfaceID.Bankmain.ITEMS)
		{
			return;
		}
		if (plugin.isBankTabShowing())
		{
			boolean wrong = plugin.isWrongWay(line);
			String heading = line == first || line == second ? BankLabels.heading(line, wrong, line == first, taking.size()) : null;
			if (heading != null)
			{
				BankLabels.heading(graphics, spot, heading, line == first && line.getTakeNow() > 0 && !wrong);
			}
			BankLabels.under(graphics, spot, item.getWidget().getParent().getBounds().x + TAG_BUTTONS, line, wrong);
			Point mouse = client.getMouseCanvasPosition();
			String hover = mouse != null && spot.contains(mouse.getX(), mouse.getY()) ? BankLabels.hover(line, plugin.getView().ironman, wrong) : null;
			if (hover != null)
			{
				tooltips.add(new Tooltip(hover));
			}
		}
		else if (config.highlightItems())
		{
			BankLabels.badge(graphics, spot, line);
		}
	}
}
