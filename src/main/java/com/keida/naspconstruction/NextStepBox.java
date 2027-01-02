package com.keida.naspconstruction;

import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;

/** A small on-screen box with what to do next, while the player is being shown the way. */
class NextStepBox extends SignBox
{
	private final NaspConstructionPlugin plugin;
	private final ConstructionConfig config;

	@Inject
	NextStepBox(NaspConstructionPlugin plugin, ConstructionConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		MakeView view = plugin.getMaking().getView();
		return !config.showBox() || view == null || view.now() == null ? null : draw(graphics, fill(view), Sign.GOLD);
	}

	/** Adds the lines. @return what goes above them */
	private String fill(MakeView view)
	{
		String notice = plugin.getMaking().getNotice();
		if (notice != null)
		{
			line(notice, Ui.GREEN);
		}
		line(view.getHead(), Ui.GREEN);
		WayFinder.Way way = plugin.getMaking().getWay();
		if (way != null && !view.items.isEmpty())
		{
			line(way.slot.getPlace());
		}
		if (!view.here)
		{
			view.travel.forEach(t -> line(t.getText()));
			findPath();
		}
		if (view.first != null)
		{
			line(view.first, Sign.GOLD);
		}
		if (view.items.isEmpty())
		{
			line(view.todo);
		}
		view.items.forEach((name, n) -> line(name, Format.number(n)));
		if (!view.now().recipe.isForHouse())
		{
			line("To level " + view.now().to, Format.number(view.left));
		}
		return view.now().recipe.getName();
	}

	private void findPath()
	{
		if (!plugin.hasShortestPath())
		{
			line("Get Shortest Path to see the way", Sign.GOLD);
		}
	}
}
