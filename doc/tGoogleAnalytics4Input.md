# tGoogleAnalytics4Input

Talend component to read reports from Google Analytics 4 (GA4) through the Google Analytics Data API, as a flat flow or as two normalized flows for dimensions and metrics.

> **Applies to:** component version 2.9 (`pom.xml`), code state December 2026.
> **Related component:** [tGoogleAnalytics4Management](https://github.com/jlolling/talendcomp_tGoogleAnalytics4Management/blob/master/doc/tGoogleAnalytics4Management.md) reads the accounts, properties, dimensions and metrics you can use in this component.

## Contents

1. [How it works](#how-it-works)
2. [Installation](#installation)
3. [Prerequisites](#prerequisites)
4. [Quick start](#quick-start)
5. [Basic settings](#basic-settings)
6. [Advanced settings](#advanced-settings)
7. [Dimensions and metrics](#dimensions-and-metrics)
8. [Filters](#filters)
9. [Sorting](#sorting)
10. [Flat output and its schema](#flat-output-and-its-schema)
11. [Normalized output](#normalized-output)
12. [Paging, retries and error handling](#paging-retries-and-error-handling)
13. [Return values](#return-values)
14. [Logging](#logging)
15. [Scenarios](#scenarios)
16. [Migrating from tGoogleAnalyticsInput (Universal Analytics)](#migrating-from-tgoogleanalyticsinput-universal-analytics)
17. [Known limitations](#known-limitations)
18. [Troubleshooting](#troubleshooting)

## How it works

- The component sends one report request (`runReport` of the Data API v1beta) for one GA4 property and one date range.
- It authenticates with a **JSON key file** only. To change the account, or the account type, you replace the file; the job stays the same.
- The result rows are delivered either as one **flat flow** (dimensions and metrics as columns) or as two **normalized flows** (one record per dimension value and one per metric value).
- Large results are read in pages. The component requests the next page automatically until all rows of the report are read.
- Failed requests are retried with a growing wait time, as long as Google marks the error as retryable.
- The component is a start component: it has no input flow. It can be placed inside an iteration (for example after `tFlowToIterate`) to run many reports.

## Installation

- Since version 2.8 the component is built for **Java 17**. It needs a Talend Studio and a job runtime with Java 17 (Talend 8 or [Talaxie](https://talaxie.github.io/)).
- Copy the folder `tGoogleAnalytics4Input` (from a release or from `target/components` after `mvn install`) into the user component folder of your Studio. The folder contains the component and all libraries it needs.
- How to set up the user component folder is described on the [help page for custom components](https://jan-lolling.de/).
- After a restart (or *Refresh components*) the component is in the palette under **Business/Google**.

## Prerequisites

1. **A Google Cloud project** with the **Google Analytics Data API** enabled: <https://console.cloud.google.com/apis/library/analyticsdata.googleapis.com>
2. **A JSON key file.** Recommended for automated jobs is a **service account**: create it in the Cloud project (*IAM & Admin > Service accounts*), then *Keys > Add key > Create new key > JSON*. Keep the downloaded file safe; it grants access to all data the service account can see.
   The file is read with Google's standard credential loader, so a key file of type `authorized_user` works as well. Every other way of logging in (P12 files, interactive browser login) is not supported.
3. **Access to the GA4 property.** In Google Analytics go to *Admin > Property access management* and add the e-mail address of the service account (`...@<project>.iam.gserviceaccount.com`) with at least the role **Viewer**.
4. **The property ID.** You find it in Google Analytics under *Admin > Property details*. It is a number, for example `310976591`. It is not the measurement ID (`G-...`).

## Quick start

1. Place a `tGoogleAnalytics4Input` in the job.
2. **Key File (\*.json):** path to the JSON key file.
3. **GA4 Property-ID:** `310976591`
4. **Start Date** `"2022-07-01"`, **End Date** `"2022-07-30"`
5. **Dimensions** `"country"`, **Metrics** `"activeUsers,sessions"`
6. Edit the schema: `country` (String), `activeUsers` (Double), `sessions` (Double). Dimensions first, then metrics, in the order of the settings.
7. Connect the output to a `tLogRow` and run the job.

![Job design and settings for the flat output](tGoogleAnalytics4Input_job_design_plain_output.png)

## Basic settings

The column *Input* names the kind of field:

| Input | Meaning |
|---|---|
| **Java code** (type) | Text field. The content is put into the generated job code as a Java expression of the given type: text in double quotes (`"country"`), numbers without. Context variables, `globalMap` values and method calls are possible (`context.my_value`). Optional fields can stay empty. |
| **Check box** | On or off. |
| **Schema** | Columns of an output flow. |

Check boxes and schemas are fixed when the job code is generated and cannot be set by a context variable. Some fields are only visible under the conditions given in their description.

| Setting (UI label) | Internal name | Input | Required | Default | Description |
|---|---|---|---|---|---|
| Key File (\*.json) | `JSON_KEY_FILE` | Java code (String, file path) | yes | – | Path to the JSON key file (see [Prerequisites](#prerequisites)). The component fails at once if the file cannot be read. |
| GA4 Property-ID | `PROPERTY_ID` | Java code (String, Integer or Long) | yes | – | Numeric GA4 property ID. Can be given as number (`310976591`), as String (`"310976591"`) or as an Integer or Long variable. A number above 2147483647 needs the suffix `L` (`12345678901L`) or quotes. Values with fewer than 5 characters are rejected. |
| Start Date | `START_DATE` | Java code (String or Date) | yes | – | First day of the report as String `"yyyy-MM-dd"` or as `java.util.Date` (for example `TalendDate.addDate(TalendDate.getCurrentDate(), -1, "dd")`). |
| End Date | `END_DATE` | Java code (String or Date) | yes | – | Last day of the report (inclusive) as String `"yyyy-MM-dd"` or as `java.util.Date`. For one day use the same value as the start date. Relative values of the API such as `"yesterday"` or `"7daysAgo"` are **not** possible, because the component parses this value as date. |
| Dimensions | `DIMENSIONS` | Java code (String) | no | – | Comma separated list of dimension API names, for example `"date,country,customEvent:shop_id"`. See [Dimensions and metrics](#dimensions-and-metrics). |
| Metrics | `METRICS` | Java code (String) | yes | – | Comma separated list of metric API names or calculated metrics, for example `"activeUsers,sessions"`. |
| Dimension Filters | `DIMENSION_FILTERS` | Java code (String) | no | – | Filter on dimension values. See [Filters](#filters). |
| Metric Filters | `METRIC_FILTERS` | Java code (String) | no | – | Filter on metric values. See [Filters](#filters). |
| Sort By | `SORTS` | Java code (String) | no | – | Comma separated list of dimensions to sort by, `-` in front for descending. See [Sorting](#sorting). |
| Normalized output flows | `NORMALIZED_OUTPUT` | Check box | no | false | Off: one flat output flow. On: two output flows *Dimensions* and *Metrics*. See [Normalized output](#normalized-output). |
| Exclude date dimension and provide value as return value | `DENORMALIZE_DATE` | Check box | no | false | Only with normalized output. Removes the dimension `date` from the dimension flow and provides its value as `CURRENT_DATE` instead. |
| Schema | `SCHEMA` | Schema | no | – | Schema of the flat output flow (connector `FLOW`), defined by you. Only visible without normalized output. See [Flat output and its schema](#flat-output-and-its-schema). |
| Schema Dimensions | `SCHEMA_DIMENSIONS` | Schema | | fixed | Read-only schema of the flow *Dimensions*. Only visible with normalized output. See [Normalized output](#normalized-output). |
| Schema Metrics | `SCHEMA_METRICS` | Schema | | fixed | Read-only schema of the flow *Metrics*. Only visible with normalized output. See [Normalized output](#normalized-output). |
| Die on Error | `DIE_ON_ERROR` | Check box | no | **true** | On: an error stops the job. Off: the error is printed, `ERROR_MESSAGE` and `ERROR_CODE` are set, and the component stops reading. |

## Advanced settings

| Setting (UI label) | Internal name | Input | Default | Description |
|---|---|---|---|---|
| Max attempts in case of errors | `MAX_ATTEMPTS` | Java code (Integer) | `5` | How many times a request is sent before the component gives up. See [Paging, retries and error handling](#paging-retries-and-error-handling). |
| Timeout in s | `TIMEOUT_IN_SEC` | Java code (int) | `240` | Maximum time for one request (one page) including the internal retries of the Google client library. When it is exceeded, the request fails with `DEADLINE_EXCEEDED` and the component retries it (see [Paging, retries and error handling](#paging-retries-and-error-handling)). Empty or `0` keeps the defaults of the client library. |
| Max. rows (empty or 0 for no limit which means also no pagination) | `FETCH_SIZE` | Java code (Integer) | `1000` | Page size: the number of rows requested per API call. Despite the label, empty or `0` means 10000 rows per call, and paging still happens. It is **not** a limit for the whole result: the component always reads all rows of the report. The API accepts at most 250000 rows per call. For large reports a higher value (for example `10000` to `100000`) saves requests and quota. |
| Locale for Numbers (2-char-ISO code) | `NUMBERFORMAT_LOCALE` | Java code (String), see description | `"en"` | Locale to parse numeric values into non-String columns of the flat schema. The API returns numbers with `.` as decimal separator and without grouping, so keep `"en"`. Without leading `"` the text is taken as it is (`en` becomes `"en"`); a context variable therefore must be written as `"" + context.locale`. |
| Keep client for repeated processing | `KEEP_CLIENT` | Check box | **true** | Keeps the authenticated client open and reuses it when the same component runs again in the same job execution, for example in a `tFlowToIterate` loop. This saves one login per iteration. The client stays open until the job ends. Off: the client is created and closed in every run. A child job started with `tRunJob` is a new job execution and creates its own client. |

## Dimensions and metrics

- Use the **API names** of the GA4 Data API, not the names shown in the GA user interface. The list of standard names: <https://developers.google.com/analytics/devguides/reporting/data/v1/api-schema>. The [tGoogleAnalytics4Management](https://github.com/jlolling/talendcomp_tGoogleAnalytics4Management/blob/master/doc/tGoogleAnalytics4Management.md) component reads all names including the custom ones of your properties.
- Custom definitions have a prefix: `customEvent:<parameter>`, `customUser:<parameter>`, `customItem:<parameter>`.
- Spaces around the names are removed, so `"date, country"` is fine.
- **Calculated metrics** are written as `alias = expression`, for example:

  ```
  "activeUsers, sessions, sessions_per_user = sessions/activeUsers"
  ```

  The alias is the name of the metric in the result (in the normalized output it is the `METRIC_NAME`), and it can be used in the metric filter. The expression follows the rules of the Data API (the operators `+ - * /` and parentheses on metric names).
- The API limits a request to 9 dimensions and 10 metrics, and not every combination of dimensions and metrics is allowed. The API rejects invalid combinations with an error.

## Filters

Filters are written in the notation of the former Universal Analytics component and translated into GA4 filter expressions.

- A filter term has the form `<name> <operator> <value>`, for example `country == Germany`. Spaces around name, operator and value are removed.
- Several terms are combined with `,` (**OR**) or `;` (**AND**). Mixing `,` and `;` in one filter is not possible and fails with an error.
- Dimension filters and metric filters are combined by the API with AND.
- **All string comparisons ignore case.**
- Because `,` and `;` separate the terms, a value cannot contain these characters (also not a regular expression).

### Dimension filter operators

| Operator | Meaning |
|---|---|
| `==` | equals |
| `!=` | does not equal |
| `=@` | contains |
| `!@` | does not contain |
| `=^` | begins with |
| `=$` | ends with |
| `=~` | matches the regular expression |
| `!~` | does not match the regular expression |

The regular expression must match the **whole value** (GA4 `FULL_REGEXP`). Universal Analytics matched parts of the value. To find a part, write `.*part.*`.

### Metric filter operators

| Operator | Meaning |
|---|---|
| `==` | equals |
| `!=` or `<>` | does not equal |
| `>` | greater than |
| `>=` | greater than or equal |
| `<` | less than |
| `<=` | less than or equal |

The value must be a number with `.` as decimal separator.

### Examples

```
Dimension Filters: "city == Berlin, city == Paris"               // Berlin OR Paris
Dimension Filters: "country =@ fran; city != (not set)"          // AND
Dimension Filters: "pagePath =~ /shop/.*"
Metric Filters:    "sessions > 10; sessions_per_user >= 1.5"     // AND, with an alias
```

## Sorting

- **Sort By** takes a comma separated list of **dimension** names, for example `"date,-country"`.
- A `-` in front of a name sorts descending.
- Only dimensions can be sorted. A metric name is sent as dimension sort and rejected by the API.
- Without sorting the order of the rows is defined by Google.

## Flat output and its schema

The flat flow delivers one record per report row. The values are mapped **by position**, not by name:

1. first all dimensions in the order of the setting *Dimensions*,
2. then all metrics in the order of the setting *Metrics*.

The column names in the schema can differ from the API names. They must follow the Java naming rules, so write `shop_id` instead of `customEvent:shop_id`.

| Talend type | Conversion |
|---|---|
| String | value as delivered by the API |
| Double, Float, Long, Integer, Short, BigDecimal | parsed with the number locale (or with the pattern of the column, if one is set). Use Double for metrics with decimals: an Integer column cuts off the decimals. |
| Date | **needs a date pattern in the column**: `"yyyyMMdd"` for `date`, `"yyyyMMddHH"` for `dateHour`, `"yyyyMMddHHmm"` for `dateHourMinute` |
| Boolean | `true/false`, `1/0`, `yes/no` and some more |

- If the schema has **more** columns than the report delivers, the remaining columns stay `null` and a warning is printed once.
- If the schema has **fewer** columns, the additional values are ignored.
- During the flow, `ROW_NUM` contains the number of the current row (starting with 1).

Result of the quick start:

![Flat output](tGoogleAnalytics4Input_plain_output.png)

## Normalized output

The normalized output is made for jobs in which the dimensions and metrics are configured at runtime (for example read from a table). A flat schema cannot be defined in advance for such reports. The normalized flows have fixed schemas and can be stored in the same tables for every report.

**Schema Dimensions** (flow *Dimensions*, connector `DIMENSION_VALUES`)

| Column | Type | Description |
|---|---|---|
| `ROW_NUM` | Integer | Number of the report row (starting with 1). Links the dimension values and metric values of one row. |
| `DIMENSION_NAME` | String | API name of the dimension |
| `DIMENSION_VALUE` | String | Value of the dimension |

**Schema Metrics** (flow *Metrics*, connector `METRIC_VALUES`)

| Column | Type | Description |
|---|---|---|
| `ROW_NUM` | Integer | Number of the report row (starting with 1) |
| `METRIC_NAME` | String | API name of the metric, or the alias of a calculated metric |
| `METRIC_VALUE` | Double | Value of the metric |

- For every report row the component creates one dimension record per dimension and one metric record per metric. 7 rows with 1 dimension and 2 metrics give 7 dimension records and 14 metric records.
- Both flows are filled in the same loop. If a row has fewer dimensions than metrics, the dimension flow gets no record in the remaining loop steps (and the other way around).
- With **Exclude date dimension and provide value as return value** the dimension `date` is not delivered in the dimension flow. Instead `CURRENT_DATE` (java.util.Date) contains the date of the current row. Use it in the following components with `(java.util.Date) globalMap.get("tGoogleAnalytics4Input_1_CURRENT_DATE")`. This keeps the date as real date column in your target tables. Without this option `CURRENT_DATE` contains the end date of the report.

![Job design with normalized output](tGoogleAnalytics4Input_job_design_normalized_output.png)

Result for the same report as in the quick start:

![Normalized output](tGoogleAnalytics4Input_normalized_output.png)

## Paging, retries and error handling

**Paging.** The first request returns the first page (*Max. rows*) and the total number of rows of the report. When the rows of a page are delivered, the component requests the next page with the next offset, until all rows are read. Empty rows are kept (`keepEmptyRows`).

**Retries.** If a request fails:

| Error | Behaviour |
|---|---|
| retryable error (for example quota exceeded, service unavailable) | wait and retry: 1 s, 2 s, 4 s, 8 s ... |
| `DEADLINE_EXCEEDED` (timeout) | retried as well (Google marks it as not retryable, but it usually works), first wait 5 s |
| not retryable (for example invalid argument, permission denied) | fails at once |

After *Max attempts in case of errors* failed attempts the last error is thrown.

**Errors.** In every case `ERROR_MESSAGE` contains the message and `ERROR_CODE` the HTTP status code of the last API error (for example `400` invalid request, `403` no access, `429` quota exceeded). With *Die on Error* off the component stops reading and the job continues; check `ERROR_CODE` in a *Run if* trigger.

**Quotas.** GA4 limits the number of requests and the "tokens" per property per hour and per day: <https://developers.google.com/analytics/devguides/reporting/data/v1/quotas>. Many small reports, a small page size and many parallel jobs use up the quota faster.

## Return values

| Return value | Type | Availability | Description |
|---|---|---|---|
| `NB_LINE` | Integer | after | Number of delivered rows (flat output only) |
| `NB_LINE_DIMENSIONS` | Integer | after | Number of delivered dimension records (normalized output only) |
| `NB_LINE_METRICS` | Integer | after | Number of delivered metric records (normalized output only) |
| `TOTAL_AFFECTED_ROWS` | Integer | after | Total number of rows of the report as reported by the API |
| `ROW_NUM` | Integer | flow | Number of the current row (flat output only) |
| `CURRENT_DATE` | Date | flow | Normalized output only: date of the current row (with *Exclude date dimension*), otherwise the end date |
| `ERROR_CODE` | Integer | after | HTTP status code of the last API error, `0` if none |
| `ERROR_MESSAGE` | String | after | Last error message |

## Logging

The component logs with Log4j 2 (logger names `de.jlo.talendcomp.google.analytics.ga4...`):

- **INFO:** retries with wait time, closing the client
- **WARN:** every failed request with the error message
- **ERROR:** the final failure after all retries
- **DEBUG:** every dimension, metric and filter term as sent to the API (helpful when a filter does not work as expected)

## Scenarios

### Scenario 1: Flat output

A report with fixed dimensions and metrics, the result goes into a table with matching columns. See [Quick start](#quick-start).

### Scenario 2: Normalized output

The same report delivered as dimension and metric values. See [Normalized output](#normalized-output). In a real job the two flows go into two tables with the columns of the normalized schemas plus a report ID and the date.

### Scenario 3: Metadata-driven reporting

This scenario runs many reports that are defined in database tables, without one job per report.

1. **Metadata.** A job with [tGoogleAnalytics4Management](https://github.com/jlolling/talendcomp_tGoogleAnalytics4Management/blob/master/doc/tGoogleAnalytics4Management.md) stores accounts, properties, dimensions and metrics in tables.

   ![Store the GA4 metadata](tGoogleAnalytics4Input_metadata_job.png)

2. **Report tables and views.** From the report definitions (dimensions, metrics, filters per report) and the metadata a job generates the `create table` and `create view` statements for the final report tables.

   ![Generate report tables and views](create_tables_and_views_job.png)

3. **Main job.** It reads the report definitions, finds the reports that have to run and starts a worker job for each of them, several in parallel.

   ![Main job](tGoogleAnalytics4Input_real_job_design_normalized_main.png)

4. **Worker job.** It runs one report with tGoogleAnalytics4Input in normalized mode and stores the dimension and metric values. *Exclude date dimension* provides the date of each row. Placeholders in the filters are replaced by values from a select before, and the execution status is written into a table.

   ![Worker job with normalized output](tGoogleAnalytics4Input_real_job_design_normalized.png)

5. **Final tables.** A job transfers the collected data for every report and date into the final report tables, here with [tMysqlTableTransfer](https://github.com/jlolling/talendcomp_tDBTableTransfer/blob/master/doc/tMysqlTableTransfer.md).

   ![Transfer data into the final report tables](transfer_data_final_report_tables.png)

## Migrating from tGoogleAnalyticsInput (Universal Analytics)

Universal Analytics stopped processing data on 2023-07-01. The settings of this component are kept close to the former component:

- Authentication only with a JSON key file. Switching between a service account and a user account is done by replacing the file.
- A **GA4 property ID** replaces the profile or view ID.
- Dimensions and metrics have new names without the `ga:` prefix (for example `ga:users` becomes `activeUsers`).
- The filter notation is the same, with these differences: spaces are allowed, regular expressions must match the whole value, and operators are case-insensitive.
- Sampling information and segments are not available.

## Known limitations

- Sorting is only possible by dimensions.
- Filter values cannot contain `,` or `;`, and a filter cannot mix AND and OR.
- Only one date range per request.
- The Data API is used in version `v1beta`.

## Troubleshooting

| Symptom | Cause and solution |
|---|---|
| `Json credential file: ... cannot be read!` | Path wrong or file not readable for the job's user. |
| `PERMISSION_DENIED`, `ERROR_CODE` 403 | The service account is not added to the property, or the Data API is not enabled in its Cloud project. |
| `propertyId is missing or not long enough` | Property ID empty, or a measurement ID (`G-...`) was used. |
| `Unparseable date` at start | Start or end date not in the form `yyyy-MM-dd` (for example `"yesterday"`). |
| `INVALID_ARGUMENT` about a dimension or metric | Wrong API name, an incompatible combination, or a metric in *Sort By*. |
| `DimensionFilter cannot have AND(;) and OR(,) operators together` | Use either `,` or `;` in one filter. |
| `Unknown or missing operator in dimension filter` | A term without a valid operator, often because the value contains `,` or `;`. |
| `Convert field: ... failed` | Schema type does not fit the value, or a Date column without pattern. |
| Warning *the schema contains more columns than the ga result provides* | The schema has more columns than dimensions plus metrics. |
| `DEADLINE_EXCEEDED` in the log | A request took longer than *Timeout in s*. The component retries it. If it fails repeatedly, increase the timeout or reduce *Max. rows*. |
| `RESOURCE_EXHAUSTED`, `ERROR_CODE` 429 | Quota of the property used up. Reduce the number of requests (bigger *Max. rows*, fewer parallel jobs) or wait for the next hour or day. |
