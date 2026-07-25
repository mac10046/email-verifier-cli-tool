package com.emailverifier;

import com.emailverifier.check.MxCheck;
import com.emailverifier.check.RegexCheck;
import com.emailverifier.check.SmtpCheck;
import com.emailverifier.model.CheckStatus;
import com.emailverifier.model.VerificationResult;

/**
 * Runs the verification pipeline for one email address:
 * regex -> DNS MX -> optional SMTP probe, short-circuiting on failure.
 */
public class Verifier {

    private final boolean smtpEnabled;
    private final int timeoutMs;
    private final ConsoleReporter reporter;

    public Verifier(boolean smtpEnabled, int timeoutMs, ConsoleReporter reporter) {
        this.smtpEnabled = smtpEnabled;
        this.timeoutMs = timeoutMs;
        this.reporter = reporter;
    }

    public VerificationResult verify(String email) {
        VerificationResult result = new VerificationResult(email);

        // 1. Syntax
        boolean syntaxOk = RegexCheck.isValid(email);
        result.setSyntax(syntaxOk ? CheckStatus.VALID : CheckStatus.INVALID);
        reporter.logCheck(email, "regex", result.getSyntax(), syntaxOk ? "" : "does not match email syntax");
        if (!syntaxOk) {
            result.setDetail("invalid syntax");
            return result;
        }

        // 2. DNS MX
        String domain = RegexCheck.domainOf(email);
        MxCheck.MxResult mx = MxCheck.lookup(domain, timeoutMs);
        switch (mx.status()) {
            case FOUND, A_FALLBACK -> result.setMx(CheckStatus.VALID);
            case NOT_FOUND -> result.setMx(CheckStatus.INVALID);
            case ERROR -> result.setMx(CheckStatus.UNKNOWN);
        }
        result.setDetail(mx.message());
        reporter.logCheck(email, "mx", result.getMx(), mx.message());
        if (result.getMx() != CheckStatus.VALID) {
            return result;
        }

        // 3. SMTP probe (opt-in)
        if (smtpEnabled) {
            SmtpCheck.SmtpResult smtp = SmtpCheck.probe(email, mx.hosts(), timeoutMs);
            result.setSmtp(smtp.status());
            result.setDetail(smtp.message());
            reporter.logCheck(email, "smtp", smtp.status(), smtp.message());
        }
        return result;
    }
}
