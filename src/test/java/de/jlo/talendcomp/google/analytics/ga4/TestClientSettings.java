package de.jlo.talendcomp.google.analytics.ga4;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import java.time.Duration;

import org.junit.Test;

import com.google.analytics.data.v1beta.BetaAnalyticsDataSettings;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;

/**
 * Checks that the timeout setting reaches the report requests. No network needed.
 */
public class TestClientSettings {

	private static GoogleCredentials dummyCredentials() {
		return GoogleCredentials.create(new AccessToken("dummy", null));
	}

	@Test
	public void testTimeoutIsApplied() throws Exception {
		BetaAnalyticsDataSettings settings = GoogleAnalyticsBase.buildSettings(dummyCredentials(), 240);
		assertEquals(Duration.ofSeconds(240), settings.runReportSettings().getRetrySettings().getTotalTimeoutDuration());
		assertEquals(Duration.ofSeconds(240), settings.runReportSettings().getRetrySettings().getMaxRpcTimeoutDuration());
	}

	@Test
	public void testNoTimeoutKeepsDefaults() throws Exception {
		BetaAnalyticsDataSettings defaults = BetaAnalyticsDataSettings.newBuilder().build();
		BetaAnalyticsDataSettings settings = GoogleAnalyticsBase.buildSettings(dummyCredentials(), 0);
		assertEquals(defaults.runReportSettings().getRetrySettings(), settings.runReportSettings().getRetrySettings());
		assertNotEquals(Duration.ofSeconds(240), settings.runReportSettings().getRetrySettings().getTotalTimeoutDuration());
	}

}
