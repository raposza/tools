// Copyright (c) 2026 bentzn
// SPDX-License-Identifier: Apache-2.0
package com.raposza.sandbox.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lines from his run of 2026-11-17, as the two vendors wrote them.
 *
 * Author Claude/bentzn
 */
class LogTraceTest {

    private static final String STR_INFO =
            "2026-11-17 16:09:31,949 [canton-env-ec-86] INFO  o.l.s.s.a.a.c.BftScanConnection"
            + ":validator=sv-validator_backend - Detected an error.";

    private static final String STR_THROWN =
            "org.lfdecentralizedtrust.splice.environment.BaseAppConnection"
            + "$UnexpectedHttpJsonResponse: Unexpected Http Json Response (status 404 Not Found)";

    private static final String STR_AT =
            "\tat org.lfdecentralizedtrust.splice.environment.BaseAppConnection"
            + ".handleFailure$1(AppConnection.scala:89)";

    private static final String STR_NEXT =
            "2026-11-17 16:09:31,950 [canton-env-ec-298] INFO  o.l.s.v.ValidatorApp"
            + ":validator=sv-validator_backend - The operation 'Get resolving domain migration"
            + " id from scan' has failed with an exception. Retrying after 8 failures.";

    private static final String STR_WARN =
            "2026-11-17 16:10:08,851 [canton-env-ec-96] WARN  o.l.s.v.ValidatorApp"
            + ":validator=alice-validator_backend - The operation 'request onboarding' failed"
            + " with a non-retryable HTTP error, not retrying: HttpCommandException";


    /** THE MESSAGE AND WHAT THE SYSTEM DOES AFTER, and nothing between them. */
    @Test
    void aTraceUnderAnInfoEntryIsDropped() {
        LogTrace trace = new LogTrace();

        assertTrue(trace.flagShow(STR_INFO));
        assertFalse(trace.flagShow(STR_THROWN));
        assertFalse(trace.flagShow(STR_AT));
        assertFalse(trace.flagShow("\tat java.base/java.lang.Thread.run(Thread.java:1474)"));
        assertFalse(trace.flagShow("Caused by: java.net.ConnectException: refused"));
        assertFalse(trace.flagShow("\t... 14 more"));
        assertTrue(trace.flagShow(STR_NEXT));
    }


    /** AT WARN AND ERROR THE TRACE IS THE FINDING and it stays. */
    @Test
    void aTraceUnderAWarnOrAnErrorIsKept() {
        LogTrace trace = new LogTrace();

        assertTrue(trace.flagShow(STR_WARN));
        assertTrue(trace.flagShow(STR_THROWN));
        assertTrue(trace.flagShow(STR_AT));

        LogTrace traceError = new LogTrace();
        assertTrue(traceError.flagShow(
                "2026-11-17 16:10:08,854 [canton-env-ec-336] ERROR o.l.s.v.ValidatorApp"
                + ":validator=alice-validator_backend - app initialization: Initialization"
                + " failed"));
        assertTrue(traceError.flagShow(STR_AT));
    }


    /**
     * WHAT IS NOT A TRACE IS NOT TOUCHED. A start prints its whole resolved
     * configuration under one INFO line, and every line of it is a line
     * somebody reads.
     */
    @Test
    void aContinuationThatIsNotATraceIsKept() {
        LogTrace trace = new LogTrace();

        assertTrue(trace.flagShow(STR_INFO));
        assertTrue(trace.flagShow("participants {"));
        assertTrue(trace.flagShow("    alice {"));
        assertTrue(trace.flagShow("        admin-api {"));
        assertTrue(trace.flagShow("            port=\"30031\""));
        assertTrue(trace.flagShow("}"));
    }


    /** OUR OWN LINES CARRY NO LEVEL, and nothing of ours is ever dropped. */
    @Test
    void theWindowsOwnLinesPassThrough() {
        LogTrace trace = new LogTrace();

        assertNull(LogTrace.strLevelOf("17:56:41  LocalNetND up in 76 seconds"));
        assertTrue(trace.flagShow("17:56:41  LocalNetND up in 76 seconds"));
        assertTrue(trace.flagShow("connecting to app-user at 127.0.0.1:30020"));
        assertEquals("INFO", LogTrace.strLevelOf(STR_INFO));
        assertEquals("WARN", LogTrace.strLevelOf(STR_WARN));
    }

}
