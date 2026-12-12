package com.vinnyvangogh.buildguard;

import java.awt.BorderLayout;
import java.util.List;
import java.util.Map;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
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
		/** One-line verdict on the current attack style. */
		final String styleStatus;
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

		View(String styleStatus, List<String> warnings, boolean inParty, PartyRoster party,
			List<String> ruleLines, String ruleSource, boolean sharing,
			String importStatus, List<String> readBack, List<String> problems)
		{
			this.styleStatus = styleStatus;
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

	private final JPanel body = new JPanel();

	BuildGuardPartyPanel()
	{
		setLayout(new BorderLayout());
		setBorder(new EmptyBorder(8, 8, 8, 8));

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
		line(v.styleStatus);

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

	private void heading(String text)
	{
		JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeBoldFont());
		label.setForeground(ColorScheme.BRAND_ORANGE);
		label.setBorder(new EmptyBorder(8, 0, 2, 0));
		body.add(label);
	}

	private void line(String text)
	{
		// The html wrapper makes long lines wrap at the panel width. Text from
		// peers is escaped first: a display name or item name is data, not markup.
		JLabel label = new JLabel("<html><body style='width:180px'>" + escape(text) + "</body></html>");
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setBorder(new EmptyBorder(1, 0, 1, 0));
		body.add(label);
	}

	private static String escape(String s)
	{
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
