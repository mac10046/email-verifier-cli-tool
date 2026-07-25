package com.emailverifier;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import com.emailverifier.model.CheckStatus;
import com.emailverifier.model.VerificationResult;

/**
 * Console output in two modes:
 * - verbose: every check logs a line as it happens, plus the final table
 * - quiet (default): a single self-overwriting progress line while running,
 *   then only the results table
 */
public class ConsoleReporter {

    private final boolean verbose;
    private final int total;
    private final AtomicInteger completed = new AtomicInteger();

    public ConsoleReporter(boolean verbose, int total) {
        this.verbose = verbose;
        this.total = total;
    }

    /** Called from worker threads for each individual check. */
    public void logCheck(String email, String check, CheckStatus status, String message) {
        if (!verbose) {
            return;
        }
        String suffix = message == null || message.isEmpty() ? "" : " - " + message;
        synchronized (System.out) {
            System.out.printf("[%s] %s: %s%s%n", email, check, status, suffix);
        }
    }

    /** Called from worker threads when one email is fully processed. */
    public void emailDone(String email) {
        int done = completed.incrementAndGet();
        if (verbose) {
            return;
        }
        synchronized (System.out) {
            System.out.printf("\rProcessing %d/%d ...", done, total);
            System.out.flush();
        }
    }

    public void printResults(List<VerificationResult> results, long elapsedMs) {
        if (!verbose && total > 0) {
            // wipe the progress line before printing the table
            System.out.print("\r" + " ".repeat(40) + "\r");
        }

        int emailWidth = Math.max("EMAIL".length(),
                results.stream().mapToInt(r -> r.getEmail().length()).max().orElse(0));
        String rowFormat = "%-" + emailWidth + "s  %-8s %-8s %-8s %-8s%n";

        System.out.println();
        System.out.printf(rowFormat, "EMAIL", "SYNTAX", "MX", "SMTP", "VERDICT");
        int valid = 0;
        int invalid = 0;
        int unknown = 0;
        for (VerificationResult r : results) {
            System.out.printf(rowFormat, r.getEmail(), r.getSyntax(), r.getMx(), r.getSmtp(), r.getVerdict());
            switch (r.getVerdict()) {
                case VALID -> valid++;
                case INVALID -> invalid++;
                default -> unknown++;
            }
        }
        System.out.println();
        System.out.printf("Summary: %d valid, %d invalid, %d unknown (elapsed %.1fs)%n",
                valid, invalid, unknown, elapsedMs / 1000.0);
    }
}
