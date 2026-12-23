package com.alezenonos.nestbaby.reports

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Where reports go: the reports service's EU address. */
const val REPORTS_URL = "https://eu.i.posthog.com/i/v0/e/"

private const val WAIT_MILLIS = 15_000

/** Sends [report] to [url] and gives the answer's status, or null without a connection. */
suspend fun post(
    url: String,
    report: String,
    worker: CoroutineDispatcher = Dispatchers.IO,
): Int? =
    withContext(worker) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = WAIT_MILLIS
            connection.readTimeout = WAIT_MILLIS
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            // In place of the phone's own, which names its model and build.
            connection.setRequestProperty("User-Agent", "NestBaby")
            connection.outputStream.use { it.write(report.toByteArray()) }
            connection.responseCode
        } catch (_: IOException) {
            null
        } finally {
            connection.disconnect()
        }
    }
