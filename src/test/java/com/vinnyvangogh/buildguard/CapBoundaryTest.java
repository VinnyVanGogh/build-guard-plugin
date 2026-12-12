package com.vinnyvangogh.buildguard;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Skill;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The Board's Attack 60/64/65 case, run through {@link StyleGuard#decide}: the
 * same call the plugin makes, so banner, overlay, chat risk and widget hiding
 * are checked together rather than one helper at a time.
 *
 * <p>Rule: at cap C with buffer B the style is allowed until the XP left to
 * level C+1 is B or less. Being exactly at C is allowed. Past C is OVER CAP.
 */
public class CapBoundaryTest
{
	private static final int BUFFER = 2_000;
	private static final List<String> STYLES = AttackStyleXp.resolveStyles(
		Arrays.asList("Accurate", "Aggressive", "Aggressive", "Defensive"));
	/** COM_MODE 0 = the first style, Accurate. */
	private static final int ACCURATE = 0;

	private static StyleGuard.Decision decide(String rules, long attackXp, boolean hideOn)
	{
		int xp = (int) attackXp;
		int level = Math.min(99, XpTable.levelFor(xp));
		Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
		Map<Skill, Integer> raw = new EnumMap<>(Skill.class);
		levels.put(Skill.ATTACK, level);
		raw.put(Skill.ATTACK, xp);
		return StyleGuard.decide(true, true, hideOn, STYLES, ACCURATE, 0, RuleText.parse(rules),
			SkillXp.of(levels, raw), levels, BUFFER, Collections.emptyMap());
	}

	private static long xpToGo(long toGo)
	{
		return XpTable.xpFor(66) - toGo;
	}

	private static void assertBlocked(StyleGuard.Decision d, boolean hidden)
	{
		assertEquals(StyleGuard.Severity.AT_LIMIT, d.assessment.severity());
		assertEquals(StyleGuard.Severity.AT_LIMIT, d.snapshot.severity());
		assertEquals(hidden, !d.hide.isEmpty());
	}

	private static void assertAllowed(StyleGuard.Decision d)
	{
		assertFalse(d.assessment.severity() == StyleGuard.Severity.AT_LIMIT);
		assertFalse(d.snapshot.severity() == StyleGuard.Severity.AT_LIMIT);
		assertTrue(d.hide.isEmpty());
		assertTrue(d.assessment.atLimitRules().isEmpty());
	}

	@Test
	public void cap65AtLevel64IsAllowed()
	{
		long xp64 = XpTable.xpFor(65) - 1;
		assertEquals(64, XpTable.levelFor(xp64));
		assertAllowed(decide("Attack: 65", xp64, true));
		assertAllowed(decide("Attack: 65", XpTable.xpFor(64), true));
	}

	@Test
	public void cap65AtLevel65WithPlentyToGoIsAllowedAndNotHidden()
	{
		assertAllowed(decide("Attack: 65", xpToGo(46_626), true));
		assertAllowed(decide("Attack: 65", XpTable.xpFor(65), true));
		assertTrue(decide("Attack: 65", xpToGo(46_626), true).snapshot == WarningSnapshot.NONE);
	}

	@Test
	public void cap65BlocksExactlyAtTheSafeLimit()
	{
		long safeLimit = StyleGuard.safeLimit(65, BUFFER);
		assertEquals(XpTable.xpFor(66) - BUFFER, safeLimit);
		// One XP under the safe limit: still allowed (a warning band, not blocked).
		StyleGuard.Decision under = decide("Attack: 65", safeLimit - 1, true);
		assertFalse(under.assessment.severity() == StyleGuard.Severity.AT_LIMIT);
		assertTrue(under.hide.isEmpty());
		// On the safe limit and over it: blocked and hidden; 65 is still the level.
		assertBlocked(decide("Attack: 65", safeLimit, true), true);
		assertBlocked(decide("Attack: 65", xpToGo(1_500), true), true);
		assertBlocked(decide("Attack: 65", XpTable.xpFor(66) - 1, true), true);
	}

	@Test
	public void level66IsOverCapForCap65()
	{
		StyleGuard.Decision d = decide("Attack: 65", XpTable.xpFor(66), true);
		assertBlocked(d, true);
		assertTrue(d.assessment.findings().get(0).overCap());
		assertTrue(d.snapshot.bannerHeadline().contains("OVER CAP"));
	}

	@Test
	public void caps64And60AtLevel65AreOverCapAndHandledLikeAnyBlockedStyle()
	{
		for (String rule : new String[]{"Attack: 64", "Attack: 60"})
		{
			StyleGuard.Decision hiding = decide(rule, xpToGo(46_626), true);
			assertBlocked(hiding, true);
			assertTrue(rule, hiding.assessment.findings().get(0).overCap());
			assertTrue(rule, hiding.snapshot.bannerHeadline().contains("OVER CAP"));
			// Hide off: not hidden, same red warning.
			StyleGuard.Decision showing = decide(rule, xpToGo(46_626), false);
			assertBlocked(showing, false);
			assertEquals(hiding.snapshot.bannerHeadline(), showing.snapshot.bannerHeadline());
		}
	}

	@Test
	public void unloadedXpIsBlockedUntilItLoads()
	{
		// Level 65 reported with 0 XP: the stats packet has not arrived. Blocked and
		// flagged so the plugin re-reads it rather than leaving the style red.
		Map<Skill, Integer> levels = Collections.singletonMap(Skill.ATTACK, 65);
		Map<Skill, Integer> raw = Collections.singletonMap(Skill.ATTACK, 0);
		StyleGuard.Decision d = StyleGuard.decide(true, true, true, STYLES, ACCURATE, 0,
			RuleText.parse("Attack: 65"), SkillXp.of(levels, raw), levels, BUFFER, Collections.emptyMap());
		assertTrue(d.assessment.anyXpUnknown());
		// Once it loads, the same rule at the same level is allowed.
		assertFalse(decide("Attack: 65", xpToGo(46_626), true).assessment.anyXpUnknown());
		assertAllowed(decide("Attack: 65", xpToGo(46_626), true));
	}

	@Test
	public void otherStylesAreUntouchedByAnAttackCap()
	{
		// Aggressive (Strength) at the same XP is not blocked by an Attack rule.
		Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
		Map<Skill, Integer> raw = new EnumMap<>(Skill.class);
		levels.put(Skill.ATTACK, 65);
		raw.put(Skill.ATTACK, (int) xpToGo(1_000));
		StyleGuard.Decision d = StyleGuard.decide(true, true, true, STYLES, 1, 0,
			RuleText.parse("Attack: 65"), SkillXp.of(levels, raw), levels, BUFFER, Collections.emptyMap());
		assertTrue(d.assessment.findings().isEmpty());
		// But hiding still removes only the Accurate slot (index 0).
		assertEquals(1, d.hide.size());
	}
}
