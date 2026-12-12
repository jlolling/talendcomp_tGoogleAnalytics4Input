/**
 * Copyright 2022 Jan Lolling jan.lolling@gmail.com
 * 
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package de.jlo.talendcomp.google.analytics.ga4;

import java.io.File;
import java.io.FileInputStream;
import java.text.ParseException;
import java.time.Duration;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.google.analytics.data.v1beta.BetaAnalyticsDataClient;
import com.google.analytics.data.v1beta.BetaAnalyticsDataSettings;
import com.google.api.gax.core.FixedCredentialsProvider;
import com.google.auth.oauth2.GoogleCredentials;

public class GoogleAnalyticsBase {

	private Logger logger = LogManager.getLogger(GoogleAnalyticsBase.class);
	private static final Map<String, GoogleAnalyticsBase> clientCache = new HashMap<String, GoogleAnalyticsBase>();
	private int timeoutInSeconds = 120;
	private Date currentDate;
	private File jsonAuthFile = null;
	private int errorCode = 0;
	private boolean success = true;
	private BetaAnalyticsDataClient analyticsDataClient = null;
	
	protected BetaAnalyticsDataClient getAnalyticsClient() {
		return analyticsDataClient;
	}
	
	public void setAnalyticsClient(BetaAnalyticsDataClient analyticsDataClient) {
		this.analyticsDataClient = analyticsDataClient;
	}

	public static void putIntoCache(String key, GoogleAnalyticsBase gai) {
		clientCache.put(key, gai);
	}
	
	public static GoogleAnalyticsBase getFromCache(String key) {
		return clientCache.get(key);
	}
	
	public void setTimeoutInSeconds(int timeoutInSeconds) {
		this.timeoutInSeconds = timeoutInSeconds;
	}
	
	public void setJsonCredentialFile(String filePath) throws Exception {
		Util.assertNotEmpty(filePath, "File path to json file cannot be null or empty!");
		jsonAuthFile = new File(filePath);
		if (jsonAuthFile.canRead() == false) {
			throw new Exception("Json credential file: " + jsonAuthFile.getAbsolutePath() + " cannot be read!");
		}
	}
	
	public void initializeAnalyticsClient() throws Exception {
		if (jsonAuthFile == null) {
			throw new Exception("json credential file is not set");
		}
		GoogleCredentials credentials = null;
		try (FileInputStream in = new FileInputStream(jsonAuthFile)) {
			credentials = GoogleCredentials.fromStream(in);
		}
		// close a client from a previous initialization, otherwise its channel leaks
		shutdownAnalyticsClient();
		analyticsDataClient = BetaAnalyticsDataClient.create(buildSettings(credentials, timeoutInSeconds));
	}

	/**
	 * Builds the client settings. A timeout > 0 replaces the default timeouts of the report requests.
	 *
	 * @param credentials the credentials
	 * @param timeoutInSeconds timeout for one report request including the retries of the client library
	 * @return the settings
	 * @throws Exception if the settings cannot be built
	 */
	static BetaAnalyticsDataSettings buildSettings(GoogleCredentials credentials, int timeoutInSeconds) throws Exception {
		BetaAnalyticsDataSettings.Builder builder = BetaAnalyticsDataSettings.newBuilder()
				.setCredentialsProvider(FixedCredentialsProvider.create(credentials));
		if (timeoutInSeconds > 0) {
			builder.runReportSettings().setRetrySettings(
					builder.runReportSettings().getRetrySettings().toBuilder()
						.setLogicalTimeout(Duration.ofSeconds(timeoutInSeconds))
						.build());
		}
		return builder.build();
	}

	/**
	 * Initializes the client again if it has been closed before, e.g. a client kept for iterations.
	 *
	 * @throws Exception if the initialization fails
	 */
	protected void ensureAnalyticsClient() throws Exception {
		if (analyticsDataClient == null || analyticsDataClient.isShutdown()) {
			initializeAnalyticsClient();
		}
	}
	
	public Date getCurrentDate() throws ParseException {
		return currentDate;
	}

	public int getErrorCode() {
		return errorCode;
	}

	public boolean isSuccess() {
		return success;
	}
	
	public void info(String message) {
		if (logger != null) {
			logger.info(message);
		} else {
			System.out.println("INFO:" + message);
		}
	}
	
	public void debug(String message) {
		if (logger != null) {
			logger.debug(message);
		} else {
			System.out.println("DEBUG:" + message);
		}
	}

	public void warn(String message) {
		if (logger != null) {
			logger.warn(message);
		} else {
			System.err.println("WARN:" + message);
		}
	}

	public void warn(String message, Throwable t) {
		if (logger != null) {
			logger.warn(message, t);
		} else {
			System.err.println("WARN:" + message);
		}
	}

	public void error(String message) {
		if (logger != null) {
			logger.error(message);
		} else {
			System.err.println("ERROR:" + message);
		}
	}

	public void error(String message, Exception e) {
		if (logger != null) {
			if (e != null) {
				logger.error(message, e);
			} else {
				logger.error(message);
			}
		} else {
			System.err.println("ERROR:" + message);
		}
	}

	public int getTimeoutInSeconds() {
		return timeoutInSeconds;
	}

	/**
	 * Shuts down the analytics client (if any) and waits until it is terminated.
	 */
	private void shutdownAnalyticsClient() {
		if (analyticsDataClient != null) {
			info("Close analytics client...");
			try {
				analyticsDataClient.shutdownNow();
				while (true) {
					if (analyticsDataClient.awaitTermination(10000, TimeUnit.MILLISECONDS)) {
						break;
					}
				}
			} catch (Throwable t) {
				warn("Shutdown analytics client interrupted or failed: " + t.getMessage(), t);
			}
			analyticsDataClient = null;
		}
	}

	public void close() {
		shutdownAnalyticsClient();
		info("Shutdown analytics client finished");
	}

}
