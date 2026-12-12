package com.vinnyvangogh.buildguard;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import java.util.List;
import java.util.Map;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicHTML;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/**
 * The Build Guard side panel: this player's rules, whether the current attack
 * style is safe, recent warnings, then the party's caps and levels, who is at
 * risk and who has what. Text only; it draws what it is handed.
 */
class BuildGuardPartyPanel extends PluginPanel
{
	/** What the panel draws. */
	static final class View
	{
		/** Verdict on the current attack style: text and how worried to look. */
		final PanelStatus styleStatus;
		final List<String> warnings;
		final boolean inParty;
		final PartyRoster party;
		/** This account's rules as "Attack 65/75" lines, always shown. */
		final List<String> ruleLines;
		/** "from Quest Route" while synced, else empty. */
		final String ruleSource;
		final boolean sharing;
		/** Result of the last Import from Quest Route, or empty. */
		final String importStatus;
		/** Each rule as read from the Build rules box ("Attack 65, buffer 47,000"), empty while synced. */
		final List<String> readBack;
		/** Pieces of the Build rules box that were not understood and so are not in force. */
		final List<String> problems;

		View(PanelStatus styleStatus, List<String> warnings, boolean inParty, PartyRoster party,
			List<String> ruleLines, String ruleSource, boolean sharing,
			String importStatus, List<String> readBack, List<String> problems)
		{
			this.styleStatus = styleStatus == null ? PanelStatus.SAFE : styleStatus;
			this.warnings = warnings;
			this.readBack = readBack;
			this.problems = problems;
			this.inParty = inParty;
			this.party = party;
			this.ruleLines = ruleLines;
			this.ruleSource = ruleSource;
			this.sharing = sharing;
			this.importStatus = importStatus == null ? "" : importStatus;
		}
	}

	/** Space this panel leaves on each side. */
	private static final int PADDING = 8;

	/** What a line of text may use: the sidebar's width less this panel's own padding. */
	static final int CONTENT_WIDTH = PluginPanel.PANEL_WIDTH - 2 * PADDING;

	private static final Color AMBER = new Color(255, 176, 0);

	private final JPanel body = new JPanel();

	BuildGuardPartyPanel()
	{
		setLayout(new BorderLayout());
		setBorder(new EmptyBorder(PADDING, PADDING, PADDING, PADDING));

		body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
		body.setBackground(ColorScheme.DARK_GRAY_COLOR);
		add(body, BorderLayout.CENTER);
	}

	/** Must be called on the Swing thread. */
	void render(View v)
	{
		body.removeAll();
		heading(v.ruleSource.isEmpty() ? "Build rules" : "Build rules (" + v.ruleSource + ")");
		if (v.ruleLines.isEmpty())
		{
			line("No rules yet. Add them in Build Guard's settings, or turn on Rules from Quest Route.");
		}
		for (String s : v.ruleLines)
		{
			line(s);
		}

		heading("Attack style");
		line(v.styleStatus.text(), statusColor(v.styleStatus.severity()));

		if (!v.warnings.isEmpty())
		{
			heading("Recent warnings");
			for (String warning : v.warnings)
			{
				line(warning);
			}
		}

		if (!v.readBack.isEmpty())
		{
			heading("Read from your rules box");
			for (String s : v.readBack)
			{
				line(s);
			}
		}
		if (!v.problems.isEmpty())
		{
			heading("Not understood (ignored)");
			for (String s : v.problems)
			{
				line(s);
			}
		}
		if (!v.importStatus.isEmpty())
		{
			line(v.importStatus);
		}
		if (!v.sharing)
		{
			line("Party sharing is off, so nothing here is sent to your party.");
		}
		else if (!v.inParty)
		{
			heading("Party");
			line("Not in a RuneLite Party.");
			line("Join one from the Party panel; every member needs Build Guard with sharing turned on.");
		}
		else if (v.party.isEmpty())
		{
			heading("Party");
			line("Nothing shared yet.");
			line("Members appear here once they turn on sharing in Build Guard's settings.");
		}

		renderBuilds(v.party);

		body.revalidate();
		body.repaint();
	}

	private void renderBuilds(PartyRoster roster)
	{
		if (roster.isEmpty())
		{
			return;
		}
		heading("Builds");
		for (String s : roster.memberLines())
		{
			line(s);
		}

		List<String> risks = roster.riskLines();
		if (!risks.isEmpty())
		{
			heading("At risk");
			for (String s : risks)
			{
				line(s);
			}
		}

		Map<String, List<String>> gear = roster.gearIndex();
		if (!gear.isEmpty())
		{
			heading("Who has what");
			for (Map.Entry<String, List<String>> e : gear.entrySet())
			{
				line(e.getKey() + ": " + String.join(", ", e.getValue()));
			}
		}
	}

	private static Color statusColor(StyleGuard.Severity severity)
	{
		switch (severity)
		{
			case AT_LIMIT:
				return ColorScheme.PROGRESS_ERROR_COLOR;
			case NEAR:
				return AMBER;
			default:
				return ColorScheme.PROGRESS_COMPLETE_COLOR;
		}
	}

	private void heading(String text)
	{
		JLabel label = wrapped(text);
		label.setFont(font(true));
		label.setForeground(ColorScheme.BRAND_ORANGE);
		label.setBorder(new EmptyBorder(8, 0, 2, 0));
		body.add(label);
	}

	private void line(String text)
	{
		line(text, null);
	}

	private void line(String text, Color color)
	{
		JLabel label = wrapped(text);
		label.setFont(font(false));
		if (color != null)
		{
			label.setForeground(color);
		}
		label.setBorder(new EmptyBorder(1, 0, 1, 0));
		body.add(label);
	}

	/**
	 * The html wrapper makes long text wrap at the width the panel really has
	 * ({@link #CONTENT_WIDTH}), so nothing is wider than the sidebar. Text from
	 * peers is escaped first: a display name or item name is data, not markup.
	 */
	private static JLabel wrapped(String text)
	{
		return new WrappedLabel("<html>" + escape(text) + "</html>");
	}

	/**
	 * An html label that is always {@link #CONTENT_WIDTH} wide and as tall as its
	 * text needs at that width. A CSS width on the body does not bound a JLabel's
	 * preferred width, so the size is worked out from the html view itself.
	 */
	private static final class WrappedLabel extends JLabel
	{
		WrappedLabel(String html)
		{
			super(html);
		}

		@Override
		public Dimension getPreferredSize()
		{
			Insets in = getInsets();
			javax.swing.text.View view = (javax.swing.text.View) getClientProperty(BasicHTML.propertyKey);
			if (view == null)
			{
				Dimension natural = super.getPreferredSize();
				return new Dimension(Math.min(natural.width, CONTENT_WIDTH), natural.height);
			}
			view.setSize(CONTENT_WIDTH - in.left - in.right, 0);
			int height = (int) Math.ceil(view.getPreferredSpan(javax.swing.text.View.Y_AXIS));
			return new Dimension(CONTENT_WIDTH, height + in.top + in.bottom);
		}

		@Override
		public Dimension getMinimumSize()
		{
			return getPreferredSize();
		}

		@Override
		public Dimension getMaximumSize()
		{
			return getPreferredSize();
		}
	}

	/** RuneLite's fonts, or the platform default where they cannot be loaded (headless test JVMs). */
	private static Font font(boolean bold)
	{
		try
		{
			return bold ? FontManager.getRunescapeBoldFont() : FontManager.getRunescapeSmallFont();
		}
		catch (ExceptionInInitializerError | NoClassDefFoundError e)
		{
			return new Font(Font.DIALOG, bold ? Font.BOLD : Font.PLAIN, 12);
		}
	}

	/** Longest run without a space before a line break is forced. */
	private static final int MAX_UNBROKEN = 20;

	/**
	 * Escapes text for the html label. Swing's html cannot split a word, so one
	 * long unbroken name (a display name, an item) would push the panel wider than
	 * the sidebar; a break is forced inside long runs so they wrap instead.
	 */
	static String escape(String s)
	{
		StringBuilder out = new StringBuilder(s.length() + 16);
		int run = 0;
		for (int i = 0; i < s.length(); i++)
		{
			char c = s.charAt(i);
			if (Character.isWhitespace(c))
			{
				run = 0;
			}
			else if (++run > MAX_UNBROKEN)
			{
				out.append("<br>");
				run = 1;
			}
			switch (c)
			{
				case '&':
					out.append("&amp;");
					break;
				case '<':
					out.append("&lt;");
					break;
				case '>':
					out.append("&gt;");
					break;
				default:
					out.append(c);
					break;
			}
		}
		return out.toString();
	}
}
