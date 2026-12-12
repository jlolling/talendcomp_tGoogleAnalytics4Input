package de.jlo.talendcomp.google.analytics.ga4.v1;

import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import de.jlo.talendcomp.google.analytics.ga4.DimensionValue;
import de.jlo.talendcomp.google.analytics.ga4.MetricValue;

/**
 * Runs real queries against the Google Analytics 4 Data API.
 * <p>
 * The settings are read from the file <code>ga4_input_test.properties</code> in the user home directory.
 * Another file can be set with the system property <code>ga4.test.properties</code>.
 * If the file does not exist, the tests are skipped.
 * See <code>src/test/resources/ga4_input_test.properties.example</code> for the keys.
 */
public class TestGoogleAnalyticsInput {

	private static final String PROPERTIES_FILE_NAME = "ga4_input_test.properties";
	private static final String PROPERTIES_FILE_SYSTEM_PROPERTY = "ga4.test.properties";

	private GoogleAnalyticsInput gi;

	private static File getPropertiesFile() {
		String path = System.getProperty(PROPERTIES_FILE_SYSTEM_PROPERTY);
		if (path != null && path.trim().isEmpty() == false) {
			return new File(path.trim());
		}
		return new File(System.getProperty("user.home"), PROPERTIES_FILE_NAME);
	}

	private static String getRequired(Properties props, String key) {
		String value = props.getProperty(key);
		if (value == null || value.trim().isEmpty()) {
			throw new IllegalStateException("Property " + key + " is missing in the test properties file");
		}
		return value.trim();
	}

	private static String getOptional(Properties props, String key) {
		String value = props.getProperty(key);
		if (value == null || value.trim().isEmpty()) {
			return null;
		}
		return value.trim();
	}

	@Before
	public void setup() throws Exception {
		File propertiesFile = getPropertiesFile();
		assumeTrue("Test properties file " + propertiesFile.getAbsolutePath() + " not found, skip test", propertiesFile.canRead());
		Properties props = new Properties();
		try (InputStream in = new FileInputStream(propertiesFile)) {
			props.load(in);
		}
		gi = new GoogleAnalyticsInput();
		gi.setJsonCredentialFile(getRequired(props, "credential.file"));
		gi.setFetchSize(Integer.parseInt(props.getProperty("fetch.size", "0").trim()));
		gi.setTimeoutInSeconds(Integer.parseInt(props.getProperty("timeout.seconds", "240").trim()));
		gi.initializeAnalyticsClient();
		gi.setPropertyId(getRequired(props, "property.id"));
		gi.setStartDate(getRequired(props, "start.date"));
		gi.setEndDate(getRequired(props, "end.date"));
		gi.setDimensions(getRequired(props, "dimensions"));
		gi.setMetrics(getRequired(props, "metrics"));
		gi.setDimensionFilters(getOptional(props, "dimension.filters"));
		gi.setMetricFilters(getOptional(props, "metric.filters"));
	}

	@After
	public void tearDown() {
		if (gi != null) {
			gi.close();
		}
	}

	@Test
	public void testFetchPlainData() throws Exception {
		gi.executeQuery();
		System.out.println("total results:" + gi.getExpectedTotalPlainRowCount());
		int countRecords = 0;
		while (gi.hasNextPlainRecord()) {
			List<String> record = gi.getNextPlainRecord();
			System.out.println("#" + gi.getCurrentIndexOverAll() + "\t" + String.join("\t|\t", record));
			countRecords++;
		}
		System.out.println("getOverallCount:" + gi.getOverAllCountRows());
		assertTrue("No plain records received", countRecords > 0);
	}

	/**
	 * A client kept for iterations is closed at the end of a run (or by an older job).
	 * The next query must initialize it again instead of failing.
	 */
	@Test
	public void testQueryAgainAfterClose() throws Exception {
		gi.executeQuery();
		while (gi.hasNextPlainRecord()) {
			gi.getNextPlainRecord();
		}
		gi.close();
		gi.executeQuery();
		int countRecords = 0;
		while (gi.hasNextPlainRecord()) {
			gi.getNextPlainRecord();
			countRecords++;
		}
		assertTrue("No plain records received after close", countRecords > 0);
	}

	@Test
	public void testFetchNormalizedData() throws Exception {
		gi.executeQuery();
		System.out.println("total results:" + gi.getExpectedTotalPlainRowCount());
		int countRecords = 0;
		while (gi.nextNormalizedRecord()) {
			DimensionValue dv = gi.getCurrentDimensionValue();
			if (dv != null) {
				System.out.println("DM: rowNum=" + dv.rowNum + " dimension=" + dv.name + " value=" + dv.value);
			}
			MetricValue mv = gi.getCurrentMetricValue();
			if (mv != null) {
				System.out.println("MV: rowNum=" + mv.rowNum + " metric=" + mv.name + " value=" + mv.value);
			}
			countRecords++;
		}
		assertTrue("No normalized records received", countRecords > 0);
	}

}
