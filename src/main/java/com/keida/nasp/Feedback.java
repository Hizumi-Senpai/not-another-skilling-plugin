package com.keida.nasp;

import java.awt.Color;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.util.LinkBrowser;

/** Two ways to say that something's off, with what we'd ask about filled in. The plugin itself never sends anything. */
final class Feedback
{
	static final String VERSION = "0.26.0";
	private static final String ISSUES = "https://github.com/Hizumi-Senpai/not-another-skilling-plugin/issues/new?body=";
	private static final String QUESTION = "What happened, and what did you expect? A screenshot helps a lot.\n\n\n\n---\n";

	private Feedback()
	{
	}

	/** @param details what the plugin was up to. Nothing in it says who the player is */
	static JComponent row(Supplier<String> details)
	{
		JPanel buttons = new JPanel(new GridLayout(1, 2, 4, 0));
		buttons.setOpaque(false);
		JComponent report = Ui.button("Report on GitHub", () -> LinkBrowser.browse(link(details.get())));
		report.setToolTipText("Opens a page to write on in your browser. Takes a GitHub account.");
		buttons.add(report);
		JLabel copy = Ui.label("Copy for Discord", Color.WHITE);
		copy.setToolTipText("Copies what the plugin was doing, to paste with your message.");
		buttons.add(Ui.asButton(copy, Ui.look().line, () ->
		{
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(details.get()), null);
			copy.setText("Copied!");
		}));
		JPanel row = Ui.stack(3);
		row.setBorder(new EmptyBorder(8, 0, 0, 0));
		row.add(Ui.label("Something off, or an idea?", Ui.look().dim));
		row.add(buttons);
		return row;
	}

	static String link(String details)
	{
		return ISSUES + URLEncoder.encode(QUESTION + details, StandardCharsets.UTF_8);
	}
}
