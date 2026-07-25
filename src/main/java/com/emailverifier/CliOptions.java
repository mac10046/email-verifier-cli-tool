package com.emailverifier;

import java.util.ArrayList;
import java.util.List;

/** Parsed command-line options. */
public class CliOptions {

    public static final int DEFAULT_BATCH_SIZE = 10;
    public static final int DEFAULT_TIMEOUT_MS = 5000;

    public String email;
    public String file;
    public int batchSize = DEFAULT_BATCH_SIZE;
    public int timeoutMs = DEFAULT_TIMEOUT_MS;
    public boolean verbose;
    public boolean smtp;
    public boolean help;

    /** @throws IllegalArgumentException on invalid arguments */
    public static CliOptions parse(String[] args) {
        CliOptions opts = new CliOptions();
        List<String> positional = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "-h", "--help" -> opts.help = true;
                case "-v", "--verbose" -> opts.verbose = true;
                case "--smtp" -> opts.smtp = true;
                case "-f", "--file" -> opts.file = valueOf(args, ++i, arg);
                case "-b", "--batch-size" -> opts.batchSize = intValueOf(args, ++i, arg);
                case "-t", "--timeout" -> opts.timeoutMs = intValueOf(args, ++i, arg);
                default -> {
                    if (arg.startsWith("-")) {
                        throw new IllegalArgumentException("unknown option: " + arg);
                    }
                    positional.add(arg);
                }
            }
        }
        if (opts.help) {
            return opts;
        }
        if (positional.size() > 1) {
            throw new IllegalArgumentException("only one email argument is allowed (got "
                    + positional.size() + "); use --file for a list");
        }
        if (!positional.isEmpty()) {
            opts.email = positional.get(0);
        }
        if (opts.email == null && opts.file == null) {
            throw new IllegalArgumentException("provide an email address or --file <path>");
        }
        if (opts.email != null && opts.file != null) {
            throw new IllegalArgumentException("provide either an email address or --file, not both");
        }
        if (opts.batchSize < 1) {
            throw new IllegalArgumentException("--batch-size must be at least 1");
        }
        if (opts.timeoutMs < 1) {
            throw new IllegalArgumentException("--timeout must be a positive number of milliseconds");
        }
        return opts;
    }

    private static String valueOf(String[] args, int index, String option) {
        if (index >= args.length) {
            throw new IllegalArgumentException("missing value for " + option);
        }
        return args[index];
    }

    private static int intValueOf(String[] args, int index, String option) {
        String value = valueOf(args, index, option);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("value for " + option + " must be a number, got: " + value);
        }
    }
}
