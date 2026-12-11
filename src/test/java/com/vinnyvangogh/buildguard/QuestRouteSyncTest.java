package com.vinnyvangogh.buildguard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Skill;
import net.runelite.client.events.PluginMessage;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** At-cap maths, hide/red parity for over-cap rules, and the Quest Route rules receiver. */
public class QuestRouteSyncTest
{
	private static final Set<Skill> ATTACK = EnumSet.of(Skill.ATTACK);
	private static final int BUFFER = StyleGuard.DEFAULT_XP_BUFFER;

	/** XP so that {@code toGo} remains until level 66. */
	private static SkillXp attackAt65WithToGo(long toGo)
	{
		int xp = (int) (XpTable.xpFor(66) - toGo);
		Map<Skill, Integer> levels = new EnumMap<>(Skill.class);
		Map<Skill, Integer> raw = new EnumMap<>(Skill.class);
		levels.put(Skill.ATTACK, Math.min(99, XpTable.levelFor(xp)));
		raw.put(Skill.ATTACK, xp);
		return SkillXp.of(levels, raw);
	}

	private static StyleGuard.Severity severity(String rules, SkillXp xp, int buffer)
	{
		return StyleGuard.assess(ATTACK, RuleText.parse(rules), xp, buffer).severity();
	}

	private static PluginMessage msg(Object version, Object rules)
	{
		Map<String, Object> data = new HashMap<>();
		if (version != null)
		{
			data.put("v", version);
		}
		if (rules != null)
		{
			data.put("rules", rules);
		}
		return new PluginMessage(QuestRouteRules.NAMESPACE, QuestRouteRules.MESSAGE_NAME, data);
	}

	private static Map<String, Object> rule(String skill, Object cap, Object buffer, Object noXp)
	{
		Map<String, Object> m = new HashMap<>();
		m.put("skill", skill);
		if (cap != null)
		{
			m.put("cap", cap);
		}
		if (buffer != null)
		{
			m.put("buffer", buffer);
		}
		if (noXp != null)
		{
			m.put("noXp", noXp);
		}
		return m;
	}

	@Test
	public void atCapWithPlentyOfXpToNextLevelIsAllowed()
	{
		assertEquals(StyleGuard.Severity.NONE, severity("Attack: 65", attackAt65WithToGo(46_626), BUFFER));
	}

	@Test
	public void atCapWithinBufferOfNextLevelIsBlocked()
	{
		assertEquals(StyleGuard.Severity.AT_LIMIT, severity("Attack: 65", attackAt65WithToGo(1_500), BUFFER));
		// Exactly on the buffer is blocked; one XP more is only a warning band.
		assertEquals(StyleGuard.Severity.AT_LIMIT, severity("Attack: 65", attackAt65WithToGo(2_000), BUFFER));
		assertFalse(severity("Attack: 65", attackAt65WithToGo(2_001), BUFFER) == StyleGuard.Severity.AT_LIMIT);
	}

	@Test
	public void overCapRulesAreBlockedAndFlaggedOverCapAtLevel65()
	{
		SkillXp xp = attackAt65WithToGo(46_626);
		for (String rule : new String[]{"Attack: 64", "Attack: 60"})
		{
			StyleGuard.Assessment a = StyleGuard.assess(ATTACK, RuleText.parse(rule), xp, BUFFER);
			assertEquals(rule, StyleGuard.Severity.AT_LIMIT, a.severity());
			assertTrue(rule, a.findings().get(0).overCap());
		}
	}

	@Test
	public void overCapRulesHideAndShowIdenticallyToAnAtLimitRule()
	{
		SkillXp xp = attackAt65WithToGo(46_626);
		List<String> styles = AttackStyleXp.resolveStyles(
			Arrays.asList("Accurate", "Aggressive", "Controlled", "Defensive"));
		Set<Integer> hide60 = StyleGuard.widgetIdsToHide(true, true, styles, RuleText.parse("Attack: 60"), xp, BUFFER);
		Set<Integer> hide64 = StyleGuard.widgetIdsToHide(true, true, styles, RuleText.parse("Attack: 64"), xp, BUFFER);
		assertFalse(hide60.isEmpty());
		assertEquals(hide64, hide60);
		// Hide off: neither hides, both still produce the same red warning.
		assertTrue(StyleGuard.widgetIdsToHide(true, false, styles, RuleText.parse("Attack: 60"), xp, BUFFER).isEmpty());
		assertTrue(StyleGuard.widgetIdsToHide(true, false, styles, RuleText.parse("Attack: 64"), xp, BUFFER).isEmpty());
		Map<Skill, Integer> lv = Collections.singletonMap(Skill.ATTACK, 65);
		WarningSnapshot s60 = StyleGuard.buildSnapshot("Accurate", ATTACK, RuleText.parse("Attack: 60"), xp, lv, BUFFER, Collections.emptyMap());
		WarningSnapshot s64 = StyleGuard.buildSnapshot("Accurate", ATTACK, RuleText.parse("Attack: 64"), xp, lv, BUFFER, Collections.emptyMap());
		assertEquals(s60.severity(), s64.severity());
		assertTrue(s60.bannerHeadline().contains("OVER CAP"));
		assertTrue(s64.bannerHeadline().contains("OVER CAP"));
	}

	@Test
	public void perRuleBufferBeatsGlobal()
	{
		SkillXp xp = attackAt65WithToGo(1_500);
		// Global 2,000 blocks at 1,500 to go; the rule's own 1,000 allows it.
		assertEquals(StyleGuard.Severity.AT_LIMIT, severity("Attack: 65", xp, 2_000));
		assertFalse(severity("Attack: 65 buffer 1000", xp, 2_000) == StyleGuard.Severity.AT_LIMIT);
		// And the other way round: global 1,000 allows, the rule's 2,000 blocks.
		assertEquals(StyleGuard.Severity.AT_LIMIT, severity("Attack: 65 buffer 2000", xp, 1_000));
	}

	@Test
	public void syncedRulesAreAppliedFromQuestRouteMessage()
	{
		QuestRouteRules qr = new QuestRouteRules();
		assertTrue(qr.accept(msg(1, Arrays.asList(
			rule("Attack", 65, 1_500, null),
			rule("Prayer", null, null, true),
			rule("Defence", 1.0, null, null)))));
		assertTrue(qr.received());
		List<BuildRule> rules = qr.rules();
		assertEquals(3, rules.size());
		BuildRule attack = null;
		for (BuildRule r : rules)
		{
			if ("Attack".equals(r.skillName()))
			{
				attack = r;
			}
		}
		assertEquals(65, attack.value());
		assertEquals(1_500, attack.buffer());
		assertEquals(StyleGuard.Severity.AT_LIMIT,
			StyleGuard.assess(ATTACK, rules, attackAt65WithToGo(1_400), BUFFER).severity());
	}

	@Test
	public void malformedOrForeignMessagesAreIgnoredAndKeepHeldRules()
	{
		QuestRouteRules qr = new QuestRouteRules();
		assertTrue(qr.accept(msg(1, Collections.singletonList(rule("Attack", 65, null, null)))));
		assertFalse(qr.accept(msg(2, Collections.emptyList())));
		assertFalse(qr.accept(msg(1, null)));
		assertFalse(qr.accept(msg(1, Collections.singletonList(rule("Nope", 5, null, null)))));
		assertFalse(qr.accept(msg(1, Collections.singletonList(rule("Attack", 100, null, null)))));
		assertFalse(qr.accept(msg(1, Collections.singletonList(rule("Attack", 50, -1, null)))));
		assertFalse(qr.accept(msg(1, Collections.singletonList("Attack"))));
		assertFalse(qr.accept(new PluginMessage("other", QuestRouteRules.MESSAGE_NAME, new HashMap<>())));
		assertEquals(1, qr.rules().size());
		// An empty list is valid and clears.
		assertTrue(qr.accept(msg(null, new ArrayList<>())));
		assertTrue(qr.rules().isEmpty());
		assertTrue(qr.received());
	}

	@Test
	public void importCopiesRulesIntoTextBoxFormat()
	{
		QuestRouteRules qr = new QuestRouteRules();
		qr.accept(msg(1, Arrays.asList(rule("Attack", 65, 1_500, null), rule("Prayer", null, null, true))));
		String text = QuestRouteRules.toText(qr.rules());
		assertEquals("Prayer: none\nAttack: 65 buffer 1500", text);
		// Round-trips through the parser unchanged.
		List<BuildRule> back = RuleText.parse(text);
		assertEquals(2, back.size());
		assertTrue(RuleText.problems(text).isEmpty());
	}

	@Test
	public void importWithNoReplyTimesOutAsNotAnswering()
	{
		QuestRouteRules qr = new QuestRouteRules();
		qr.beginImport();
		assertTrue(qr.importPending());
		assertTrue(qr.timeOutImport());
		assertFalse(qr.importPending());
		// A second timeout, or a late reply, is not an import.
		assertFalse(qr.timeOutImport());
		assertTrue(qr.accept(msg(1, Collections.singletonList(rule("Attack", 65, null, null)))));
		assertFalse(qr.takeImportReply());
		assertTrue(QuestRouteRules.NOT_ANSWERING.startsWith("Quest Route not answering"));
	}

	@Test
	public void importReplyIsTakenOnceAndBeatsTheTimeout()
	{
		QuestRouteRules qr = new QuestRouteRules();
		qr.beginImport();
		assertTrue(qr.accept(msg(1, Collections.singletonList(rule("Attack", 65, null, null)))));
		assertTrue(qr.takeImportReply());
		assertFalse(qr.takeImportReply());
		assertFalse(qr.timeOutImport());
	}

	@Test
	public void staleRulesDoNotCountAsAnImportReply()
	{
		// Quest Route answered an earlier request. A new Import still waits for a fresh reply.
		QuestRouteRules qr = new QuestRouteRules();
		qr.accept(msg(1, Collections.singletonList(rule("Attack", 65, null, null))));
		assertTrue(qr.received());
		qr.beginImport();
		assertTrue(qr.timeOutImport());
	}

	@Test
	public void absentQuestRouteLeavesOwnRulesAlone()
	{
		QuestRouteRules qr = new QuestRouteRules();
		assertFalse(qr.received());
		assertTrue(qr.rules().isEmpty());
		assertEquals(StyleGuard.Severity.AT_LIMIT, severity("Attack: 65", attackAt65WithToGo(100), BUFFER));
	}
}
