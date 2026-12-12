package com.vinnyvangogh.buildguard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JLabel;
import net.runelite.api.Skill;
import net.runelite.client.ui.PluginPanel;
import org.junit.Test;

public class BuildGuardPanelTest
{
	private static final Set<Skill> ATTACK = EnumSet.of(Skill.ATTACK);
	private static final int DEFAULT_BUFFER = StyleGuard.DEFAULT_XP_BUFFER;

	private static SkillXp xpOf(Skill skill, int xp)
	{
		Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
		Map<Skill, Integer> rawXp = new EnumMap<>(Skill.class);
		levels.put(skill, Math.min(99, XpTable.levelFor(xp)));
		rawXp.put(skill, xp);
		return SkillXp.of(levels, rawXp);
	}

	private static StyleGuard.Assessment attackAt(String rules, int xp)
	{
		return StyleGuard.assess(ATTACK, RuleText.parse(rules), xpOf(Skill.ATTACK, xp), DEFAULT_BUFFER);
	}

	// --- status line ---

	@Test
	public void safeStyleSaysSafe()
	{
		PanelStatus status = PanelStatus.of("Accurate", attackAt("Attack: 65", 449_428));
		assertSame(PanelStatus.SAFE, status);
		assertEquals(StyleGuard.Severity.NONE, status.severity());
		assertTrue(status.text(), status.text().startsWith("Safe"));
	}

	@Test
	public void nearCapIsAmberAndSaysHowMuchXpIsLeft()
	{
		// Safe limit for cap 65 with the default 2,000 buffer is 494,254.
		PanelStatus status = PanelStatus.of("Aggressive", attackAt("Attack: 65", 493_254));
		assertEquals(StyleGuard.Severity.NEAR, status.severity());
		assertFalse(status.text(), status.text().startsWith("Safe"));
		assertTrue(status.text(), status.text().startsWith("Near a cap"));
		assertTrue(status.text(), status.text().contains("Aggressive"));
		assertTrue(status.text(), status.text().contains("Attack"));
		assertTrue(status.text(), status.text().contains("1,000 XP to safe limit"));
	}

	@Test
	public void atTheSafeLimitIsRed()
	{
		PanelStatus status = PanelStatus.of("Aggressive", attackAt("Attack: 65", 494_254));
		assertEquals(StyleGuard.Severity.AT_LIMIT, status.severity());
		assertTrue(status.text(), status.text().startsWith("Breaks a rule"));
		assertTrue(status.text(), status.text().contains("at safe limit"));
	}

	@Test
	public void pastTheCapIsRed()
	{
		PanelStatus status = PanelStatus.of("Aggressive", attackAt("Attack: 65", 500_000));
		assertEquals(StyleGuard.Severity.AT_LIMIT, status.severity());
		assertTrue(status.text(), status.text().contains("past cap 65"));
	}

	@Test
	public void noXpRuleIsRedWhateverTheXp()
	{
		PanelStatus status = PanelStatus.of("Defensive", StyleGuard.assess(
			EnumSet.of(Skill.DEFENCE), RuleText.parse("Defence: no xp"), xpOf(Skill.DEFENCE, 0), DEFAULT_BUFFER));
		assertEquals(StyleGuard.Severity.AT_LIMIT, status.severity());
		assertTrue(status.text(), status.text().contains("Defence"));
		assertTrue(status.text(), status.text().contains("no xp at all"));
	}

	@Test
	public void perRuleBufferOverrideDecidesWhenItIsNear()
	{
		// 493,000 XP: 1,254 left to the default-buffer limit, 1,754 to the 1,500-buffer one.
		assertEquals(StyleGuard.Severity.NEAR,
			PanelStatus.of("Aggressive", attackAt("Attack: 65", 493_000)).severity());
		assertEquals(StyleGuard.Severity.NONE,
			PanelStatus.of("Aggressive", attackAt("Attack: 65 buffer 1500", 493_000)).severity());

		PanelStatus near = PanelStatus.of("Aggressive", attackAt("Attack: 65 buffer 1500", 494_000));
		assertEquals(StyleGuard.Severity.NEAR, near.severity());
		assertTrue(near.text(), near.text().contains("754 XP to safe limit"));
	}

	@Test
	public void ruleLineShowsAPerRuleBufferOverride()
	{
		BuildRule override = RuleText.parse("Attack: 65 buffer 1500").get(0);
		BuildRule plain = RuleText.parse("Attack: 65").get(0);
		assertEquals("Attack 60/65 (buffer 1,500 xp)", BuildGuardPlugin.ruleLine(override, "60"));
		assertEquals("Attack 60/65", BuildGuardPlugin.ruleLine(plain, "60"));
	}

	// --- recent warnings ---

	@Test
	public void nearCapIsLoggedOncePerSkillNotOnEveryXpDrop()
	{
		WarningLog log = new WarningLog();
		assertEquals(0, log.observe("Aggressive", attackAt("Attack: 65", 449_428)));
		assertTrue(log.snapshot().isEmpty());

		assertEquals(1, log.observe("Aggressive", attackAt("Attack: 65", 493_254)));
		assertEquals(0, log.observe("Aggressive", attackAt("Attack: 65", 493_300)));
		assertEquals(0, log.observe("Aggressive", attackAt("Attack: 65", 493_400)));
		assertEquals(1, log.snapshot().size());
		assertTrue(log.snapshot().get(0), log.snapshot().get(0).contains("XP to safe limit"));
	}

	@Test
	public void goingFromNearToAtLimitIsLoggedOnceMore()
	{
		WarningLog log = new WarningLog();
		log.observe("Aggressive", attackAt("Attack: 65", 493_254));
		assertEquals(1, log.observe("Aggressive", attackAt("Attack: 65", 494_254)));
		assertEquals(0, log.observe("Aggressive", attackAt("Attack: 65", 494_300)));
		List<String> lines = log.snapshot();
		assertEquals(2, lines.size());
		assertTrue(lines.get(0), lines.get(0).contains("at safe limit"));
		assertTrue(lines.get(1), lines.get(1).contains("XP to safe limit"));
	}

	@Test
	public void switchingAwayAndBackLogsAgain()
	{
		WarningLog log = new WarningLog();
		log.observe("Aggressive", attackAt("Attack: 65", 493_254));
		// A style that trains nothing the rules restrict.
		log.observe("Ranged", StyleGuard.assess(EnumSet.of(Skill.RANGED), RuleText.parse("Attack: 65"),
			xpOf(Skill.ATTACK, 493_254), DEFAULT_BUFFER));
		assertEquals(1, log.observe("Aggressive", attackAt("Attack: 65", 493_254)));
		assertEquals(2, log.snapshot().size());
	}

	@Test
	public void eachSkillIsLoggedSeparately()
	{
		WarningLog log = new WarningLog();
		Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
		Map<Skill, Integer> rawXp = new EnumMap<>(Skill.class);
		levels.put(Skill.ATTACK, 65);
		levels.put(Skill.STRENGTH, 65);
		rawXp.put(Skill.ATTACK, 493_254);
		rawXp.put(Skill.STRENGTH, 493_254);
		StyleGuard.Assessment both = StyleGuard.assess(EnumSet.of(Skill.ATTACK, Skill.STRENGTH),
			RuleText.parse("Attack: 65\nStrength: 65"), SkillXp.of(levels, rawXp), DEFAULT_BUFFER);
		assertEquals(2, log.observe("Controlled", both));
		assertEquals(0, log.observe("Controlled", both));
	}

	@Test
	public void theListKeepsTheNewestFiveAndClearForgetsState()
	{
		WarningLog log = new WarningLog();
		for (int i = 0; i < 7; i++)
		{
			log.observe("Aggressive", attackAt("Attack: 65", 493_254));
			log.observe("Ranged", StyleGuard.assess(EnumSet.of(Skill.RANGED), RuleText.parse("Attack: 65"),
				xpOf(Skill.ATTACK, 0), DEFAULT_BUFFER));
		}
		assertEquals(WarningLog.MAX, log.snapshot().size());

		log.clear();
		assertTrue(log.snapshot().isEmpty());
		assertEquals(1, log.observe("Aggressive", attackAt("Attack: 65", 493_254)));
	}

	@Test
	public void warningsFromAnOffAssessmentAddNothing()
	{
		WarningLog log = new WarningLog();
		assertEquals(0, log.observe("Aggressive", null));
		assertEquals(0, log.observe("Aggressive", StyleGuard.assess(ATTACK, Collections.emptyList(),
			xpOf(Skill.ATTACK, 493_254), DEFAULT_BUFFER)));
		assertTrue(log.snapshot().isEmpty());
	}

	// --- layout ---

	/** The panel in the real 225px sidebar: no component wider than it, and no skipped fonts. */
	@Test
	public void noComponentIsWiderThanThePanel()
	{
		BuildGuardPartyPanel panel = new BuildGuardPartyPanel();
		List<String> warnings = Arrays.asList(
			"Aggressive attack style trains Strength (493,254 XP, 1,000 XP to safe limit, cap 65)",
			"Controlled attack style trains Attack (past cap 65), Strength (at safe limit, 1,250 XP to lvl 66)",
			"Supercalifragilisticexpialidocious_unbroken_token_that_has_no_spaces_at_all_in_it_abc");
		List<String> rules = Arrays.asList("Defence 1 (no XP at all)",
			"Prayer 43/43 (buffer 1,500 xp)");
		PanelStatus status = PanelStatus.of("Controlled", StyleGuard.assess(
			EnumSet.of(Skill.ATTACK, Skill.STRENGTH, Skill.DEFENCE),
			RuleText.parse("Attack: 65\nStrength: 65\nDefence: no xp"),
			SkillXp.of(levels(), xpMap()), DEFAULT_BUFFER));
		panel.render(new BuildGuardPartyPanel.View(status, warnings, false, new PartyRoster(),
			rules, "from Quest Route", true,
			"Imported 3 rules from Quest Route, then a very long sentence that must wrap to fit.",
			Arrays.asList("Attack 65, buffer 47,000 and a long explanation of it all"),
			Arrays.asList("Could not read 'Mining: sixty-six please and thank you very much'")));

		int width = PluginPanel.PANEL_WIDTH;
		assertEquals(225, width);
		panel.setSize(width, 800);
		layout(panel);
		assertFits(panel, width);
		assertTrue(panel.getComponentCount() > 0);
	}

	private static Map<Skill, Integer> levels()
	{
		Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
		levels.put(Skill.ATTACK, 65);
		levels.put(Skill.STRENGTH, 65);
		levels.put(Skill.DEFENCE, 1);
		return levels;
	}

	private static Map<Skill, Integer> xpMap()
	{
		Map<Skill, Integer> raw = new EnumMap<>(Skill.class);
		raw.put(Skill.ATTACK, 493_254);
		raw.put(Skill.STRENGTH, 494_254);
		raw.put(Skill.DEFENCE, 0);
		return raw;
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
			// Children first, so the failure names the label, not the panel holding it.
			if (child instanceof Container)
			{
				assertFits((Container) child, width);
			}
			String what = child instanceof JLabel ? ((JLabel) child).getText() : child.getClass().getSimpleName();
			assertTrue(what + " is " + child.getPreferredSize().width
				+ "px wide in a " + width + "px panel", child.getPreferredSize().width <= width);
		}
	}
}
