package com.vinnyvangogh.buildguard;

import java.util.List;

/**
 * The side panel's one-line verdict on the current attack style, built from the
 * same buffer-aware assessment the banner and chat warning use, so the panel
 * cannot say "Safe" while the banner says near cap.
 */
final class PanelStatus
{
	/** Shown when the style trains nothing the rules restrict, or Build Guard is off. */
	static final PanelStatus SAFE = new PanelStatus(StyleGuard.Severity.NONE,
		"Safe: this style trains nothing your rules restrict.");

	private final StyleGuard.Severity severity;
	private final String text;

	private PanelStatus(StyleGuard.Severity severity, String text)
	{
		this.severity = severity;
		this.text = text;
	}

	/** NONE is safe (plain), NEAR is amber, AT_LIMIT is red. */
	StyleGuard.Severity severity()
	{
		return severity;
	}

	String text()
	{
		return text;
	}

	/** The status for one style: the worst finding decides the colour, every finding is named. */
	static PanelStatus of(String styleName, StyleGuard.Assessment assessment)
	{
		if (assessment == null || assessment.severity() == StyleGuard.Severity.NONE
			|| assessment.findings().isEmpty())
		{
			return SAFE;
		}
		String style = styleName == null || styleName.isEmpty() ? "This style" : styleName;
		List<StyleGuard.Finding> findings = assessment.findings();
		String detail = StyleGuard.buildDetail(style, findings);
		if (assessment.severity() == StyleGuard.Severity.AT_LIMIT)
		{
			return new PanelStatus(StyleGuard.Severity.AT_LIMIT, "Breaks a rule: " + detail + ".");
		}
		return new PanelStatus(StyleGuard.Severity.NEAR, "Near a cap: " + detail + ".");
	}
}
