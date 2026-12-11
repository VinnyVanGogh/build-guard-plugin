package com.vinnyvangogh.buildguard;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Skill;
import net.runelite.api.gameval.InterfaceID;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Tests for XP-buffer safe limits, near-cap thresholds, banner/overlay state,
 * and opt-in attack-style widget hiding.
 */
public class StyleGuardTest
{
	private static final List<String> SCIMITAR = AttackStyleXp.resolveStyles(
		Arrays.asList("Accurate", "Aggressive", "Controlled", "Defensive"));

	private static final List<String> STAFF = AttackStyleXp.resolveStyles(
		Arrays.asList("Accurate", "Aggressive", "Defensive", "Other", "Casting", "Defensive"));

	private static SkillXp xpOf(Skill skill, int xp)
	{
		Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
		Map<Skill, Integer> rawXp = new EnumMap<>(Skill.class);
		levels.put(skill, Math.min(99, XpTable.levelFor(xp)));
		rawXp.put(skill, xp);
		return SkillXp.of(levels, rawXp);
	}

	@Test
	public void defaultBufferIsTwoThousandAndCap65MathMatchesBoardSpec()
	{
		assertEquals(2_000, StyleGuard.DEFAULT_XP_BUFFER);
		assertEquals(496_254L, XpTable.xpFor(66));
		assertEquals(494_254L, StyleGuard.safeLimit(65, StyleGuard.DEFAULT_XP_BUFFER));
		assertEquals(494_754L, StyleGuard.safeLimit(65, 1_500));
		assertEquals(496_254L, StyleGuard.safeLimit(65, 0));
		// Cap 1: level 2 is 83 XP, minus 2,000 clamps at 0.
		assertEquals(0L, StyleGuard.safeLimit(1, StyleGuard.DEFAULT_XP_BUFFER));
		assertEquals(33L, StyleGuard.safeLimit(1, 50));
	}

	@Test
	public void hardCapThresholdsTriggerOnXpLeftToSafeLimitNotWholeLevels()
	{
		List<BuildRule> rules = RuleText.parse("Attack: 65");
		Set<Skill> attack = EnumSet.of(Skill.ATTACK);

		// Freshly level 65 (449,428 XP) is well below the 494,254 safe limit -> safe.
		assertEquals(StyleGuard.Severity.NONE,
			StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 449_428), StyleGuard.DEFAULT_XP_BUFFER).severity());
		// 2,001 XP below safe limit -> still safe.
		assertEquals(StyleGuard.Severity.NONE,
			StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 492_253), StyleGuard.DEFAULT_XP_BUFFER).severity());

		// Exactly 2,000 XP below safe limit -> NEAR.
		StyleGuard.Assessment nearStart = StyleGuard.assess(
			attack, rules, xpOf(Skill.ATTACK, 492_254), StyleGuard.DEFAULT_XP_BUFFER);
		assertEquals(StyleGuard.Severity.NEAR, nearStart.severity());
		assertEquals(2_000L, nearStart.findings().get(0).xpToSafeLimit());

		// 1 XP below safe limit -> still NEAR.
		StyleGuard.Assessment nearEdge = StyleGuard.assess(
			attack, rules, xpOf(Skill.ATTACK, 494_253), StyleGuard.DEFAULT_XP_BUFFER);
		assertEquals(StyleGuard.Severity.NEAR, nearEdge.severity());
		assertEquals(1L, nearEdge.findings().get(0).xpToSafeLimit());

		// Exactly at safe limit (494,254 XP) -> AT_LIMIT (strongest).
		StyleGuard.Assessment atLimit = StyleGuard.assess(
			attack, rules, xpOf(Skill.ATTACK, 494_254), StyleGuard.DEFAULT_XP_BUFFER);
		assertEquals(StyleGuard.Severity.AT_LIMIT, atLimit.severity());
		assertEquals(0L, atLimit.findings().get(0).xpToSafeLimit());
		assertEquals(2_000L, atLimit.findings().get(0).xpToNextLevel());

		// Past safe limit (inside buffer) and past cap (level 66) -> AT_LIMIT.
		assertEquals(StyleGuard.Severity.AT_LIMIT,
			StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 495_500), StyleGuard.DEFAULT_XP_BUFFER).severity());
		assertEquals(StyleGuard.Severity.AT_LIMIT,
			StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 496_254), StyleGuard.DEFAULT_XP_BUFFER).severity());
	}

	@Test
	public void perRuleBufferOverrideReplacesGlobalDefault()
	{
		List<BuildRule> rules = RuleText.parse("Attack: 65 buffer 1500");
		Set<Skill> attack = EnumSet.of(Skill.ATTACK);

		// Safe limit is 494,754; near starts at 493,254.
		assertEquals(StyleGuard.Severity.NONE,
			StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 493_253), StyleGuard.DEFAULT_XP_BUFFER).severity());
		assertEquals(StyleGuard.Severity.NEAR,
			StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 493_254), StyleGuard.DEFAULT_XP_BUFFER).severity());
		assertEquals(StyleGuard.Severity.NEAR,
			StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 494_753), StyleGuard.DEFAULT_XP_BUFFER).severity());
		assertEquals(StyleGuard.Severity.AT_LIMIT,
			StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 494_754), StyleGuard.DEFAULT_XP_BUFFER).severity());
	}

	@Test
	public void zeroBufferHasNoNearBandAndTriggersAtNextLevel()
	{
		List<BuildRule> rules = RuleText.parse("Attack: 65 buffer 0");
		Set<Skill> attack = EnumSet.of(Skill.ATTACK);

		assertEquals(StyleGuard.Severity.NONE,
			StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 496_253), StyleGuard.DEFAULT_XP_BUFFER).severity());
		assertEquals(StyleGuard.Severity.AT_LIMIT,
			StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 496_254), StyleGuard.DEFAULT_XP_BUFFER).severity());
	}

	@Test
	public void noXpIgnoresBufferAndUnknownXpIsAtLimit()
	{
		List<BuildRule> prayerNoXp = RuleText.parse("Prayer: none");
		StyleGuard.Assessment noXp = StyleGuard.assess(
			EnumSet.of(Skill.PRAYER), prayerNoXp, xpOf(Skill.PRAYER, 0), 10_000);
		assertEquals(StyleGuard.Severity.AT_LIMIT, noXp.severity());

		List<BuildRule> att65 = RuleText.parse("Attack: 65");
		StyleGuard.Assessment unknown = StyleGuard.assess(
			EnumSet.of(Skill.ATTACK), att65, SkillXp.unknown(), StyleGuard.DEFAULT_XP_BUFFER);
		assertEquals(StyleGuard.Severity.AT_LIMIT, unknown.severity());

		List<BuildRule> nonBlocking = RuleText.parse("Strength: goal 99, Ranged: soft");
		assertEquals(StyleGuard.Severity.NONE,
			StyleGuard.assess(EnumSet.of(Skill.STRENGTH, Skill.RANGED), nonBlocking,
				xpOf(Skill.STRENGTH, 13_034_431), StyleGuard.DEFAULT_XP_BUFFER).severity());
	}

	@Test
	public void bannerAndOverlayRenderOnlyWhenActiveAndEnabled()
	{
		List<BuildRule> rules = RuleText.parse("Attack: 65");
		Set<Skill> attack = EnumSet.of(Skill.ATTACK);

		WarningSnapshot safe = StyleGuard.buildSnapshot(
			"Accurate", attack, rules, xpOf(Skill.ATTACK, 450_000),
			Collections.singletonMap(Skill.ATTACK, 65), StyleGuard.DEFAULT_XP_BUFFER, Collections.emptyMap());
		assertFalse(safe.active());

		WarningSnapshot near = StyleGuard.buildSnapshot(
			"Accurate", attack, rules, xpOf(Skill.ATTACK, 493_000),
			Collections.singletonMap(Skill.ATTACK, 65), StyleGuard.DEFAULT_XP_BUFFER, Collections.emptyMap());
		assertTrue(near.active());
		assertEquals(StyleGuard.Severity.NEAR, near.severity());
		assertTrue(near.bannerDetail().contains("1,254 XP"));

		WarningSnapshot atLimit = StyleGuard.buildSnapshot(
			"Accurate", attack, rules, xpOf(Skill.ATTACK, 494_254),
			Collections.singletonMap(Skill.ATTACK, 65), StyleGuard.DEFAULT_XP_BUFFER, Collections.emptyMap());
		assertTrue(atLimit.active());
		assertEquals(StyleGuard.Severity.AT_LIMIT, atLimit.severity());

		BufferedImage img = new BufferedImage(800, 600, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		Font bold = new Font(Font.SANS_SERIF, Font.BOLD, 12);
		Font plain = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
		g.setFont(plain);
		try
		{
			BuildGuardConfig enabledOn = fakeConfig(true, true, 2_000, false);
			BuildGuardConfig warnOff = fakeConfig(true, false, 2_000, false);
			BuildGuardConfig disabled = fakeConfig(false, true, 2_000, false);

			assertNull(new BuildGuardBannerOverlay(() -> safe, enabledOn, () -> bold, () -> plain).render(g));
			assertNull(new BuildGuardBannerOverlay(() -> atLimit, warnOff, () -> bold, () -> plain).render(g));
			assertNull(new BuildGuardBannerOverlay(() -> atLimit, disabled, () -> bold, () -> plain).render(g));

			Dimension nearDim = new BuildGuardBannerOverlay(() -> near, enabledOn, () -> bold, () -> plain).render(g);
			Dimension limitDim = new BuildGuardBannerOverlay(() -> atLimit, enabledOn, () -> bold, () -> plain).render(g);
			assertNotNull(nearDim);
			assertNotNull(limitDim);
			assertTrue(nearDim.width > 0 && nearDim.height > 0);
			assertTrue(limitDim.width > 0 && limitDim.height > 0);

			assertNull(new BuildGuardOverlay(() -> safe, enabledOn).render(g));
			assertNull(new BuildGuardOverlay(() -> atLimit, warnOff).render(g));
			assertNull(new BuildGuardOverlay(() -> atLimit, disabled).render(g));
			assertNotNull(new BuildGuardOverlay(() -> near, enabledOn, () -> bold, () -> plain).render(g));
			assertNotNull(new BuildGuardOverlay(() -> atLimit, enabledOn, () -> bold, () -> plain).render(g));
		}
		finally
		{
			g.dispose();
		}
	}

	@Test
	public void configDefaultsAreWarnOnBufferTwoThousandAndHideOff()
	{
		BuildGuardConfig defaults = new BuildGuardConfig()
		{
			@Override
			public void gimMovedNoticeShown(boolean shown)
			{
			}
		};
		assertTrue(defaults.enabled());
		assertTrue(defaults.warnAttackStyle());
		assertEquals(2_000, defaults.xpBuffer());
		assertFalse(defaults.hideCappedStyles());
	}

	@Test
	public void hideStyleWidgetsOnlyWhenOptInConfigIsOn()
	{
		List<BuildRule> oneDef = RuleText.parse("Defence: 1");
		SkillXp def0 = xpOf(Skill.DEFENCE, 0);

		// Config OFF -> never hides anything.
		assertTrue(StyleGuard.widgetIdsToHide(true, false, SCIMITAR, oneDef, def0, StyleGuard.DEFAULT_XP_BUFFER).isEmpty());
		// Plugin disabled -> never hides anything.
		assertTrue(StyleGuard.widgetIdsToHide(false, true, SCIMITAR, oneDef, def0, StyleGuard.DEFAULT_XP_BUFFER).isEmpty());

		// Config ON -> hides Controlled (_2) and Defensive (_3), keeps Accurate (_0) and Aggressive (_1).
		Set<Integer> hidden = StyleGuard.widgetIdsToHide(true, true, SCIMITAR, oneDef, def0, StyleGuard.DEFAULT_XP_BUFFER);
		assertEquals(2, hidden.size());
		assertTrue(hidden.contains(InterfaceID.CombatInterface._2));
		assertTrue(hidden.contains(InterfaceID.CombatInterface._3));
		assertFalse(hidden.contains(InterfaceID.CombatInterface._0));
		assertFalse(hidden.contains(InterfaceID.CombatInterface._1));

		// Staff: hides Defensive melee (_2) and Defensive casting (AUTOCAST_DEFENSIVE), keeps normal casting.
		Set<Integer> staffHidden = StyleGuard.widgetIdsToHide(true, true, STAFF, oneDef, def0, StyleGuard.DEFAULT_XP_BUFFER);
		assertEquals(2, staffHidden.size());
		assertTrue(staffHidden.contains(InterfaceID.CombatInterface._2));
		assertTrue(staffHidden.contains(InterfaceID.CombatInterface.AUTOCAST_DEFENSIVE));
		assertFalse(staffHidden.contains(InterfaceID.CombatInterface.AUTOCAST_NORMAL));

		// Attack 65: NEAR (493,000 XP) does not hide yet; AT_LIMIT (494,254 XP) hides Accurate (_0) and Controlled (_2).
		List<BuildRule> att65 = RuleText.parse("Attack: 65");
		assertTrue(StyleGuard.widgetIdsToHide(
			true, true, SCIMITAR, att65, xpOf(Skill.ATTACK, 493_000), StyleGuard.DEFAULT_XP_BUFFER).isEmpty());

		Set<Integer> attHidden = StyleGuard.widgetIdsToHide(
			true, true, SCIMITAR, att65, xpOf(Skill.ATTACK, 494_254), StyleGuard.DEFAULT_XP_BUFFER);
		assertEquals(2, attHidden.size());
		assertTrue(attHidden.contains(InterfaceID.CombatInterface._0));
		assertTrue(attHidden.contains(InterfaceID.CombatInterface._2));
	}

	/** The Board's in-game case, 12/10: Attack 449,706 with "65 buffer 47,000" gave no warning. */
	@Test
	public void boardCaseBuffer47000AtAttack449706IsAtLimit()
	{
		List<BuildRule> rules = RuleText.parse("Attack: 65 buffer 47,000");
		Set<Skill> attack = EnumSet.of(Skill.ATTACK);
		assertEquals(449_254L, StyleGuard.safeLimit(65, 47_000));

		StyleGuard.Assessment a = StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 449_706), StyleGuard.DEFAULT_XP_BUFFER);
		assertEquals(StyleGuard.Severity.AT_LIMIT, a.severity());
		assertEquals(1, a.atLimitRules().size());
		// One XP under the safe limit is still NEAR, never silent.
		assertEquals(StyleGuard.Severity.NEAR,
			StyleGuard.assess(attack, rules, xpOf(Skill.ATTACK, 449_253), StyleGuard.DEFAULT_XP_BUFFER).severity());
		// And the snapshot the banner and red overlay line draw is active and red.
		WarningSnapshot snap = StyleGuard.buildSnapshot("Accurate", attack, rules,
			xpOf(Skill.ATTACK, 449_706), Collections.emptyMap(), StyleGuard.DEFAULT_XP_BUFFER, Collections.emptyMap());
		assertTrue(snap.active());
		assertEquals(StyleGuard.Severity.AT_LIMIT, snap.severity());
	}

	@Test
	public void firstXpDropPastTheSafeLimitAlertsOnceThenStaysQuiet()
	{
		List<BuildRule> rules = RuleText.parse("Attack: 65 buffer 47,000");
		Set<Skill> attack = EnumSet.of(Skill.ATTACK);
		List<BuildRule> before = StyleGuard.assess(
			attack, rules, xpOf(Skill.ATTACK, 449_253), 2_000).atLimitRules();
		List<BuildRule> pastLimit = StyleGuard.assess(
			attack, rules, xpOf(Skill.ATTACK, 449_254), 2_000).atLimitRules();
		List<BuildRule> nextDrop = StyleGuard.assess(
			attack, rules, xpOf(Skill.ATTACK, 449_400), 2_000).atLimitRules();

		assertNull("still under the limit: no alert", StyleGuard.alertFor(Collections.emptyList(), before, "Accurate"));
		StyleGuard.Alert alert = StyleGuard.alertFor(before, pastLimit, "Accurate");
		assertNotNull("first XP drop past the limit alerts", alert);
		assertTrue(alert.chat().contains("Accurate"));
		assertTrue(alert.chat().contains("Attack"));
		assertTrue(alert.chat().contains("ff0000"));
		assertTrue(alert.notification().contains("Attack"));
		assertFalse(alert.notification().contains("<col"));
		assertNull("the next drop is the same risk: no repeat", StyleGuard.alertFor(pastLimit, nextDrop, "Accurate"));
	}

	@Test
	public void switchingToARiskyStyleAlertsAndSwitchingAwayThenBackAlertsAgain()
	{
		List<BuildRule> rules = RuleText.parse("Attack: 65 buffer 47,000");
		SkillXp xp = xpOf(Skill.ATTACK, 449_706);
		List<BuildRule> onStrength = StyleGuard.assess(EnumSet.of(Skill.STRENGTH), rules, xp, 2_000).atLimitRules();
		List<BuildRule> onAttack = StyleGuard.assess(EnumSet.of(Skill.ATTACK), rules, xp, 2_000).atLimitRules();
		assertTrue(onStrength.isEmpty());
		assertNotNull(StyleGuard.alertFor(onStrength, onAttack, "Accurate"));
		assertNull(StyleGuard.alertFor(onAttack, onAttack, "Accurate"));
		assertNotNull(StyleGuard.alertFor(onStrength, onAttack, "Accurate"));
		assertNull(StyleGuard.alertFor(onAttack, onStrength, "Aggressive"));
	}

	@Test
	public void questsOnlyIsNotBlockingForQuestsButFlagsCombatStyles()
	{
		List<BuildRule> rules = RuleText.parse("Defence: quests only");
		assertFalse("quest verdicts must still allow quest XP", rules.get(0).blocking());
		assertTrue(rules.get(0).styleBlocking());

		SkillXp xp = xpOf(Skill.DEFENCE, 0);
		for (String style : new String[]{"DEFENSIVE", "CONTROLLED", "LONGRANGE", "DEFENSIVE CASTING"})
		{
			StyleGuard.Assessment a = StyleGuard.assess(AttackStyleXp.skillsFor(style), rules, xp, 2_000);
			assertEquals(style, StyleGuard.Severity.AT_LIMIT, a.severity());
			assertEquals(style, 1, a.atLimitRules().size());
		}
		for (String style : new String[]{"ACCURATE", "AGGRESSIVE", "RANGING", "CASTING"})
		{
			assertEquals(style, StyleGuard.Severity.NONE,
				StyleGuard.assess(AttackStyleXp.skillsFor(style), rules, xp, 2_000).severity());
		}

		WarningSnapshot snap = StyleGuard.buildSnapshot("Defensive", EnumSet.of(Skill.DEFENCE), rules, xp,
			Collections.emptyMap(), 2_000, Collections.emptyMap());
		assertEquals(StyleGuard.Severity.AT_LIMIT, snap.severity());
		assertTrue(snap.bannerHeadline().contains("DEFENCE"));
		assertTrue(snap.bannerHeadline().contains("QUESTS ONLY"));
		assertTrue(snap.bannerDetail().contains("quests only"));
		assertTrue(snap.overlayRight().contains("QUESTS ONLY"));
	}

	@Test
	public void questsOnlyStylesAreHiddenOnlyWhenTheHideOptionIsOn()
	{
		List<BuildRule> rules = RuleText.parse("Defence: quests only");
		SkillXp xp = xpOf(Skill.DEFENCE, 0);
		// Scimitar slots: 0 Accurate, 1 Aggressive, 2 Controlled, 3 Defensive.
		Set<Integer> hidden = StyleGuard.widgetIdsToHide(true, true, SCIMITAR, rules, xp, 2_000);
		assertEquals(2, hidden.size());
		assertTrue(hidden.contains(InterfaceID.CombatInterface._2));
		assertTrue(hidden.contains(InterfaceID.CombatInterface._3));
		assertTrue(StyleGuard.widgetIdsToHide(true, false, SCIMITAR, rules, xp, 2_000).isEmpty());
		assertTrue(StyleGuard.widgetIdsToHide(false, true, SCIMITAR, rules, xp, 2_000).isEmpty());
	}

	@Test
	public void questsOnlySurvivesTheStoredFormAndRiskList()
	{
		List<BuildRule> rules = RuleText.parse("Defence: quests only");
		com.google.gson.Gson gson = new com.google.gson.Gson();
		List<BuildRule> back = BuildRuleCodec.decode(gson, BuildRuleCodec.encode(gson, rules));
		assertEquals(1, back.size());
		assertEquals(BuildRule.QUESTS_ONLY, back.get(0).type());
		assertEquals(1, AttackStyleXp.rulesAtRisk(EnumSet.of(Skill.DEFENCE), rules, Collections.emptyMap()).size());
		assertTrue(AttackStyleXp.rulesAtRisk(EnumSet.of(Skill.ATTACK), rules, Collections.emptyMap()).isEmpty());
	}

	private static BuildGuardConfig fakeConfig(boolean enabled, boolean warn, int xpBuffer, boolean hide)
	{
		return new BuildGuardConfig()
		{
			@Override
			public boolean enabled()
			{
				return enabled;
			}

			@Override
			public boolean warnAttackStyle()
			{
				return warn;
			}

			@Override
			public int xpBuffer()
			{
				return xpBuffer;
			}

			@Override
			public boolean hideCappedStyles()
			{
				return hide;
			}

			@Override
			public void gimMovedNoticeShown(boolean shown)
			{
			}
		};
	}
}
