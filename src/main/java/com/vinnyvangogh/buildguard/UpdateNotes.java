package com.vinnyvangogh.buildguard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The game-chat lines posted on the first login after the plugin updates.
 *
 * <p>The stored "last seen" value is a <em>stamp</em>: the release
 * {@link #VERSION}, and in a development build also the git commit the build
 * was made from ({@link BuildInfo}), so a developer sees the notes again each
 * time the commit changes. A release build has no commit and its stamp is the
 * bare version.
 *
 * <p>Nothing stored is either a player coming from a version that never stored
 * one or a brand-new install. The Hub updates plugins while the client starts,
 * so an update starts the plugin on the login screen; an install from the
 * Plugin Hub panel starts it in a running, usually logged-in client. Nothing
 * stored and started logged in is therefore read as a fresh install and gets
 * one welcome line instead of the whole list.
 */
final class UpdateNotes
{
	/**
	 * The release version, the source of truth for the "what's new" stamp.
	 * Bumped by hand each release; runelite-plugin.properties leaves its
	 * {@code version} empty because the Plugin Hub fills that in.
	 */
	static final String VERSION = "0.1.0";

	/** Where the settings are, as the settings panel titles them. */
	static final String CONFIGURE = "Configure Build Guard";

	/** What this version offers, written for a player reading it in the chat. */
	static final List<String> NOTES = Collections.unmodifiableList(Arrays.asList(
		"Banner, overlay and chat warnings when an attack style nears or hits a cap XP buffer (default 2,000 XP).",
		"Per-rule XP buffer syntax ('Attack: 65 buffer 1500'), opt-in style hiding, and quest-lockout warnings.",
		"Share your build with your RuneLite Party: rules, levels, at-risk line and gear (off by default).",
		"Set your rules in " + CONFIGURE + ", and turn on 'Show what's new' there to read this again."
	));

	static final String WELCOME = "Build Guard " + VERSION
		+ " is on. Type your build rules in " + CONFIGURE + ".";

	private UpdateNotes()
	{
	}

	/** The value stored as seen for a build: the version, plus the commit in a dev build. */
	static String stamp(String commit)
	{
		return isNullOrEmpty(commit) ? VERSION : VERSION + "+" + commit;
	}

	/** The title line, naming the version and, in a dev build, the commit. */
	static String title(String commit)
	{
		return "Build Guard updated to " + stamp(commit) + ". What's new:";
	}

	/**
	 * What to post on this login, the title first; empty when nothing.
	 *
	 * @param lastSeen         the stored last-seen stamp, "" when none
	 * @param enabled          the "Show update notes in chat" setting
	 * @param startedLoggedIn  whether the plugin started while already logged in
	 * @param commit           the dev build's git commit, "" in a release build
	 */
	static List<String> toShow(String lastSeen, boolean enabled, boolean startedLoggedIn, String commit)
	{
		if (!enabled || !needsRecord(lastSeen, commit))
		{
			return Collections.emptyList();
		}
		if (isNullOrEmpty(lastSeen) && startedLoggedIn)
		{
			return Collections.singletonList(WELCOME);
		}
		return all(commit);
	}

	/** The full list, title first, regardless of what was seen: the "Show what's new" button. */
	static List<String> all(String commit)
	{
		final List<String> lines = new ArrayList<>(NOTES.size() + 1);
		lines.add(title(commit));
		lines.addAll(NOTES);
		return lines;
	}

	/** Whether this build's stamp still has to be stored as seen; true with the setting off too. */
	static boolean needsRecord(String lastSeen, String commit)
	{
		return !stamp(commit).equals(lastSeen);
	}

	private static boolean isNullOrEmpty(String s)
	{
		return s == null || s.isEmpty();
	}
}
