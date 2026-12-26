package com.alezenonos.nestbaby.reports

import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.BeforeEachCallback
import org.junit.jupiter.api.extension.ExtensionContext

/** Collects what the code under test tells the crash reports, by message; an exception may be copied on its way. */
class ToldFailures :
    BeforeEachCallback,
    AfterEachCallback {
    val messages = mutableListOf<String?>()

    override fun beforeEach(context: ExtensionContext) {
        HandledFailures.listener = { messages += it.message }
    }

    override fun afterEach(context: ExtensionContext) {
        HandledFailures.listener = null
    }
}
