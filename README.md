# email-verifier

A dependency-free Java CLI tool that checks and validates email addresses using three methods:

1. **Regex (syntax) check** — a practical RFC 5322-style pattern: local-part rules, domain label rules, TLD of at least two letters, plus RFC length limits (254 chars total, 64 for the local part).
2. **DNS MX record check** — looks up the domain's MX records via DNS (pure JDK, using JNDI). If the domain has no MX record but resolves to an A record, it is still accepted, as RFC 5321 allows delivery to the A record host.
3. **SMTP mailbox probe** (opt-in via `--smtp`) — connects to the domain's mail server on port 25 and issues `MAIL FROM` / `RCPT TO` to ask whether the mailbox exists. **No email is ever sent** — the session is closed with `QUIT` before any message data.

The checks short-circuit: if the syntax is invalid, DNS and SMTP are skipped; if no mail server is found, SMTP is skipped.

Batches are processed **multithreaded** — 10 emails in parallel by default, configurable with `--batch-size`. No database; input comes from an argument or a text file, results go to the console.

## Requirements

- **JDK 17 or newer** — check with `java -version`. Download from [Adoptium](https://adoptium.net/) if needed.
- **Apache Maven 3.8+** — check with `mvn -version`. Install:
  - **Windows:** `winget install Apache.Maven` (or download from [maven.apache.org](https://maven.apache.org/download.cgi) and add `bin` to `PATH`)
  - **macOS:** `brew install maven`
  - **Debian/Ubuntu:** `sudo apt install maven`

## Installation

```bash
git clone <this-repo>   # or copy the project folder
cd email-verifier
mvn package
```

This produces `target/email-verifier.jar`. No runtime dependencies — only the JDK is needed to run it.

## Usage

Verify a single email:

```bash
java -jar target/email-verifier.jar user@example.com
```

Verify a list (one email per line; `#` comments and blank lines are ignored):

```bash
java -jar target/email-verifier.jar -f emails.txt
```

A sample file is included: `sample-emails.txt`.

### Options

| Option | Description | Default |
|---|---|---|
| `-f, --file <path>` | Input file with one email per line | — |
| `-b, --batch-size <n>` | Number of emails verified in parallel (thread pool size) | `10` |
| `-v, --verbose` | Show live per-check output while running | off |
| `--smtp` | Also probe the mail server for the mailbox (needs outbound port 25) | off |
| `-t, --timeout <ms>` | DNS / SMTP timeout in milliseconds | `5000` |
| `-h, --help` | Show usage | — |

### Output modes

- **Default (no `-v`):** a single self-updating `Processing 7/10 ...` line is shown while running, then only the final results table is printed.
- **Verbose (`-v`):** every check logs a line as it completes (across all threads), followed by the same results table.

### Examples

```bash
# Batch of 10 (default), quiet mode — progress line, then results only
java -jar target/email-verifier.jar -f sample-emails.txt

# 25 parallel workers, live console output
java -jar target/email-verifier.jar -f emails.txt -b 25 -v

# Full three-way check including SMTP mailbox probe, 3-second timeouts
java -jar target/email-verifier.jar user@example.com --smtp -t 3000
```

Sample output (quiet mode):

```
EMAIL                                          SYNTAX   MX       SMTP     VERDICT
support@google.com                             VALID    VALID    SKIPPED  VALID
bad@@syntax..com                               INVALID  SKIPPED  SKIPPED  INVALID
someone@this-domain-does-not-exist-xyz123.com  VALID    INVALID  SKIPPED  INVALID

Summary: 1 valid, 2 invalid, 0 unknown (elapsed 0.4s)
```

### Result statuses

| Status | Meaning |
|---|---|
| `VALID` | The check passed |
| `INVALID` | The check definitively failed |
| `UNKNOWN` | The check ran but was inconclusive (DNS timeout, blocked port, greylisting) |
| `SKIPPED` | The check did not run (disabled, or an earlier check already failed) |

The overall **VERDICT** is `INVALID` if any check failed, `VALID` if syntax and MX passed (and SMTP passed or wasn't run), otherwise `UNKNOWN`.

### Exit codes

| Code | Meaning |
|---|---|
| `0` | No invalid addresses found |
| `1` | At least one address is invalid |
| `2` | Usage or input-file error |

## Notes on the SMTP check

- Outbound **port 25 is blocked** by most ISPs, home routers, and cloud providers (AWS, Azure, GCP). On such networks the SMTP check reports `UNKNOWN` — that is why it is off by default.
- Some mail servers are **catch-all** (they accept every recipient), so `VALID` from SMTP means "not rejected", not a guarantee the mailbox exists.
- Some servers **greylist** or rate-limit verification attempts; those show as `UNKNOWN`. Keep batches small and don't hammer the same domain repeatedly.
- Only use the SMTP probe against addresses you have a legitimate reason to verify (e.g. cleaning your own subscriber list).

## Support & Contributions

Thank you for using email-verifier! ❤️

This tool is built and maintained with care, and every bit of support means the world. Whether you contribute code, report a bug, improve the docs, or simply share the project with others — you are helping make it better for everyone, and your time and effort are deeply appreciated.

If this tool saved you some time and you'd like to say thanks, you can buy me a coffee:

[![Buy Me A Coffee](https://img.shields.io/badge/Buy%20Me%20A%20Coffee-support-yellow?logo=buymeacoffee)](https://www.buymeacoffee.com/abdeali.c)

☕ **[buymeacoffee.com/abdeali.c](https://www.buymeacoffee.com/abdeali.c)**

Every coffee fuels future improvements — thank you for your generosity! 🙏
