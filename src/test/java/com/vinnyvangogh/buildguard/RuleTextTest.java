package com.vinnyvangogh.buildguard;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The plain-text rule box in the config panel: one "Skill: limit" per line or comma. */
public class RuleTextTest
{
	@Test
	public void typicalPureParses()
	{
		List<BuildRule> rules = RuleText.parse("Defence: 1\nPrayer: none, Attack: 60\nStrength: goal 99\nRanged: soft");
		assertEquals(5, rules.size());

		assertEquals("Defence", rules.get(0).skillName());
		assertEquals(BuildRule.HARD_CAP, rules.get(0).type());
		assertEquals(1, rules.get(0).value());

		assertEquals(BuildRule.NO_XP, rules.get(1).type());
		assertEquals(BuildRule.HARD_CAP, rules.get(2).type());
		assertEquals(60, rules.get(2).value());
		assertEquals(BuildRule.GOAL, rules.get(3).type());
		assertEquals(99, rules.get(3).value());
		assertEquals(BuildRule.SOFT_CAP, rules.get(4).type());
	}

	@Test
	public void skillNamesAreCaseInsensitiveAndCanonicalised()
	{
		List<BuildRule> rules = RuleText.parse("defence: 1, PRAYER: no xp");
		assertEquals("Defence", rules.get(0).skillName());
		assertEquals("Prayer", rules.get(1).skillName());
		assertEquals(BuildRule.NO_XP, rules.get(1).type());
	}

	@Test
	public void unknownSkillsAndBadLimitsAreReportedNotSilentlyKept()
	{
		// US spelling, a word that is not a limit, a missing colon, and a cap
		// of 0 (which is not a level; "none" is how to say no XP).
		String text = "Defense: 1\nAttack: lots\nPrayer 1\nDefence: 0";
		assertTrue(RuleText.parse(text).isEmpty());
		assertEquals(4, RuleText.problems(text).size());
	}

	@Test
	public void laterLineOnTheSameSkillWins()
	{
		List<BuildRule> rules = RuleText.parse("Defence: 10\nDefence: 1");
		assertEquals(1, rules.size());
		assertEquals(1, rules.get(0).value());
	}

	@Test
	public void emptyTextIsNoRules()
	{
		assertTrue(RuleText.parse(null).isEmpty());
		assertTrue(RuleText.parse("  \n , ").isEmpty());
		assertTrue(RuleText.problems("  \n , ").isEmpty());
	}

	@Test
	public void hardCapParsesOptionalBufferOverride()
	{
		List<BuildRule> rules = RuleText.parse(
			"Attack: 65 buffer 1500\nDefence: cap 45 BUFFER 500\nStrength: 60 buffer 0\nRanged: 70");
		assertEquals(4, rules.size());
		assertTrue(RuleText.problems(
			"Attack: 65 buffer 1500\nDefence: cap 45 BUFFER 500\nStrength: 60 buffer 0\nRanged: 70").isEmpty());

		assertEquals("Attack", rules.get(0).skillName());
		assertEquals(BuildRule.HARD_CAP, rules.get(0).type());
		assertEquals(65, rules.get(0).value());
		assertTrue(rules.get(0).hasBuffer());
		assertEquals(1500, rules.get(0).buffer());
		assertEquals(1500, rules.get(0).effectiveBuffer(StyleGuard.DEFAULT_XP_BUFFER));

		assertEquals("Defence", rules.get(1).skillName());
		assertEquals(45, rules.get(1).value());
		assertTrue(rules.get(1).hasBuffer());
		assertEquals(500, rules.get(1).buffer());

		assertEquals("Strength", rules.get(2).skillName());
		assertEquals(60, rules.get(2).value());
		assertTrue(rules.get(2).hasBuffer());
		assertEquals(0, rules.get(2).buffer());
		assertEquals(0, rules.get(2).effectiveBuffer(StyleGuard.DEFAULT_XP_BUFFER));

		assertEquals("Ranged", rules.get(3).skillName());
		assertEquals(70, rules.get(3).value());
		assertEquals(false, rules.get(3).hasBuffer());
		assertEquals(StyleGuard.DEFAULT_XP_BUFFER, rules.get(3).effectiveBuffer(StyleGuard.DEFAULT_XP_BUFFER));
	}

	@Test
	public void badBufferOverridesAreReportedNotGuessed()
	{
		String text = "Attack: 65 buffer -100\nAttack: 65 buffer abc\nAttack: 65 buffer\nAttack: 65 extra 500";
		assertTrue(RuleText.parse(text).isEmpty());
		assertEquals(4, RuleText.problems(text).size());
	}

	/** The Board's in-game bug, 12/10: "47,000" read as "buffer 47" plus a junk "000". */
	@Test
	public void bufferWithThousandsCommaIsOneRule()
	{
		String text = "Attack: 65 buffer 47,000";
		List<BuildRule> rules = RuleText.parse(text);
		assertEquals(1, rules.size());
		assertEquals(65, rules.get(0).value());
		assertTrue(rules.get(0).hasBuffer());
		assertEquals(47_000, rules.get(0).buffer());
		assertTrue(RuleText.problems(text).isEmpty());
	}

	@Test
	public void bufferAcceptsSpaceAndKAndPlainDigits()
	{
		assertEquals(47_000, RuleText.parse("Attack: 65 buffer 47 000").get(0).buffer());
		assertEquals(47_000, RuleText.parse("Attack: 65 buffer 47k").get(0).buffer());
		assertEquals(47_000, RuleText.parse("Attack: 65 buffer 47K").get(0).buffer());
		assertEquals(1_500, RuleText.parse("Attack: 65 buffer 1.5k").get(0).buffer());
		assertEquals(47_000, RuleText.parse("Attack: 65 buffer 47000").get(0).buffer());
		assertEquals(1_234_567, RuleText.parse("Attack: 65 buffer 1,234,567").get(0).buffer());
		assertEquals(47_000, RuleText.parse("Attack: 65 buffer 47 000").get(0).buffer());
	}

	@Test
	public void malformedThousandsAreReportedNotGuessed()
	{
		// 47,00 and 47,0000 are not thousands groups; reading either as 47 would
		// silently set the wrong safe limit.
		for (String text : new String[]{
			"Attack: 65 buffer 47,00", "Attack: 65 buffer 47,0000", "Attack: 65 buffer 4,7000",
			"Attack: 65 buffer 1.5", "Attack: 65 buffer k", "Attack: 65 buffer 47 00"})
		{
			assertTrue(text, RuleText.parse(text).isEmpty());
			assertEquals(text, 1, RuleText.problems(text).size());
		}
	}

	@Test
	public void commaBetweenRulesStillSplitsAfterAThousandsComma()
	{
		String text = "Attack: 65 buffer 47,000, Defence: 1, Prayer: none";
		List<BuildRule> rules = RuleText.parse(text);
		assertEquals(3, rules.size());
		assertEquals(47_000, rules.get(0).buffer());
		assertEquals("Defence", rules.get(1).skillName());
		assertEquals(BuildRule.NO_XP, rules.get(2).type());
		assertTrue(RuleText.problems(text).isEmpty());
		// No space after the separating comma.
		assertEquals(2, RuleText.parse("Attack: 65,Defence: 1").size());
	}

	@Test
	public void capAndGoalLevelsAcceptTheSameForms()
	{
		assertEquals(65, RuleText.parse("Attack: cap 65").get(0).value());
		assertEquals(99, RuleText.parse("Strength: goal 99").get(0).value());
		// A level is 1..99; "1,000" is not one.
		assertTrue(RuleText.parse("Attack: 1,000").isEmpty());
		assertEquals(1, RuleText.problems("Attack: 1,000").size());
	}

	@Test
	public void stragglerPiecesAreFlaggedNotIgnored()
	{
		// "000" after a space-comma is not a thousands group: flag it, and still
		// read the rule before it for what it says.
		String text = "Attack: 65, junk";
		assertEquals(1, RuleText.parse(text).size());
		List<String> problems = RuleText.problems(text);
		assertEquals(1, problems.size());
		assertTrue(problems.get(0).contains("junk"));
		assertEquals(1, RuleText.problems("Attack: 65 buffer 47, 000").size());
	}

	@Test
	public void parsedRuleIsEchoedBack()
	{
		assertEquals("Attack 65, buffer 47,000", RuleText.echo(RuleText.parse("Attack: 65 buffer 47,000").get(0)));
		assertEquals("Attack 65", RuleText.echo(RuleText.parse("Attack: 65").get(0)));
		assertEquals("Prayer no XP", RuleText.echo(RuleText.parse("Prayer: none").get(0)));
		assertEquals("Strength goal 99", RuleText.echo(RuleText.parse("Strength: goal 99").get(0)));
		assertEquals("Ranged soft cap", RuleText.echo(RuleText.parse("Ranged: soft").get(0)));
		assertEquals("Defence quests only", RuleText.echo(RuleText.parse("Defence: quests only").get(0)));
	}

	@Test
	public void questsOnlyRuleParses()
	{
		for (String limit : new String[]{"quests only", "quest only", "Quests Only", "quests"})
		{
			List<BuildRule> rules = RuleText.parse("Defence: " + limit);
			assertEquals(limit, 1, rules.size());
			assertEquals(BuildRule.QUESTS_ONLY, rules.get(0).type());
			assertTrue(RuleText.problems("Defence: " + limit).isEmpty());
		}
		assertTrue(RuleText.parse("Defence: quests only 20").isEmpty());
		assertEquals(1, RuleText.problems("Defence: quests only 20").size());
	}
}
