package com.keida.nasp;

import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.ComponentConstants;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/** A small on-screen box that only appears when there are patches to visit. */
class NextStepBox extends OverlayPanel
{
	private static final int MARGIN = 8;

	private final NaspPlugin plugin;
	private final NaspConfig config;
	private final SailingGuide sailing;
	private final Deck deck;

	@Inject
	NextStepBox(NaspPlugin plugin, NaspConfig config, SailingGuide sailing, Deck deck)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		this.sailing = sailing;
		this.deck = deck;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		RunView run = plugin.getRun();
		if (run != null && config.showBox())
		{
			String title = run.packing == null ? run.number + "/" + run.total + "  " + run.stop.getPlace() : "Farming run";
			fit(graphics, title);
			panelComponent.getChildren().add(TitleComponent.builder().text(title).build());
			if (run.packing != null)
			{
				panelComponent.getChildren().add(LineComponent.builder().left(run.stop.getPlace()).leftColor(Ui.GREEN).build());
			}
			if (!run.arrived)
			{
				run.travel.forEach(t -> panelComponent.getChildren().add(LineComponent.builder().left(t).build()));
			}
			if (!run.arrived && !plugin.hasShortestPath())
			{
				panelComponent.getChildren().add(LineComponent.builder().left("Get Shortest Path to see the way").leftColor(Sign.GOLD).build());
			}
			panelComponent.getChildren().add(LineComponent.builder().left(run.todo).build());
			if (plugin.shouldDrink())
			{
				panelComponent.getChildren().add(LineComponent.builder().left("Low on energy: drink stamina").leftColor(Sign.GOLD).build());
			}
			if (run.packing != null)
			{
				boolean taking = run.packing.getStep() == Packing.Step.TAKE;
				run.packing.getTodo().forEach(l -> panelComponent.getChildren().add(LineComponent.builder()
					.left(l.need.getName() + (!taking ? "" : l.isSwap() ? ", swap the note" : l.noted ? ", noted" : ""))
					.right(Format.number(run.packing.amount(l))).build()));
			}
			return super.render(graphics);
		}
		MakeView make = plugin.getMaking().getView();
		if (make != null && make.now() != null && config.showBox())
		{
			make(graphics, make);
			return super.render(graphics);
		}
		if (sailing.isGuiding() && config.showBox() && sailing.getView() != null && sailing.getView().method != null)
		{
			sail(sailing.getView());
			fit(graphics, sailing.getView().stop == null ? sailing.getView().method.getLabel() : sailing.getView().stop.title);
			return super.render(graphics);
		}
		View view = plugin.getView();
		if (view == null || view.due == 0 || !config.showBox() || plugin.isQuiet())
		{
			return null;
		}
		fit(graphics, view.headline);
		panelComponent.getChildren().add(TitleComponent.builder().text(view.headline).build());
		panelComponent.getChildren().add(LineComponent.builder().left("Patches to visit").right(Integer.toString(view.due)).build());
		if (view.now.getMissingItems() > 0)
		{
			panelComponent.getChildren().add(LineComponent.builder().left("Items short")
				.right(Integer.toString(view.now.getMissingItems())).build());
		}
		return super.render(graphics);
	}

	private void make(Graphics2D graphics, MakeView view)
	{
		String title = view.now().recipe.getName();
		fit(graphics, title);
		panelComponent.getChildren().add(TitleComponent.builder().text(title).build());
		panelComponent.getChildren().add(LineComponent.builder().left(view.getHead()).leftColor(Ui.GREEN).build());
		view.travel.forEach(t -> panelComponent.getChildren().add(LineComponent.builder().left(t.getText()).build()));
		panelComponent.getChildren().add(LineComponent.builder().left(view.todo).build());
		panelComponent.getChildren().add(LineComponent.builder().left("To level " + view.now().to).right(Format.number(view.left)).build());
	}

	/** Widens the box when its title wouldn't fit. */
	private void fit(Graphics2D graphics, String title)
	{
		int width = graphics.getFontMetrics().stringWidth(title) + 2 * MARGIN;
		panelComponent.setPreferredSize(new Dimension(Math.max(ComponentConstants.STANDARD_WIDTH, width), 0));
	}

	private void sail(SailingView view)
	{
		panelComponent.getChildren().add(TitleComponent.builder().text(view.stop == null || view.racing ? view.method.getLabel() : view.stop.title).build());
		if (view.stop != null && !view.racing)
		{
			if (!view.arrived)
			{
				view.travel.forEach(t -> panelComponent.getChildren().add(LineComponent.builder().left(t).build()));
			}
			if (!plugin.hasShortestPath())
			{
				panelComponent.getChildren().add(LineComponent.builder().left("Get Shortest Path to see the way").leftColor(Sign.GOLD).build());
			}
			if (deck.isTrimming())
			{
				panelComponent.getChildren().add(LineComponent.builder().left("Trim the sails!").leftColor(Ui.GREEN).build());
			}
			if (deck.getTodo() != null)
			{
				panelComponent.getChildren().add(LineComponent.builder().left(deck.getTodo()).leftColor(deck.isClose() ? Ui.GREEN : Sign.GOLD).build());
			}
			view.stop.todo.forEach(t -> panelComponent.getChildren().add(LineComponent.builder().left(t).build()));
		}
		panelComponent.getChildren().add(LineComponent.builder().left("xp/h").right((view.actual > 0 ? Format.xp(view.actual) : "?") + " of " + Format.xp(view.suggested)).build());
	}
}
