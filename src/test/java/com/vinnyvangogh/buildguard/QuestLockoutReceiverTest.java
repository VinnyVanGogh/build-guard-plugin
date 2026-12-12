package com.vinnyvangogh.buildguard;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.Skill;
import net.runelite.client.events.PluginMessage;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests for the {@code build-guard} / {@code quest-lockouts} PluginMessage
 * receiver and lockout banner rendering.
 */
public class QuestLockoutReceiverTest
{
	private static Map<String, Object> data(Object skill, Object level, Object quests)
	{
		Map<String, Object> map = new HashMap<>();
		if (skill != null)
		{
			map.put("skill", skill);
		}
		if (level != null)
		{
			map.put("level", level);
		}
		if (quests != null)
		{
			map.put("quests", quests);
		}
		return map;
	}

	@Test
	public void validLockoutMessageStoresAndFormatsBannerLine()
	{
		QuestLockoutStore store = new QuestLockoutStore();
		PluginMessage msg = new PluginMessage(
			QuestLockoutStore.NAMESPACE,
			QuestLockoutStore.MESSAGE_NAME,
			data("Defence", 1, Collections.singletonList("Dragon Slayer I")));

		assertTrue(store.accept(msg));
		Map<Skill, QuestLockoutStore.Lockout> snap = store.snapshot();
		assertEquals(1, snap.size());
		assertEquals(1, snap.get(Skill.DEFENCE).level());
		assertEquals(Collections.singletonList("Dragon Slayer I"), snap.get(Skill.DEFENCE).quests());

		WarningSnapshot warning = StyleGuard.buildSnapshot(
			"Controlled",
			EnumSet.of(Skill.ATTACK, Skill.STRENGTH, Skill.DEFENCE),
			Collections.emptyList(),
			SkillXp.unknown(),
			Collections.singletonMap(Skill.DEFENCE, 1),
			StyleGuard.DEFAULT_XP_BUFFER,
			snap);
		assertTrue(warning.active());
		assertEquals("one more level locks out Dragon Slayer I", warning.lockoutLine());
	}

	@Test
	public void lockoutOnlyFiresAtMatchingCurrentLevelAndTrainedSkill()
	{
		QuestLockoutStore store = new QuestLockoutStore();
		store.accept(new PluginMessage(
			QuestLockoutStore.NAMESPACE,
			QuestLockoutStore.MESSAGE_NAME,
			data("attack", 65, Arrays.asList("Quest A", "Quest B", "Quest C"))));

		// Current Attack is 64: one more level (65) does not cross 65.
		WarningSnapshot at64 = StyleGuard.buildSnapshot(
			"Accurate",
			EnumSet.of(Skill.ATTACK),
			Collections.emptyList(),
			SkillXp.unknown(),
			Collections.singletonMap(Skill.ATTACK, 64),
			StyleGuard.DEFAULT_XP_BUFFER,
			store.snapshot());
		assertFalse(at64.active());

		// Current Attack is 65 and style trains Attack -> fires with summary.
		WarningSnapshot at65 = StyleGuard.buildSnapshot(
			"Accurate",
			EnumSet.of(Skill.ATTACK),
			Collections.emptyList(),
			SkillXp.unknown(),
			Collections.singletonMap(Skill.ATTACK, 65),
			StyleGuard.DEFAULT_XP_BUFFER,
			store.snapshot());
		assertTrue(at65.active());
		assertEquals("one more level locks out Quest A, Quest B (+1 more)", at65.lockoutLine());

		// Style trains Strength only -> does not fire for Attack lockout.
		WarningSnapshot wrongSkill = StyleGuard.buildSnapshot(
			"Aggressive",
			EnumSet.of(Skill.STRENGTH),
			Collections.emptyList(),
			SkillXp.unknown(),
			Collections.singletonMap(Skill.ATTACK, 65),
			StyleGuard.DEFAULT_XP_BUFFER,
			store.snapshot());
		assertFalse(wrongSkill.active());
	}

	@Test
	public void emptyQuestListClearsStoredLockoutForSkill()
	{
		QuestLockoutStore store = new QuestLockoutStore();
		store.accept(new PluginMessage(
			QuestLockoutStore.NAMESPACE,
			QuestLockoutStore.MESSAGE_NAME,
			data("Defence", 1, Collections.singletonList("Dragon Slayer I"))));
		assertEquals(1, store.snapshot().size());

		assertTrue(store.accept(new PluginMessage(
			QuestLockoutStore.NAMESPACE,
			QuestLockoutStore.MESSAGE_NAME,
			data("Defence", 1, Collections.emptyList()))));
		assertTrue(store.snapshot().isEmpty());
	}

	@Test
	public void ignoresWrongNamespaceWrongNameAndBadPayloads()
	{
		QuestLockoutStore store = new QuestLockoutStore();
		// Seed one good entry to verify bad messages never overwrite or clear it.
		assertTrue(store.accept(new PluginMessage(
			QuestLockoutStore.NAMESPACE,
			QuestLockoutStore.MESSAGE_NAME,
			data("Defence", 1, Collections.singletonList("Nature Spirit")))));

		assertFalse(store.accept(null));
		assertFalse(store.accept(new PluginMessage("other-plugin", QuestLockoutStore.MESSAGE_NAME,
			data("Attack", 60, Collections.singletonList("Q")))));
		assertFalse(store.accept(new PluginMessage(QuestLockoutStore.NAMESPACE, "other-name",
			data("Attack", 60, Collections.singletonList("Q")))));
		assertFalse(store.accept(new PluginMessage(QuestLockoutStore.NAMESPACE, QuestLockoutStore.MESSAGE_NAME,
			Collections.emptyMap())));
		assertFalse(store.accept(new PluginMessage(QuestLockoutStore.NAMESPACE, QuestLockoutStore.MESSAGE_NAME,
			data("Basketweaving", 1, Collections.singletonList("Q")))));
		assertFalse(store.accept(new PluginMessage(QuestLockoutStore.NAMESPACE, QuestLockoutStore.MESSAGE_NAME,
			data(123, 1, Collections.singletonList("Q")))));
		assertFalse(store.accept(new PluginMessage(QuestLockoutStore.NAMESPACE, QuestLockoutStore.MESSAGE_NAME,
			data("Attack", 0, Collections.singletonList("Q")))));
		assertFalse(store.accept(new PluginMessage(QuestLockoutStore.NAMESPACE, QuestLockoutStore.MESSAGE_NAME,
			data("Attack", 100, Collections.singletonList("Q")))));
		assertFalse(store.accept(new PluginMessage(QuestLockoutStore.NAMESPACE, QuestLockoutStore.MESSAGE_NAME,
			data("Attack", "65", Collections.singletonList("Q")))));
		assertFalse(store.accept(new PluginMessage(QuestLockoutStore.NAMESPACE, QuestLockoutStore.MESSAGE_NAME,
			data("Attack", 65.5, Collections.singletonList("Q")))));
		assertFalse(store.accept(new PluginMessage(QuestLockoutStore.NAMESPACE, QuestLockoutStore.MESSAGE_NAME,
			data("Attack", 65, "not-a-list"))));
		assertFalse(store.accept(new PluginMessage(QuestLockoutStore.NAMESPACE, QuestLockoutStore.MESSAGE_NAME,
			data("Defence", 1, Arrays.asList(123, "   ", null)))));

		Map<Skill, QuestLockoutStore.Lockout> snap = store.snapshot();
		assertEquals(1, snap.size());
		assertEquals(Collections.singletonList("Nature Spirit"), snap.get(Skill.DEFENCE).quests());
	}
}
