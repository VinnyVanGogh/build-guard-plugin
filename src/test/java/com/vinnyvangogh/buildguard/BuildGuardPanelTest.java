package com.vinnyvangogh.buildguard;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import org.junit.Assume;
import org.junit.Test;

public class BuildGuardPanelTest
{
	@Test
	public void safeStyleSaysSafe()
	{
		String text = BuildGuardPlugin.styleStatusText(Collections.emptyList(), "");
		assertTrue(text, text.startsWith("Safe"));
	}

	@Test
	public void riskyStyleNamesTheStyleAndSkill()
	{
		List<BuildRule> rules = RuleText.parse("Defence: no xp");
		assertFalse(rules.isEmpty());
		String text = BuildGuardPlugin.styleStatusText(rules, "Defensive attack style");
		assertTrue(text, text.startsWith("Breaks a rule"));
		assertTrue(text, text.contains("Defensive attack style"));
		assertTrue(text, text.contains("Defence"));
	}

	@Test
	public void noComponentIsWiderThanThePanel()
	{
		try
		{
			FontManager.getRunescapeFont();
		}
		catch (ExceptionInInitializerError | NoClassDefFoundError e)
		{
			// RuneLite's FontManager cannot read its bundled fonts in some headless
			// or sandboxed JVMs. Skipped there, not passed: it runs wherever fonts load.
			Assume.assumeNoException("FontManager cannot load fonts here", e);
			return;
		}
		BuildGuardPartyPanel panel = new BuildGuardPartyPanel();
		List<String> warnings = Arrays.asList(
			"Defensive attack style trains Defence (no xp at all)",
			"Controlled attack style trains Attack, Strength, Defence (capped at 40)");
		List<String> rules = Arrays.asList("Defence: no xp at all", "Prayer: capped at 43");
		panel.render(new BuildGuardPartyPanel.View(
			"Breaks a rule: Defensive attack style trains Defence.", warnings, false, new PartyRoster(),
			rules, "", true, "", Collections.emptyList(), Collections.emptyList()));

		int width = PluginPanel.PANEL_WIDTH;
		panel.setSize(width, 800);
		layout(panel);
		assertFits(panel, width);
	}

	private static void layout(Container c)
	{
		c.doLayout();
		for (Component child : c.getComponents())
		{
			if (child instanceof Container)
			{
				layout((Container) child);
			}
		}
	}

	private static void assertFits(Container c, int width)
	{
		for (Component child : c.getComponents())
		{
			assertTrue(child.getClass().getSimpleName() + " is " + child.getPreferredSize().width
				+ "px wide in a " + width + "px panel", child.getPreferredSize().width <= width);
			if (child instanceof Container)
			{
				assertFits((Container) child, width);
			}
		}
	}
}
