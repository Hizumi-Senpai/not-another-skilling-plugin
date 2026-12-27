package com.keida.nasp;

import static com.keida.nasp.Ui.GREEN;
import static com.keida.nasp.Ui.RED;
import static com.keida.nasp.Ui.TEXT_WIDTH;
import static com.keida.nasp.Ui.button;
import static com.keida.nasp.Ui.card;
import static com.keida.nasp.Ui.label;
import static com.keida.nasp.Ui.line;
import static com.keida.nasp.Ui.look;
import static com.keida.nasp.Ui.names;
import static com.keida.nasp.Ui.note;
import static com.keida.nasp.Ui.row;
import static com.keida.nasp.Ui.small;
import static com.keida.nasp.Ui.stack;
import static com.keida.nasp.Ui.text;
import static com.keida.nasp.Ui.title;
import static com.keida.nasp.Ui.wrap;

import com.keida.nasp.core.BuyList;
import com.keida.nasp.core.Option;
import com.keida.nasp.core.Picks;
import com.keida.nasp.core.Plan;
import com.keida.nasp.core.RankedUnlock;
import com.keida.nasp.core.Slot;
import com.keida.nasp.core.Supply;
import com.keida.nasp.farming.CropPack;
import com.keida.nasp.farming.FarmingPack;
import com.keida.nasp.farming.GardenPie;
import com.keida.nasp.farming.Hespori;
import com.keida.nasp.farming.PatchReading;
import com.keida.nasp.hunter.BirdHouses;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;

/** The Farming page: what to do now, the patches, what to plant and buy, unlocks, and the road to the goal. */
class NaspPanel extends Page
{
	private static final Color SKILL = new Color(111, 191, 74);
	private static final Color READY_BACK = new Color(44, 74, 32);
	private static final int SWITCH_TEXT_WIDTH = 160;
	private static final int UNLOCKS_SHOWN = 6;
	/** How many stops the list shows before it's folded. */
	private static final int STOPS_SHOWN = 5;
	private static final int BOARD_COLUMNS = 6;
	private static final int BAG_COLUMNS = 7;

	private final Consumer<Slot> showTheWay;
	private final BiConsumer<Slot, Boolean> setSkipped;
	private final BiConsumer<Extra, Boolean> setExtra;
	private final Runnable startRun;
	private final Runnable nextStop;
	private final Runnable snooze;
	private final Runnable turnOff;
	private final BiConsumer<String, Option> pick;
	private Runnable hespori = () ->
	{
	};
	/** Whether runs start by themselves, what to say about it, and what the snooze button says. */
	private boolean auto;
	private String autoNote = "";
	private String snoozeLabel = "Snooze";
	private View view;
	private RunView run;
	private boolean running;

	/**
	 * @param icons puts an item's picture on a label
	 * @param showTheWay called with a patch the player clicked
	 * @param setSkipped called when the player skips a patch (true) or brings it back (false)
	 * @param setExtra called when the player flips one of the switches
	 * @param pick called with a kind of tree and which one to plant, or null for whatever the plan says
	 */
	NaspPanel(BiConsumer<JLabel, Integer> icons, Consumer<Slot> showTheWay, BiConsumer<Slot, Boolean> setSkipped, BiConsumer<Extra, Boolean> setExtra,
		Runnable startRun, Runnable nextStop, Runnable snooze, Runnable turnOff, IntConsumer setGoal, BiConsumer<String, Option> pick)
	{
		super(icons, SKILL, "farm.png", setGoal);
		this.showTheWay = showTheWay;
		this.setSkipped = setSkipped;
		this.setExtra = setExtra;
		this.startRun = startRun;
		this.nextStop = nextStop;
		this.snooze = snooze;
		this.turnOff = turnOff;
		this.pick = pick;
	}

	/** @param start starts a trip to the Hespori */
	void setHespori(Runnable start)
	{
		hespori = start;
	}

	/** Shows on the next {@link #show}. */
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
		this.view = view;
		this.run = run;
		this.running = running;
		refresh();
	}

	@Override
	void fill()
	{
		if (view == null)
		{
			JPanel card = Ui.hero();
			card.add(title("Yes, another one."));
			card.add(note("Log in and I'll work out what to do next, what to buy and what to unlock on the way to 99 Farming."));
			add(Ui.finish(card));
			return;
		}
		header(view.level, view.goalLevel, view.progress);
		tabs("Run", "Shop", "Plan");
		if (running)
		{
			add(Ui.finish(runCard()));
		}
		if (isOn(0))
		{
			if (!running)
			{
				add(Ui.finish(nextStep()));
				hespori();
			}
			patches();
			if (view.on.stream().noneMatch(Extra::hasStops) && !isOn(2))
			{
				// The switches are on another tab, but there's nothing else to do here.
				extras();
			}
		}
		if (isOn(1))
		{
			choices();
			buyList();
		}
		if (isOn(2))
		{
			extras();
			unlocks();
			road();
		}
	}

	private JPanel runCard()
	{
		JPanel card = Ui.hero();
		if (run == null)
		{
			card.add(title("Finding the quickest way..."));
			card.add(quietButtons());
			return card;
		}
		if (run.packing != null)
		{
			packing(card);
			return card;
		}
		card.add(note("Stop " + run.number + " of " + run.total));
		card.add(Ui.bar((run.number - 1.0) / run.total, run.total, 6, Ui.accent()));
		card.add(title(run.stop.getPlace()));
		if (!run.arrived)
		{
			travel(card);
		}
		card.add(wrap(run.todo, run.arrived ? look().now : look().text, small(), TEXT_WIDTH));
		run.after.forEach(step -> card.add(note("then " + step.toLowerCase(Locale.ENGLISH))));
		card.add(Ui.mainButton("Next stop", nextStop));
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
	private void packing(JPanel card)
	{
		Packing packing = run.packing;
		card.add(title(run.todo));
		if (run.trip != null)
		{
			card.add(note(run.trip + ". It won't all fit in one inventory, so I'll bring you back for the rest."));
		}
		if (!run.arrived)
		{
			card.add(text("Go to: " + run.stop.getPlace()));
			travel(card);
		}
		boolean taking = packing.getStep() == Packing.Step.TAKE;
		switch (packing.getStep())
		{
			case CHECK:
				card.add(note("Open it so I can see what you already have." + (run.stop == Banks.EXCHANGE
					? " You looked short last time, so use the one at the Exchange." : "")));
				break;
			case BUY:
				card.add(note("About " + Format.gp(packing.getCost()) + ". Collect saplings as items and not as notes, or to your bank and then open it, so I see them arrive."));
				break;
			default:
				if (look() == Look.BOARD || look() == Look.ALMANAC)
				{
					card.add(bag(packing));
				}
				card.add(note("Uses " + packing.getSlots() + " of " + Packing.INVENTORY + " slots. Take payments as notes, but not the saplings."));
				if (packing.getToTake().stream().anyMatch(Packing.Line::isSwap))
				{
					card.add(wrap("Noted saplings can't be planted. Deposit them and take them out as items, or use the note on a banker.", look().now, small(), TEXT_WIDTH));
				}
				if (packing.getNote() != null)
				{
					card.add(note(packing.getNote()));
				}
				if (packing.getTip() != null)
				{
					card.add(wrap(packing.getTip(), look().now, small(), TEXT_WIDTH));
				}
				if (run.slotsToClear > 0)
				{
					String spare = packing.getSpare();
					card.add(wrap("Make room by putting " + run.slotsToClear + (run.slotsToClear == 1 ? " thing" : " things") + " in the bank."
						+ (spare == null ? "" : " This trip doesn't need: " + spare + "."), RED, small(), TEXT_WIDTH));
				}
		}
		for (Packing.Line line : packing.getTodo())
		{
			int amount = packing.amount(line);
			card.add(withIcon(row(Format.number(amount) + " x " + line.need.getName(), taking && line.isSwap() ? "swap your note" : taking && line.noted ? "as notes" : null,
				packing.getStep() == Packing.Step.BUY ? Format.gp(amount * line.price) : "", look().dim), line.need.getItemId()));
		}
		card.add(button("Go anyway", nextStop));
		card.add(quietButtons());
	}

	/** The inventory as it should end up, with what isn't in it yet faded. */
	private JComponent bag(Packing packing)
	{
		JPanel bag = new JPanel(new GridLayout(0, BAG_COLUMNS, 2, 2));
		bag.setOpaque(false);
		for (Packing.Line line : packing.getInBag())
		{
			for (int i = line.getSlots(); i > 0; i--)
			{
				bag.add(new ItemTile(icons, line.need.getItemId(), 28, look().back, look().line, i <= line.slotsStillNeeded(), 0));
			}
		}
		return bag;
	}

	private void travel(JPanel card)
	{
		run.travel.forEach(leg -> card.add(text("> " + leg)));
		if (!run.pathFound && !hasAdvice())
		{
			card.add(note("Shortest Path didn't find a way there, so follow the arrow or your map."));
		}
	}

	/** The boss, when there's something to do there. */
	private void hespori()
	{
		boolean seed = view.planting.containsKey(Hespori.SLOT.getKey());
		if (view.hespori == null || !view.hespori.isDue() || view.hespori.getState() == PatchReading.State.UNSEEN || (view.hespori.getState() == PatchReading.State.EMPTY && !seed))
		{
			return;
		}
		boolean fight = view.hespori.getState() == PatchReading.State.READY;
		JPanel card = card();
		card.add(label("Hespori", look().title));
		card.add(text(fight ? "Ready to fight." : view.notes.get(Extra.HESPORI) + "."));
		if (fight)
		{
			card.add(note(Hespori.GEAR + (seed ? " You have a seed to plant after." : "")));
		}
		card.add(button("Show me the way", hespori));
		add(card);
	}

	private JPanel nextStep()
	{
		JPanel card = Ui.hero();
		card.add(title(view.headline));
		card.add(text(view.detail));
		if (view.due > 0)
		{
			if (view.worth > 0)
			{
				card.add(row("XP once grown", null, Format.xp(view.worth), look().text));
			}
			card.add(Ui.mainButton("Start run", startRun));
		}
		if (view.due > 0 || auto)
		{
			card.add(note(autoNote));
		}
		if (auto)
		{
			card.add(button("Turn off auto-start", turnOff));
		}
		return card;
	}

	/** Switches for what runs are for. */
	private void extras()
	{
		String on = view.on.stream().filter(e -> e.hasStops() && !view.locked.contains(e)).map(e -> e.label).collect(Collectors.joining(", "));
		JPanel card = section("On your runs", on.length() > 20 ? on.split(", ").length + " on" : on.isEmpty() ? "nothing" : on.toLowerCase(Locale.ENGLISH), on.isEmpty());
		if (card == null)
		{
			return;
		}
		boolean any = false;
		for (Extra extra : Extra.values())
		{
			if (extra == Extra.SHORT_RUNS && (!any || !view.on.contains(Extra.TREES)) || extra == Extra.FRUIT && !hasFruit()
				|| extra == Extra.PIE && !(view.on.contains(Extra.TREES) && GardenPie.isUseful(view.level)))
			{
				continue;
			}
			boolean locked = view.locked.contains(extra);
			boolean flipped = view.on.contains(extra);
			any |= extra != Extra.TREES && extra.hasStops() && flipped && !locked;
			JPanel text = stack(0);
			text.add(label(extra.label, locked ? look().dim : look().text));
			text.add(wrap(view.notes.getOrDefault(extra, extra.pitch), look().dim, small(), SWITCH_TEXT_WIDTH));
			card.add(new SwitchRow(text, flipped, locked ? null : () -> setExtra.accept(extra, !flipped)));
		}
	}

	private boolean hasFruit()
	{
		return view.on.contains(Extra.TREES) && view.patches.keySet().stream().anyMatch(s -> FarmingPack.bearsFruit(s.getKind()));
	}

	private void patches()
	{
		if (view.patches.isEmpty() && view.skipped.isEmpty())
		{
			return;
		}
		List<Slot> stops = view.patches.keySet().stream()
			.sorted(Comparator.comparingLong(s -> isNext(s) ? -2 : view.patches.get(s).isDue() ? -1 : view.patches.get(s).getMinutesLeft()))
			.collect(Collectors.toList());
		String name = view.extras.isEmpty() ? "Patches" : "Stops";
		JPanel card = section(name, view.due + " to visit", true);
		if (card == null)
		{
			return;
		}
		if (look() == Look.BOARD)
		{
			board(card, stops);
			return;
		}
		if (look() == Look.ALMANAC)
		{
			kinds(card, stops);
		}
		else
		{
			stops.stream().limit(STOPS_SHOWN).forEach(s -> card.add(patch(s)));
			if (stops.size() > STOPS_SHOWN)
			{
				if (fold(card, stops.size() - STOPS_SHOWN + " more", look().dim, "", look().dim, false) == null)
				{
					return;
				}
				stops.stream().skip(STOPS_SHOWN).forEach(s -> card.add(patch(s)));
			}
		}
		view.skipped.forEach(s -> card.add(prepare(row(s.getPlace(), kind(s), "skipped", look().dim), s)));
	}

	private boolean isNext(Slot slot)
	{
		return run != null && run.stop.equals(slot);
	}

	/** Every patch as a tile: green when it's ready, with a bar while it grows. */
	private void board(JPanel card, List<Slot> stops)
	{
		JPanel detail = stack(0);
		JPanel board = new JPanel(new GridLayout(0, BOARD_COLUMNS, 3, 3));
		board.setOpaque(false);
		List<Slot> all = new ArrayList<>(stops);
		all.addAll(view.skipped);
		for (Slot slot : all)
		{
			PatchReading reading = view.patches.get(slot);
			boolean due = reading != null && reading.isDue();
			Option crop = reading == null || reading.getCrop() == null ? view.planting.get(slot.getKey()) : reading.getCrop();
			double part = reading == null || due || crop == null || crop.getMinutes() == 0 ? 0
				: Math.max(0.05, Math.min(1, 1 - (double) reading.getMinutesLeft() / crop.getMinutes()));
			ItemTile tile = new ItemTile(icons, Pictures.of(slot.getKind(), crop), 36, due ? READY_BACK : look().back,
				isNext(slot) ? look().now : isBad(reading) ? RED : due ? SKILL : look().line, !due, part);
			tile.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mouseEntered(MouseEvent e)
				{
					tell(detail, slot);
				}
			});
			board.add(prepare(tile, slot));
		}
		card.add(board);
		tell(detail, all.get(0));
		card.add(detail);
	}

	private void tell(JPanel detail, Slot slot)
	{
		detail.removeAll();
		detail.add(view.patches.containsKey(slot) ? describe(slot) : row(slot.getPlace(), kind(slot), "skipped", look().dim));
		detail.revalidate();
		detail.repaint();
	}

	/** One line for each kind of patch, with a pip for each. Clicking it shows them all. */
	private void kinds(JPanel card, List<Slot> stops)
	{
		Map<String, List<Slot>> kinds = new LinkedHashMap<>();
		view.patches.keySet().forEach(s -> kinds.computeIfAbsent(kind(s), k -> new ArrayList<>()));
		stops.forEach(s -> kinds.get(kind(s)).add(s));
		kinds.forEach((name, slots) ->
		{
			long ready = slots.stream().filter(s -> view.patches.get(s).isDue()).count();
			boolean open = fold(card, name, look().title, ready > 0 ? ready + " ready" : Format.time(view.patches.get(slots.get(0)).getMinutesLeft()),
				ready > 0 ? GREEN : look().dim, false) != null;
			JPanel pips = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 0));
			pips.setOpaque(false);
			for (Slot slot : slots)
			{
				PatchReading reading = view.patches.get(slot);
				JPanel pip = new JPanel();
				pip.setPreferredSize(new Dimension(14, 7));
				pip.setBackground(isNext(slot) ? look().now : isBad(reading) ? RED : reading.isDue() ? SKILL : Ui.BLUE.darker());
				pip.setToolTipText(slot.getPlace());
				pips.add(pip);
			}
			card.add(pips);
			if (open)
			{
				slots.forEach(s -> card.add(patch(s)));
			}
		});
	}

	private JPanel patch(Slot slot)
	{
		return prepare(describe(slot), slot);
	}

	private JPanel describe(Slot slot)
	{
		PatchReading reading = view.patches.get(slot);
		boolean growing = !reading.isDue();
		String crop = reading.getCrop() == null ? kind(slot) : reading.getCrop().getName();
		if (slot.equals(view.contract))
		{
			crop += ", contract";
		}
		if (growing)
		{
			crop += ", " + Format.clock(LocalDateTime.now(), reading.getMinutesLeft());
		}
		return row(slot.getPlace(), crop, isNext(slot) ? "next stop" : growing ? Format.time(reading.getMinutesLeft()) : status(slot, reading),
			isNext(slot) ? look().now : growing ? look().dim : isBad(reading) ? RED : GREEN);
	}

	private static boolean isBad(PatchReading reading)
	{
		return reading != null && (reading.getState() == PatchReading.State.DEAD || reading.getState() == PatchReading.State.DISEASED);
	}

	/** A click goes there, and a right-click has the way to skip it or bring it back. */
	private JPanel prepare(JPanel row, Slot slot)
	{
		boolean skipped = view.skipped.contains(slot);
		JMenuItem item = new JMenuItem((skipped ? "Bring back " : "Skip ") + slot.getPlace() + " (" + kind(slot).toLowerCase(Locale.ENGLISH) + ")");
		item.addActionListener(e -> setSkipped.accept(slot, !skipped));
		JPopupMenu popup = new JPopupMenu();
		popup.add(item);
		row.setComponentPopupMenu(popup);
		if (!skipped)
		{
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
		}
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

	/** What to plant, with a way to go for something cheaper. */
	private void choices()
	{
		JPanel card = view.choices.isEmpty() ? null : section("What to plant", "", true);
		if (card == null)
		{
			return;
		}
		boolean tiles = look() == Look.BOARD;
		JPanel grid = new JPanel(new GridLayout(0, 3, 4, 6));
		grid.setOpaque(false);
		for (Picks.Choice choice : view.choices)
		{
			Option now = choice.getNow();
			long price = price(now.getPlant()) + price(now.getPayment());
			String cost = view.ironman || price <= 0 ? "" : Format.gp(price);
			String xp = Format.number((long) now.getXp()) + " xp";
			JPanel steps = new JPanel(new GridLayout(1, 2, 2, 0));
			steps.setOpaque(false);
			steps.add(step("-", choice, choice.getCheaper()));
			steps.add(step("+", choice, choice.getBetter()));
			Color color = choice.isPicked() ? look().now : look().text;
			if (tiles)
			{
				JPanel tile = stack(2);
				tile.add(new ItemTile(icons, Pictures.of(now.getKind(), now), 34, look().back, choice.isPicked() ? look().now : look().line, false, 0));
				tile.add(label(now.getName(), color));
				tile.add(label(cost.isEmpty() ? xp : cost, look().dim));
				tile.add(steps);
				tile.setToolTipText(xp + (cost.isEmpty() ? "" : ", " + cost + " each"));
				grid.add(tile);
				continue;
			}
			card.add(withIcon(line(null, names(now.getName(), color, xp + (cost.isEmpty() ? "" : ", " + cost)), steps),
				Pictures.of(now.getKind(), now)));
		}
		if (tiles)
		{
			card.add(grid);
		}
	}

	private JComponent step(String text, Picks.Choice choice, Option to)
	{
		JLabel button = Ui.pressable(text, look().line, to == null ? null : () -> pick.accept(to.getKind(), choice.asPick(to)));
		if (to != null)
		{
			button.setToolTipText("Plant " + to.getName().toLowerCase(Locale.ENGLISH) + " instead");
		}
		return button;
	}

	private long price(Supply supply)
	{
		return supply == null ? 0 : view.prices.getOrDefault(supply.getItemId(), 0L) * supply.getQuantity();
	}

	private void buyList()
	{
		if (view.buy.getLines().isEmpty())
		{
			return;
		}
		List<BuyList.Line> missing = view.buy.getLines().stream().filter(l -> l.getMissing() > 0).collect(Collectors.toList());
		JPanel card = section((view.ironman ? "Gather for " : "Buy for ") + (view.buyDays == 1 ? "today" : view.buyDays + " days"),
			missing.isEmpty() ? "got it all" : view.ironman ? missing.size() + " things" : Format.gp(view.buy.getCost()), false);
		if (card == null)
		{
			return;
		}
		if (!view.bankSeen)
		{
			card.add(wrap("Open your bank once and I'll take off what you already own.", look().now, small(), TEXT_WIDTH));
		}
		if (missing.isEmpty())
		{
			card.add(wrap("You already own all of it.", GREEN, small(), TEXT_WIDTH));
		}
		for (BuyList.Line line : missing)
		{
			card.add(withIcon(row(line.getMissing() + " x " + line.getNeed().getName(),
				line.getHave() > 0 ? "have " + line.getHave() + " of " + line.getNeed().getQuantity() : null,
				view.ironman ? "" : Format.gp(line.getCost()), look().dim), line.getNeed().getItemId()));
		}
	}

	private void unlocks()
	{
		List<RankedUnlock> shown = view.unlocks.stream().limit(UNLOCKS_SHOWN).collect(Collectors.toList());
		JPanel card = shown.isEmpty() || view.level >= view.goalLevel ? null : section("Worth unlocking", "days saved", false);
		if (card == null)
		{
			return;
		}
		for (RankedUnlock ranked : shown)
		{
			String opens = ranked.getUnlock().getOpens();
			String why = opens != null ? opens : "+" + Format.number(ranked.getUnlock().getXpReward()) + " Farming XP";
			if (!ranked.canDoNow())
			{
				why = "At " + ranked.getUnlock().getLevel() + " Farming: " + why;
			}
			JPanel left = stack(0);
			left.add(wrap(ranked.getUnlock().getNeed().getLabel(), look().text, small(), TEXT_WIDTH - 30));
			left.add(wrap(why, look().dim, small(), TEXT_WIDTH - 30));
			long days = Math.round(ranked.getDaysSaved());
			JLabel right = label(days == 0 ? "<1" : Long.toString(days), days == 0 ? look().dim : GREEN);
			right.setVerticalAlignment(JLabel.TOP);
			JPanel row = line(null, left, right);
			row.setToolTipText("Only the Farming level is checked here. Quest Helper lists everything else it needs.");
			card.add(row);
		}
	}

	private void road()
	{
		if (!view.on.contains(Extra.TREES))
		{
			// It goes by trees alone.
			return;
		}
		Plan plan = view.plan;
		boolean done = view.level >= view.goalLevel;
		JPanel card = section("Road to " + view.goalLevel, done ? "reached" : plan.isReached() ? Format.days(plan.getDays()) : "can't get there", false);
		if (card == null)
		{
			return;
		}
		if (done)
		{
			card.add(note("You're there. Set a higher goal at the top when you want one."));
			return;
		}
		if (!plan.isReached())
		{
			card.add(wrap("The patches you have open can't get there. Bring back a skipped one, or unlock more above.", RED, small(), TEXT_WIDTH));
		}
		else
		{
			String date = LocalDate.now().plusDays((long) Math.ceil(plan.getDays())).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH));
			card.add(row("Done around", null, date, look().text));
			if (!view.ironman)
			{
				card.add(row("Supplies cost", null, Format.gp(plan.getCost()), look().text));
			}
		}
		for (Plan.Milestone milestone : plan.getMilestones())
		{
			card.add(row(milestone.getLevel() + "  " + milestone.getOption().getName(), null,
				milestone.getDay() < 1 ? "now" : "day " + Math.round(milestone.getDay()), look().dim));
		}
	}

	private static String kind(Slot slot)
	{
		String kind = slot.getKind().replace('_', ' ').toLowerCase(Locale.ENGLISH);
		return Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
	}
}
