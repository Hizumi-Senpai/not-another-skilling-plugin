package com.keida.naspconstruction;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.ScriptEvent;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.banktags.BankTagsPlugin;
import net.runelite.client.plugins.banktags.BankTagsService;
import net.runelite.client.plugins.banktags.TagManager;
import net.runelite.client.plugins.banktags.tabs.Layout;

/**
 * A button in the bank's title bar that shows only what the next trip needs, using RuneLite's Bank Tags plugin.
 * Everything here runs on the client thread.
 */
class BankTab
{
	/** With our name in it, since players have tabs of their own called after the skill, and the same name would mix the two. */
	private static final String TAG = "nasp construction";
	private static final int SIZE = 25;
	private static final int INSET = 3;
	/** Just left of where Quest Helper puts its own button. */
	private static final int X = 380;
	private static final int Y = 5;
	/** Items in one row of the bank. */
	private static final int COLUMNS = 8;
	/** With an empty column after each. */
	private static final int PER_ROW = COLUMNS / 2;
	/** The bank's "current tab" while the potion store is showing. A tag opened over it gets in the way. */
	private static final int POTION_STORE = 15;

	private final Client client;
	private final ItemManager itemManager;
	private final PluginManager pluginManager;
	private final TagManager tagManager;
	private final BankTagsService bankTags;

	private List<Integer> items = List.of();
	/** Whether the bank was already open the last time. */
	private boolean opened;
	private Layout layout;
	/** The same items with their placeholders, so taking everything out leaves a gap and not a shuffle. */
	private final Set<Integer> shown = new HashSet<>();
	private Widget button;
	private Widget icon;
	/** Whether the tab has already opened by itself, so closing it by hand keeps it closed. */
	private boolean offered;

	@Inject
	BankTab(Client client, ItemManager itemManager, PluginManager pluginManager, TagManager tagManager, BankTagsService bankTags)
	{
		this.client = client;
		this.itemManager = itemManager;
		this.pluginManager = pluginManager;
		this.tagManager = tagManager;
		this.bankTags = bankTags;
	}

	void start()
	{
		tagManager.registerTag(TAG, shown::contains);
	}

	void stop()
	{
		if (isBankOpen())
		{
			close();
			showButton(false);
		}
		tagManager.unregisterTag(TAG);
		items = List.of();
		shown.clear();
	}

	/** Lets the tab open by itself again. Call when the bank opens or a new packing step starts. */
	void offerAgain()
	{
		offered = false;
	}

	/**
	 * Brings the button and tab up to date.
	 *
	 * @param wanted what to take, or null to take the button away
	 * @param wrong whether the Note switch has to be flipped before taking something
	 * @param openByItself whether to switch to the tab without being asked
	 */
	void refresh(Packing wanted, Predicate<Packing.Line> wrong, boolean openByItself)
	{
		List<Integer> now = wanted == null ? List.of() : wanted.inOrder(wrong).stream().map(l -> l.need.getItemId()).collect(Collectors.toList());
		boolean changed = !now.equals(items);
		if (changed)
		{
			items = now;
			layout = new Layout(TAG, spread(items));
			shown.clear();
			for (int id : items)
			{
				shown.add(id);
				int placeholder = itemManager.getItemComposition(id).getPlaceholderId();
				if (placeholder > 0)
				{
					shown.add(placeholder);
				}
			}
		}
		boolean opening = !opened;
		opened = isBankOpen();
		if (!opened)
		{
			return;
		}
		if (opening && (wanted == null || wanted.getToTake().isEmpty()))
		{
			// Bank Tags goes back to the last tab it showed, even when there's nothing left to take from it.
			close();
		}

		boolean available = !items.isEmpty() && bankTags instanceof BankTagsPlugin && pluginManager.isPluginActive((BankTagsPlugin) bankTags);
		if (!available)
		{
			// Bank Tags reopens the last tab it showed, which would be an empty one by then.
			close();
		}
		else if (isActive() ? changed || bankTags.getActiveLayout() != layout : openByItself && !offered)
		{
			open();
		}
		if (available)
		{
			offered |= openByItself;
			addButton();
		}
		showButton(available);
	}

	void close()
	{
		if (isBankOpen() && isActive())
		{
			bankTags.closeBankTag();
		}
	}

	private void open()
	{
		if (client.getVarbitValue(VarbitID.BANK_CURRENTTAB) == POTION_STORE)
		{
			return;
		}
		// A tag only searches the tab that's showing, so show them all.
		client.setVarbit(VarbitID.BANK_CURRENTTAB, 0);
		// The service can only open layouts saved in the player's Bank Tags settings, and this one shouldn't be.
		((BankTagsPlugin) bankTags).openTag(TAG, layout, 0);
	}

	/** Every other column and every other row, which leaves room to write under each item, with an empty row above them for a heading. */
	static int[] spread(List<Integer> items)
	{
		int[] spots = new int[items.isEmpty() ? 0 : (1 + (items.size() + PER_ROW - 1) / PER_ROW * 2) * COLUMNS];
		Arrays.fill(spots, -1);
		for (int i = 0; i < items.size(); i++)
		{
			spots[(1 + i / PER_ROW * 2) * COLUMNS + i % PER_ROW * 2] = items.get(i);
		}
		return spots;
	}

	boolean isActive()
	{
		return TAG.equals(bankTags.getActiveTag());
	}

	boolean isBankOpen()
	{
		Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		return bank != null && !bank.isHidden();
	}

	/** The bank is built from scratch each time it opens, so the button has to be too. */
	private void addButton()
	{
		Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		if (button != null && bank.getChild(button.getIndex()) == button)
		{
			return;
		}
		button = graphic(bank, SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL, X, Y, SIZE);
		icon = graphic(bank, SpriteID.Staticons2.SHOVEL, X + INSET, Y + INSET, SIZE - 2 * INSET);
		for (Widget part : new Widget[]{button, icon})
		{
			part.setName("<col=ff9040>House items");
			part.setHasListener(true);
			part.setOnOpListener((JavaScriptCallback) this::toggle);
		}
	}

	private static Widget graphic(Widget parent, int sprite, int x, int y, int size)
	{
		Widget widget = parent.createChild(-1, WidgetType.GRAPHIC);
		widget.setSpriteId(sprite);
		widget.setOriginalX(x);
		widget.setOriginalY(y);
		widget.setOriginalWidth(size);
		widget.setOriginalHeight(size);
		widget.revalidate();
		return widget;
	}

	private void toggle(ScriptEvent event)
	{
		if (isActive())
		{
			close();
		}
		else
		{
			open();
		}
		showButton(true);
	}

	private void showButton(boolean visible)
	{
		if (button == null)
		{
			return;
		}
		button.setHidden(!visible);
		icon.setHidden(!visible);
		button.setSpriteId(isActive() ? SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL_SELECTED
			: SpriteID.Miscgraphics3.UNKNOWN_BUTTON_SQUARE_SMALL);
		button.setAction(0, isActive() ? "Hide" : "Show");
		icon.setAction(0, isActive() ? "Hide" : "Show");
	}
}
