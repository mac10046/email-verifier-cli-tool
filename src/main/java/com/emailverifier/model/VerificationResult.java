package com.emailverifier.model;

/** Aggregated result of all checks for one email address. */
public class VerificationResult {

    private final String email;
    private CheckStatus syntax = CheckStatus.SKIPPED;
    private CheckStatus mx = CheckStatus.SKIPPED;
    private CheckStatus smtp = CheckStatus.SKIPPED;
    private String detail = "";

    public VerificationResult(String email) {
        this.email = email;
    }

    public String getEmail() {
        return email;
    }

    public CheckStatus getSyntax() {
        return syntax;
    }

    public void setSyntax(CheckStatus syntax) {
        this.syntax = syntax;
    }

    public CheckStatus getMx() {
        return mx;
    }

    public void setMx(CheckStatus mx) {
        this.mx = mx;
    }

    public CheckStatus getSmtp() {
        return smtp;
    }

    public void setSmtp(CheckStatus smtp) {
        this.smtp = smtp;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail == null ? "" : detail;
    }

    /**
     * INVALID if any check failed; VALID if syntax and MX passed and SMTP either
     * passed or was not run; UNKNOWN otherwise (e.g. DNS timeout, greylisting).
     */
    public CheckStatus getVerdict() {
        if (syntax == CheckStatus.INVALID || mx == CheckStatus.INVALID || smtp == CheckStatus.INVALID) {
            return CheckStatus.INVALID;
        }
        if (syntax == CheckStatus.VALID && mx == CheckStatus.VALID
                && (smtp == CheckStatus.VALID || smtp == CheckStatus.SKIPPED)) {
            return CheckStatus.VALID;
        }
        return CheckStatus.UNKNOWN;
    }
}
