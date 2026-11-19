package com.vinnyvangogh.buildguard;

import java.io.ByteArrayInputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The "what's new" chat lines: once per version (and per commit in a dev
 * build), never with the toggle off, and a single welcome line, not the whole
 * list, for a fresh install.
 */
public class UpdateNotesTest
{
	private static final String NEVER_SEEN = "";
	private static final String RELEASE = "";
	private static final String DEV = "abc1234";

	@Test
	public void versionIsThePluginPropertiesVersion() throws Exception
	{
		final Properties properties = new Properties();
		try (Reader reader = Files.newBufferedReader(Paths.get("runelite-plugin.properties")))
		{
			properties.load(reader);
		}
		assertEquals(properties.getProperty("version"), UpdateNotes.VERSION);
	}

	@Test
	public void anUpdateShowsTheTitleThenTheNotes()
	{
		final List<String> lines = UpdateNotes.toShow(NEVER_SEEN, true, false, RELEASE);

		assertEquals(UpdateNotes.title(RELEASE), lines.get(0));
		assertEquals(UpdateNotes.NOTES, lines.subList(1, lines.size()));
	}

	@Test
	public void aStoredOlderVersionShowsTheNotesWhereverThePluginStarted()
	{
		assertEquals(UpdateNotes.title(RELEASE), UpdateNotes.toShow("0.0.9", true, false, RELEASE).get(0));
		assertEquals(UpdateNotes.title(RELEASE), UpdateNotes.toShow("0.0.9", true, true, RELEASE).get(0));
	}

	@Test
	public void theSeenStampShowsNothing()
	{
		assertTrue(UpdateNotes.toShow(UpdateNotes.VERSION, true, false, RELEASE).isEmpty());
		assertTrue(UpdateNotes.toShow(UpdateNotes.stamp(DEV), true, true, DEV).isEmpty());
	}

	@Test
	public void theToggleOffShowsNothing()
	{
		assertTrue(UpdateNotes.toShow(NEVER_SEEN, false, false, RELEASE).isEmpty());
		assertTrue(UpdateNotes.toShow(NEVER_SEEN, false, true, RELEASE).isEmpty());
		assertTrue(UpdateNotes.toShow("0.0.9", false, false, DEV).isEmpty());
	}

	@Test
	public void aFreshInstallGetsOneWelcomeLine()
	{
		final List<String> lines = UpdateNotes.toShow(NEVER_SEEN, true, true, RELEASE);

		assertEquals(1, lines.size());
		assertEquals(UpdateNotes.WELCOME, lines.get(0));
	}

	@Test
	public void showsOnceAcrossLoginsAndHops()
	{
		final List<String> posted = new ArrayList<>();
		String stored = NEVER_SEEN;
		for (int login = 0; login < 4; login++)
		{
			posted.addAll(UpdateNotes.toShow(stored, true, false, RELEASE));
			if (UpdateNotes.needsRecord(stored, RELEASE))
			{
				stored = UpdateNotes.stamp(RELEASE);
			}
		}

		assertEquals(UpdateNotes.toShow(NEVER_SEEN, true, false, RELEASE), posted);
	}

	@Test
	public void theToggleOffStillRecordsTheStamp()
	{
		// Turned off now, back on later: the old notes must not appear then.
		assertTrue(UpdateNotes.needsRecord(NEVER_SEEN, RELEASE));
		assertTrue(UpdateNotes.needsRecord("0.0.9", RELEASE));
		assertFalse(UpdateNotes.needsRecord(UpdateNotes.VERSION, RELEASE));
	}

	@Test
	public void aDevBuildShowsTheNotesAgainWhenTheCommitChanges()
	{
		final String seen = UpdateNotes.stamp(DEV);

		assertTrue(UpdateNotes.toShow(seen, true, false, DEV).isEmpty());
		final List<String> lines = UpdateNotes.toShow(seen, true, false, "def5678");
		assertTrue(lines.get(0).contains(UpdateNotes.VERSION + "+def5678"));
		assertEquals(UpdateNotes.NOTES, lines.subList(1, lines.size()));
	}

	@Test
	public void aReleaseStampIsTheBareVersionAndADevStampAddsTheCommit()
	{
		assertEquals(UpdateNotes.VERSION, UpdateNotes.stamp(RELEASE));
		assertEquals(UpdateNotes.VERSION, UpdateNotes.stamp(null));
		assertEquals(UpdateNotes.VERSION + "+" + DEV, UpdateNotes.stamp(DEV));
		// A dev stamp is not the release stamp, so moving between them re-shows.
		assertTrue(UpdateNotes.needsRecord(UpdateNotes.VERSION, DEV));
		assertTrue(UpdateNotes.needsRecord(UpdateNotes.stamp(DEV), RELEASE));
	}

	@Test
	public void theShowWhatsNewButtonPostsTheFullListEvenWhenSeen()
	{
		final List<String> lines = UpdateNotes.all(RELEASE);

		assertEquals(UpdateNotes.title(RELEASE), lines.get(0));
		assertEquals(UpdateNotes.NOTES.size() + 1, lines.size());
	}

	@Test
	public void notesAreShortAndEndWithWhereToConfigure()
	{
		for (String line : UpdateNotes.NOTES)
		{
			assertTrue("too long for a chat line: " + line, line.length() <= 110);
		}
		assertTrue(UpdateNotes.NOTES.get(UpdateNotes.NOTES.size() - 1).contains(UpdateNotes.CONFIGURE));
		assertTrue(UpdateNotes.title(RELEASE).contains(UpdateNotes.VERSION));
		assertTrue(UpdateNotes.WELCOME.contains(UpdateNotes.VERSION));
	}

	@Test
	public void buildInfoReadsACommitAndRefusesAnythingElse() throws Exception
	{
		assertEquals(DEV, BuildInfo.parse(stream("commit=abc1234\n")));
		assertEquals("", BuildInfo.parse(stream("commit=\n")));
		assertEquals("", BuildInfo.parse(stream("commit=not a hash\n")));
		assertEquals("", BuildInfo.parse(stream("other=1\n")));
	}

	@Test
	public void theNewKeysAreDeclaredOnTheConfig() throws Exception
	{
		assertEquals("lastSeenVersion", BuildGuardConfig.LAST_SEEN_VERSION);
		assertEquals("showWhatsNew", BuildGuardConfig.WHATS_NEW_KEY);
		assertTrue(BuildGuardConfig.class.getMethod("showUpdateNotes").isDefault());
	}

	private static ByteArrayInputStream stream(String s)
	{
		return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));
	}
}
