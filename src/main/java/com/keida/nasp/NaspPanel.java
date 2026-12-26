package com.keida.nasp;

import com.keida.nasp.core.BuyList;
import com.keida.nasp.core.Plan;
import com.keida.nasp.core.RankedUnlock;
import com.keida.nasp.core.Slot;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.PatchReading;
import com.keida.nasp.hunter.BirdHouses;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/** The side panel: next step, patches, buy list, unlocks, then the road to the goal. */
class NaspPanel extends PluginPanel
{
	private static final Color GOLD = new Color(240, 200, 90);
	private static final Color GREEN = new Color(120, 220, 90);
	private static final Color RED = new Color(235, 110, 90);
	private static final Color DIM = ColorScheme.LIGHT_GRAY_COLOR;
	private static final int TEXT_WIDTH = 190;
	private static final int SWITCH_TEXT_WIDTH = 160;
	private static final int UNLOCKS_SHOWN = 6;

	private final BiConsumer<JLabel, Integer> icons;
	private final Consumer<Slot> showTheWay;
	private final BiConsumer<Slot, Boolean> setSkipped;
	private final BiConsumer<Extra, Boolean> setExtra;
	private final Runnable startRun;
	private final Runnable nextStop;
	private final Runnable snooze;
	private final Runnable turnOff;
	/** Whether runs start by themselves, what to say about it, and what the snooze button says. */
	private boolean auto;
	private String autoNote = "";
	private String snoozeLabel = "Snooze";
	/** Plugins to install or turn on, in words. */
	private List<String> advice = List.of();
	private final GoalPicker goal;
	/** Redraws with the newest information that came in while the player was typing. */
	private Runnable waiting;

	/**
	 * @param icons puts an item's picture on a label
	 * @param showTheWay called with a patch the player clicked
	 * @param setSkipped called when the player skips a patch (true) or brings it back (false)
	 * @param setExtra called when the player flips one of the switches
	 */
	NaspPanel(BiConsumer<JLabel, Integer> icons, Consumer<Slot> showTheWay, BiConsumer<Slot, Boolean> setSkipped, BiConsumer<Extra, Boolean> setExtra,
		Runnable startRun, Runnable nextStop, Runnable snooze, Runnable turnOff, IntConsumer setGoal)
	{
		this.icons = icons;
		this.showTheWay = showTheWay;
		this.setSkipped = setSkipped;
		this.setExtra = setExtra;
		this.startRun = startRun;
		this.nextStop = nextStop;
		this.snooze = snooze;
		this.turnOff = turnOff;
		goal = new GoalPicker(setGoal, () ->
		{
			Runnable redraw = waiting;
			waiting = null;
			if (redraw != null)
			{
				// After the click or key press that ended the typing has been dealt with.
				SwingUtilities.invokeLater(redraw);
			}
		});
		show(null, null, false);
	}

	/** Like {@link #setAuto}. */
	void setAdvice(List<String> lines)
	{
		advice = lines;
	}

	/** Must be called on the Swing thread. Shows on the next {@link #show}. */
	void setAuto(boolean on, String note, String snooze)
	{
		auto = on;
		autoNote = note;
		snoozeLabel = snooze;
	}

	/**
	 * Must be called on the Swing thread.
	 *
	 * @param view null if not logged in
	 * @param run null if there's no guided run, or its next stop is still being worked out
	 */
	final void show(View view, RunView run, boolean running)
	{
		if (goal.isTyping())
		{
			waiting = () -> show(view, run, running);
			return;
		}
		waiting = null;
		removeAll();
		for (String line : advice)
		{
			JPanel card = card();
			card.add(text("Plugin needed", RED, FontManager.getRunescapeBoldFont()));
			card.add(text(line, Color.WHITE, FontManager.getRunescapeSmallFont()));
			add(card);
		}
		if (view == null)
		{
			JPanel card = card();
			card.add(text("Yes, another one.", GOLD, FontManager.getRunescapeBoldFont()));
			card.add(text("Log in and I'll work out what to do next, what to buy and what to unlock on the way to 99 Farming.",
				DIM, FontManager.getRunescapeSmallFont()));
			add(card);
		}
		else
		{
			add(progress(view));
			add(running ? runCard(run) : nextStep(view));
			extras(view);
			patches(view, run);
			buyList(view);
			unlocks(view);
			road(view);
		}
		revalidate();
		repaint();
	}

	private static JComponent progress(View view)
	{
		JProgressBar bar = new JProgressBar(0, 1000);
		bar.setValue((int) (view.progress * 1000));
		bar.setStringPainted(true);
		bar.setString("Farming " + view.level + " / " + view.goalLevel);
		bar.setFont(FontManager.getRunescapeSmallFont());
		bar.setForeground(new Color(70, 120, 50));
		bar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		bar.setBorderPainted(false);
		bar.setPreferredSize(new Dimension(0, 18));
		return bar;
	}

	private JComponent runCard(RunView run)
	{
		JPanel card = card();
		if (run == null)
		{
			card.add(text("Finding the quickest way...", GOLD, FontManager.getRunescapeBoldFont()));
			card.add(quietButtons());
			return card;
		}
		if (run.packing != null)
		{
			packing(card, run);
			return card;
		}
		card.add(text("Stop " + run.number + " of " + run.total + ": " + run.stop.getPlace(), GOLD, FontManager.getRunescapeBoldFont()));
		travel(card, run);
		card.add(text(run.todo, Color.WHITE, FontManager.getRunescapeSmallFont()));
		card.add(button("Next stop", nextStop));
		card.add(quietButtons());
		return card;
	}

	/** Two ways to stop a run: for a while, or until the player starts one again. */
	private JComponent quietButtons()
	{
		JPanel buttons = new JPanel(new GridLayout(1, 2, 4, 0));
		buttons.setOpaque(false);
		buttons.add(button(snoozeLabel, snooze));
		buttons.add(button("Turn off", turnOff));
		return buttons;
	}

	/** The bank and Grand Exchange stops before the first patch. */
	private void packing(JPanel card, RunView run)
	{
		Packing packing = run.packing;
		card.add(text(run.todo, GOLD, FontManager.getRunescapeBoldFont()));
		if (run.trip != null)
		{
			card.add(text(run.trip + ". It won't all fit in one inventory, so I'll bring you back for the rest.",
				DIM, FontManager.getRunescapeSmallFont()));
		}
		if (!run.arrived)
		{
			card.add(text("Go to: " + run.stop.getPlace(), Color.WHITE, FontManager.getRunescapeSmallFont()));
		}
		travel(card, run);
		switch (packing.getStep())
		{
			case CHECK:
				card.add(text("Open it so I can see what you already have." + (run.stop == Banks.EXCHANGE
					? " You looked short last time, so use the one at the Exchange." : ""), DIM, FontManager.getRunescapeSmallFont()));
				break;
			case BUY:
				card.add(text("About " + Format.gp(packing.getCost()) + ". Collect to your inventory, or open the bank after, so I see it arrive.",
					DIM, FontManager.getRunescapeSmallFont()));
				break;
			default:
				card.add(text("Uses " + packing.getSlots() + " of " + Packing.INVENTORY + " slots. Take payments as notes, but not the saplings.",
					DIM, FontManager.getRunescapeSmallFont()));
				if (packing.getNote() != null)
				{
					card.add(text(packing.getNote(), DIM, FontManager.getRunescapeSmallFont()));
				}
				if (run.slotsToClear > 0)
				{
					card.add(text("Put " + run.slotsToClear + (run.slotsToClear == 1 ? " thing" : " things") + " away first so it all fits.",
						RED, FontManager.getRunescapeSmallFont()));
				}
		}
		for (Packing.Line line : packing.getTodo())
		{
			int amount = packing.amount(line);
			boolean taking = packing.getStep() == Packing.Step.TAKE;
			JPanel row = row(Format.number(amount) + " x " + line.need.getName(), taking && line.noted ? "as notes" : null,
				packing.getStep() == Packing.Step.BUY ? Format.gp(amount * line.price) : "", DIM);
			JLabel icon = new JLabel();
			icon.setPreferredSize(new Dimension(36, 32));
			icons.accept(icon, line.need.getItemId());
			row.add(icon, BorderLayout.WEST);
			card.add(row);
		}
		card.add(button("Go anyway", nextStop));
		card.add(quietButtons());
	}

	private void travel(JPanel card, RunView run)
	{
		if (run.arrived)
		{
			return;
		}
		for (String leg : run.travel)
		{
			card.add(text("> " + leg, Color.WHITE, FontManager.getRunescapeSmallFont()));
		}
		if (!run.pathFound && advice.isEmpty())
		{
			card.add(text("Shortest Path didn't find a way there, so follow the arrow or your map.",
				DIM, FontManager.getRunescapeSmallFont()));
		}
	}

	private static JButton button(String text, Runnable action)
	{
		JButton button = new JButton(text);
		button.setFont(FontManager.getRunescapeSmallFont());
		button.setFocusable(false);
		button.addActionListener(e -> action.run());
		return button;
	}

	private JComponent nextStep(View view)
	{
		JPanel card = card();
		card.add(text(view.headline, GOLD, FontManager.getRunescapeBoldFont()));
		card.add(text(view.detail, Color.WHITE, FontManager.getRunescapeSmallFont()));
		if (view.due > 0)
		{
			card.add(button("Guide me round", startRun));
		}
		if (view.due > 0 || auto)
		{
			card.add(text(autoNote, DIM, FontManager.getRunescapeSmallFont()));
		}
		if (auto)
		{
			card.add(button("Turn off auto-start", turnOff));
		}
		return card;
	}

	/** Switches for what can join a tree run. */
	private void extras(View view)
	{
		add(heading("Add to your runs", ""));
		JPanel card = card();
		boolean any = false;
		for (Extra extra : Extra.values())
		{
			if (extra == Extra.SHORT_RUNS && !any)
			{
				continue;
			}
			boolean locked = view.locked.contains(extra);
			boolean on = view.on.contains(extra);
			any |= on && !locked;
			JPanel text = new JPanel(new DynamicGridLayout(0, 1, 0, 0));
			text.setOpaque(false);
			text.add(label(extra.label, locked ? DIM : Color.WHITE));
			text.add(text(view.notes.getOrDefault(extra, extra.pitch), DIM, FontManager.getRunescapeSmallFont(), SWITCH_TEXT_WIDTH));
			card.add(new SwitchRow(text, on, locked ? null : () -> setExtra.accept(extra, !on)));
		}
		add(card);
	}

	private void patches(View view, RunView run)
	{
		if (view.patches.isEmpty() && view.skipped.isEmpty())
		{
			return;
		}
		add(heading(view.extras.isEmpty() ? "Patches" : "Stops", view.due + " to visit"));
		JPanel card = card();
		view.patches.entrySet().stream()
			.sorted(Comparator.comparingLong(e -> e.getValue().isDue() ? -1 : e.getValue().getMinutesLeft()))
			.forEach(e -> card.add(patch(e.getKey(), e.getValue(), run != null && run.stop.equals(e.getKey()), e.getKey().equals(view.contract))));
		for (Slot slot : view.skipped)
		{
			JPanel row = row(slot.getPlace(), kind(slot), "skipped", DIM);
			menu(row, "Bring back " + slot.getPlace(), () -> setSkipped.accept(slot, false));
			card.add(row);
		}
		add(card);
	}

	private JComponent patch(Slot slot, PatchReading reading, boolean next, boolean contract)
	{
		boolean growing = !reading.isDue();
		boolean bad = reading.getState() == PatchReading.State.DEAD || reading.getState() == PatchReading.State.DISEASED;
		String crop = reading.getCrop() == null ? kind(slot) : reading.getCrop().getName();
		if (contract)
		{
			crop += ", contract";
		}
		if (growing)
		{
			crop += ", " + Format.clock(LocalDateTime.now(), reading.getMinutesLeft());
		}
		JPanel row = row(slot.getPlace(), crop, next ? "next stop" : growing ? Format.time(reading.getMinutesLeft()) : status(slot, reading),
			next ? GOLD : growing ? DIM : bad ? RED : GREEN);
		row.setToolTipText("Click to go here next. Right-click to skip.");
		row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		row.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseReleased(MouseEvent e)
			{
				if (e.getButton() == MouseEvent.BUTTON1)
				{
					showTheWay.accept(slot);
				}
			}
		});
		menu(row, "Skip " + slot.getPlace() + " (" + kind(slot).toLowerCase(Locale.ENGLISH) + ")", () -> setSkipped.accept(slot, true));
		return row;
	}

	private static String status(Slot slot, PatchReading reading)
	{
		if (slot.getKind().equals(CropPack.CONTRACT))
		{
			return "go see her";
		}
		boolean ready = reading.getState() == PatchReading.State.READY;
		return ready && slot.getKind().equals(BirdHouses.KIND) ? "full" : ready && CropPack.isPicked(slot.getKind()) ? "ready to pick" : reading.getState().getLabel();
	}

	private void buyList(View view)
	{
		List<BuyList.Line> missing = view.buy.getLines().stream().filter(l -> l.getMissing() > 0).collect(Collectors.toList());
		String days = view.buyDays == 1 ? "today" : view.buyDays + " days";
		if (view.buy.getLines().isEmpty())
		{
			return;
		}
		add(heading((view.ironman ? "Gather for " : "Buy for ") + days, view.ironman || missing.isEmpty() ? "" : Format.gp(view.buy.getCost())));
		JPanel card = card();
		if (!view.bankSeen)
		{
			card.add(text("Open your bank once and I'll take off what you already own.", GOLD, FontManager.getRunescapeSmallFont()));
		}
		if (missing.isEmpty())
		{
			card.add(text("You already own all of it.", GREEN, FontManager.getRunescapeSmallFont()));
		}
		for (BuyList.Line line : missing)
		{
			JPanel row = row(line.getMissing() + " x " + line.getNeed().getName(),
				line.getHave() > 0 ? "have " + line.getHave() + " of " + line.getNeed().getQuantity() : null,
				view.ironman ? "" : Format.gp(line.getCost()), DIM);
			JLabel icon = new JLabel();
			icon.setPreferredSize(new Dimension(36, 32));
			icons.accept(icon, line.getNeed().getItemId());
			row.add(icon, BorderLayout.WEST);
			card.add(row);
		}
		add(card);
	}

	private void unlocks(View view)
	{
		List<RankedUnlock> shown = view.unlocks.stream().limit(UNLOCKS_SHOWN).collect(Collectors.toList());
		if (shown.isEmpty() || view.level >= view.goalLevel)
		{
			return;
		}
		add(heading("Worth unlocking", "days saved"));
		JPanel card = card();
		for (RankedUnlock ranked : shown)
		{
			String opens = ranked.getUnlock().getOpens();
			String why = opens != null ? opens : "+" + Format.number(ranked.getUnlock().getXpReward()) + " Farming XP";
			if (!ranked.canDoNow())
			{
				why = "At " + ranked.getUnlock().getLevel() + " Farming: " + why;
			}
			JPanel row = new JPanel(new BorderLayout(4, 0));
			row.setOpaque(false);
			row.setToolTipText("Only the Farming level is checked here. Quest Helper lists everything else it needs.");
			JPanel left = new JPanel(new DynamicGridLayout(0, 1, 0, 0));
			left.setOpaque(false);
			left.add(text(ranked.getUnlock().getNeed().getLabel(), Color.WHITE, FontManager.getRunescapeSmallFont(), TEXT_WIDTH - 30));
			left.add(text(why, DIM, FontManager.getRunescapeSmallFont(), TEXT_WIDTH - 30));
			long days = Math.round(ranked.getDaysSaved());
			JLabel right = label(days == 0 ? "<1" : Long.toString(days), days == 0 ? DIM : GREEN);
			right.setVerticalAlignment(JLabel.TOP);
			row.add(left, BorderLayout.CENTER);
			row.add(right, BorderLayout.EAST);
			card.add(row);
		}
		add(card);
	}

	private void road(View view)
	{
		Plan plan = view.plan;
		boolean done = view.level >= view.goalLevel;
		goal.set(view.goalLevel, view.level);
		JPanel title = new JPanel(new BorderLayout());
		title.setOpaque(false);
		title.setBorder(new EmptyBorder(8, 0, 0, 2));
		title.add(goal, BorderLayout.WEST);
		title.add(label(done ? "reached" : plan.isReached() ? Format.days(plan.getDays()) : "", DIM), BorderLayout.EAST);
		add(title);
		if (done)
		{
			return;
		}
		JPanel card = card();
		if (!plan.isReached())
		{
			card.add(text("The patches you have open can't get there. Bring back a skipped one, or unlock more above.",
				RED, FontManager.getRunescapeSmallFont()));
		}
		else
		{
			String date = LocalDate.now().plusDays((long) Math.ceil(plan.getDays())).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH));
			card.add(row("Done around", null, date, Color.WHITE));
			if (!view.ironman)
			{
				card.add(row("Supplies cost", null, Format.gp(plan.getCost()), Color.WHITE));
			}
		}
		for (Plan.Milestone milestone : plan.getMilestones())
		{
			card.add(row(milestone.getLevel() + "  " + milestone.getOption().getName(), null,
				milestone.getDay() < 1 ? "now" : "day " + Math.round(milestone.getDay()), DIM));
		}
		add(card);
	}

	private static JPanel card()
	{
		JPanel card = new JPanel(new DynamicGridLayout(0, 1, 0, 4));
		card.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		card.setBorder(new EmptyBorder(6, 6, 6, 6));
		return card;
	}

	private static JComponent heading(String left, String right)
	{
		JPanel row = new JPanel(new BorderLayout());
		row.setOpaque(false);
		row.setBorder(new EmptyBorder(8, 2, 0, 2));
		JLabel title = new JLabel(left);
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		row.add(title, BorderLayout.WEST);
		row.add(label(right, DIM), BorderLayout.EAST);
		return row;
	}

	/** A line with a name, an optional second line under it, and a value on the right. */
	private static JPanel row(String name, String under, String value, Color valueColor)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setOpaque(false);
		JPanel left = new JPanel(new DynamicGridLayout(0, 1, 0, 0));
		left.setOpaque(false);
		left.add(label(name, Color.WHITE));
		if (under != null)
		{
			left.add(label(under, DIM));
		}
		row.add(left, BorderLayout.CENTER);
		row.add(label(value, valueColor), BorderLayout.EAST);
		return row;
	}

	private static JLabel label(String text, Color color)
	{
		JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(color);
		return label;
	}

	private static JLabel text(String text, Color color, Font font)
	{
		return text(text, color, font, TEXT_WIDTH);
	}

	/** Text that wraps. Everything shown comes from this plugin, but escape it anyway since it goes in as HTML. */
	private static JLabel text(String text, Color color, Font font, int width)
	{
		String safe = text.replace("&", "&amp;").replace("<", "&lt;");
		JLabel label = new JLabel("<html><div style='width:" + width * 3 / 4 + "px'>" + safe + "</div></html>");
		label.setFont(font);
		label.setForeground(color);
		return label;
	}

	private static String kind(Slot slot)
	{
		String kind = slot.getKind().replace('_', ' ').toLowerCase(Locale.ENGLISH);
		return Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
	}

	private static void menu(JPanel row, String text, Runnable action)
	{
		JMenuItem item = new JMenuItem(text);
		item.addActionListener(e -> action.run());
		JPopupMenu popup = new JPopupMenu();
		popup.add(item);
		row.setComponentPopupMenu(popup);
	}
}
