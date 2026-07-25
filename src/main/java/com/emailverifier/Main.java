package com.emailverifier;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.emailverifier.model.CheckStatus;
import com.emailverifier.model.VerificationResult;

public class Main {

    public static void main(String[] args) {
        CliOptions opts;
        try {
            opts = CliOptions.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            System.err.println();
            printUsage();
            System.exit(2);
            return;
        }
        if (opts.help) {
            printUsage();
            return;
        }

        List<String> emails;
        try {
            emails = loadEmails(opts);
        } catch (IOException e) {
            System.err.println("Error reading " + opts.file + ": " + e.getMessage());
            System.exit(2);
            return;
        }
        if (emails.isEmpty()) {
            System.err.println("No email addresses found in " + opts.file);
            System.exit(2);
            return;
        }

        ConsoleReporter reporter = new ConsoleReporter(opts.verbose, emails.size());
        Verifier verifier = new Verifier(opts.smtp, opts.timeoutMs, reporter);

        long start = System.currentTimeMillis();
        List<VerificationResult> results = verifyAll(emails, verifier, reporter, opts.batchSize);
        long elapsed = System.currentTimeMillis() - start;

        reporter.printResults(results, elapsed);

        boolean anyInvalid = results.stream().anyMatch(r -> r.getVerdict() == CheckStatus.INVALID);
        System.exit(anyInvalid ? 1 : 0);
    }

    private static List<String> loadEmails(CliOptions opts) throws IOException {
        if (opts.email != null) {
            return List.of(opts.email);
        }
        List<String> emails = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(opts.file))) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                emails.add(trimmed);
            }
        }
        return emails;
    }

    private static List<VerificationResult> verifyAll(List<String> emails, Verifier verifier,
            ConsoleReporter reporter, int batchSize) {
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(batchSize, emails.size()));
        try {
            List<Future<VerificationResult>> futures = new ArrayList<>(emails.size());
            for (String email : emails) {
                futures.add(pool.submit(() -> {
                    try {
                        return verifier.verify(email);
                    } finally {
                        reporter.emailDone(email);
                    }
                }));
            }
            List<VerificationResult> results = new ArrayList<>(emails.size());
            for (Future<VerificationResult> future : futures) {
                try {
                    results.add(future.get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("interrupted while verifying", e);
                } catch (ExecutionException e) {
                    throw new RuntimeException("verification failed: " + e.getCause(), e.getCause());
                }
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private static void printUsage() {
        System.out.println("""
                email-verifier - validate email addresses via regex, DNS MX lookup and SMTP probe

                Usage:
                  java -jar email-verifier.jar <email> [options]
                  java -jar email-verifier.jar -f <file> [options]

                Options:
                  -f, --file <path>        input file, one email per line ('#' comments and blank lines skipped)
                  -b, --batch-size <n>     number of parallel worker threads (default 10)
                  -v, --verbose            live per-check output; without it a same-line progress
                                           indicator is shown and only the final results are printed
                      --smtp               also probe the mail server for the mailbox (default off;
                                           needs outbound port 25, which many networks block)
                  -t, --timeout <ms>       DNS / SMTP timeout in milliseconds (default 5000)
                  -h, --help               show this help

                Exit codes: 0 all valid/unknown, 1 at least one invalid, 2 usage or input error
                """);
    }
}
