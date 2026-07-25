package com.emailverifier.model;

/** Outcome of a single verification check. */
public enum CheckStatus {
    VALID,
    INVALID,
    /** The check ran but could not give a definitive answer (timeout, blocked port, greylisting...). */
    UNKNOWN,
    /** The check did not run (disabled, or an earlier check already failed). */
    SKIPPED
}
