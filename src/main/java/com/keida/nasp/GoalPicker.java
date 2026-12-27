package com.keida.nasp;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** "Road to 99", where the 99 can be typed over or nudged up and down. */
class GoalPicker extends JPanel
{
	private static final int HIGHEST = 99;

	private final JTextField field = new JTextField(2);
	private final IntConsumer onChange;
	private final Runnable onDone;
	private int goal = HIGHEST;
	private int level = 1;
	/** A goal picked here that the plan hasn't caught up with yet, or 0. */
	private int picked;

	/**
	 * @param onChange called with a new goal, only when it's different
	 * @param onDone called when the player stops typing, whether or not anything changed
	 */
	GoalPicker(IntConsumer onChange, Runnable onDone)
	{
		super(new FlowLayout(FlowLayout.LEFT, 2, 0));
		this.onChange = onChange;
		this.onDone = onDone;
		setOpaque(false);

		JLabel title = new JLabel("Road to ");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);

		field.setFont(FontManager.getRunescapeBoldFont());
		field.setForeground(Sign.GOLD);
		field.setCaretColor(Sign.GOLD);
		field.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		field.setHorizontalAlignment(JTextField.CENTER);
		field.setBorder(BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR));
		field.setPreferredSize(new Dimension(28, 20));
		field.setToolTipText("Type the level you're aiming for and press Enter");
		// Letting go of the field also saves it, and lets the panel redraw again.
		setFocusable(true);
		field.addActionListener(e -> requestFocusInWindow());
		field.addFocusListener(new FocusAdapter()
		{
			@Override
			public void focusGained(FocusEvent e)
			{
				field.selectAll();
			}

			@Override
			public void focusLost(FocusEvent e)
			{
				commit();
			}
		});

		add(title);
		add(nudge("-", -1));
		add(field);
		add(nudge("+", 1));
	}

	/** A small square button. */
	static JButton small(String text)
	{
		JButton button = new JButton(text);
		button.setFont(FontManager.getRunescapeBoldFont().deriveFont(Font.PLAIN));
		button.setMargin(new Insets(0, 0, 0, 0));
		button.setPreferredSize(new Dimension(20, 20));
		button.setFocusable(false);
		return button;
	}

	private JButton nudge(String text, int by)
	{
		JButton button = small(text);
		button.addActionListener(e -> change(goal + by));
		return button;
	}

	/** Whether the player is typing, when the panel shouldn't be redrawn under them. */
	boolean isTyping()
	{
		return field.isFocusOwner();
	}

	void set(int newGoal, int currentLevel)
	{
		level = currentLevel;
		if (picked != 0 && picked != newGoal)
		{
			// This plan was started before the last click. The right one is on its way.
			return;
		}
		picked = 0;
		goal = newGoal;
		field.setText(Integer.toString(newGoal));
	}

	private void commit()
	{
		change(parse(field.getText(), goal));
		onDone.run();
	}

	private void change(int wanted)
	{
		int next = clamp(wanted, level);
		field.setText(Integer.toString(next));
		if (next != goal)
		{
			goal = next;
			picked = next;
			onChange.accept(next);
		}
	}

	/** Anything that isn't a number leaves the goal as it was. */
	static int parse(String text, int before)
	{
		try
		{
			return Integer.parseInt(text.trim());
		}
		catch (NumberFormatException e)
		{
			return before;
		}
	}

	/** A goal is always above the current level, except at 99 where there's nowhere left to go. */
	static int clamp(int wanted, int level)
	{
		return Math.max(Math.min(HIGHEST, level + 1), Math.min(HIGHEST, wanted));
	}
}
