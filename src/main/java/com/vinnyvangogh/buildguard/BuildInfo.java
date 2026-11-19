package com.vinnyvangogh.buildguard;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Which git commit a development build was made from.
 *
 * <p>{@code build.gradle} writes {@code build-info.properties} into the build
 * output for {@code ./gradlew run}. The Plugin Hub replaces {@code build.gradle}
 * when it builds a release, so that file is absent there and {@link #commit()}
 * is empty: empty means "a release build", and the notes key on the version
 * alone.
 */
final class BuildInfo
{
	static final String RESOURCE = "/com/vinnyvangogh/buildguard/build-info.properties";
	static final String COMMIT_KEY = "commit";

	private BuildInfo()
	{
	}

	/** The short commit hash, or "" in a release build or when git was unavailable. */
	static String commit()
	{
		try (InputStream in = BuildInfo.class.getResourceAsStream(RESOURCE))
		{
			if (in == null)
			{
				return "";
			}
			return parse(in);
		}
		catch (IOException | IllegalArgumentException e)
		{
			return "";
		}
	}

	static String parse(InputStream in) throws IOException
	{
		Properties properties = new Properties();
		properties.load(in);
		String value = properties.getProperty(COMMIT_KEY, "").trim();
		return value.matches("[0-9a-f]{4,40}") ? value : "";
	}
}
