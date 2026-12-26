package com.keida.nasp;

import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/** A small on-screen box that only appears when there are patches to visit. */
class NextStepBox extends OverlayPanel
{
	private final NaspPlugin plugin;
	private final NaspConfig config;

	@Inject
	NextStepBox(NaspPlugin plugin, NaspConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		RunView run = plugin.getRun();
		if (run != null && config.showBox())
		{
			panelComponent.getChildren().add(TitleComponent.builder()
				.text((run.packing == null ? run.number + "/" + run.total + "  " : "") + run.stop.getPlace()).build());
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
				run.packing.getTodo().forEach(l -> panelComponent.getChildren().add(LineComponent.builder()
					.left(l.need.getName() + (l.noted && run.packing.getStep() == Packing.Step.TAKE ? ", noted" : "")).right(Format.number(run.packing.amount(l))).build()));
			}
			return super.render(graphics);
		}
		View view = plugin.getView();
		if (view == null || view.due == 0 || !config.showBox() || plugin.isQuiet())
		{
			return null;
		}
		panelComponent.getChildren().add(TitleComponent.builder().text(view.headline).build());
		panelComponent.getChildren().add(LineComponent.builder().left("Patches to visit").right(Integer.toString(view.due)).build());
		if (view.now.getMissingItems() > 0)
		{
			panelComponent.getChildren().add(LineComponent.builder().left("Items short")
				.right(Integer.toString(view.now.getMissingItems())).build());
		}
		return super.render(graphics);
	}
}
