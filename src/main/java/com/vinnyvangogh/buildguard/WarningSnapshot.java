package com.vinnyvangogh.buildguard;

/**
 * Immutable snapshot rendered by the banner and compact overlay.
 * Rebuilt on the client thread whenever attack style, stats, rules, or quest
 * lockouts change, and published via a volatile field so renderers do zero work.
 */
final class WarningSnapshot
{
	static final WarningSnapshot NONE = new WarningSnapshot(
		StyleGuard.Severity.NONE, "", "", "", "", "", "");

	private final StyleGuard.Severity severity;
	private final String styleName;
	private final String bannerHeadline;
	private final String bannerDetail;
	private final String lockoutLine;
	private final String overlayLeft;
	private final String overlayRight;

	WarningSnapshot(
		StyleGuard.Severity severity,
		String styleName,
		String bannerHeadline,
		String bannerDetail,
		String lockoutLine,
		String overlayLeft,
		String overlayRight)
	{
		this.severity = severity == null ? StyleGuard.Severity.NONE : severity;
		this.styleName = styleName == null ? "" : styleName;
		this.bannerHeadline = bannerHeadline == null ? "" : bannerHeadline;
		this.bannerDetail = bannerDetail == null ? "" : bannerDetail;
		this.lockoutLine = lockoutLine == null ? "" : lockoutLine;
		this.overlayLeft = overlayLeft == null ? "" : overlayLeft;
		this.overlayRight = overlayRight == null ? "" : overlayRight;
	}

	boolean active()
	{
		return severity != StyleGuard.Severity.NONE;
	}

	StyleGuard.Severity severity()
	{
		return severity;
	}

	String styleName()
	{
		return styleName;
	}

	String bannerHeadline()
	{
		return bannerHeadline;
	}

	String bannerDetail()
	{
		return bannerDetail;
	}

	String lockoutLine()
	{
		return lockoutLine;
	}

	boolean hasLockout()
	{
		return !lockoutLine.isEmpty();
	}

	String overlayLeft()
	{
		return overlayLeft;
	}

	String overlayRight()
	{
		return overlayRight;
	}
}
