package com.emailverifier.check;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.emailverifier.model.CheckStatus;

/**
 * SMTP mailbox probe: connects to the recipient's mail server on port 25 and
 * issues MAIL FROM / RCPT TO to ask whether the mailbox exists. No message is
 * ever sent — the session ends with QUIT before any DATA command.
 *
 * Interpretation of the RCPT TO reply:
 *   2xx            -> mailbox accepted (VALID)
 *   550/551/553    -> mailbox rejected (INVALID)
 *   other 5xx, 4xx -> greylisting / policy block, inconclusive (UNKNOWN)
 * Connection failures and timeouts are UNKNOWN because outbound port 25 is
 * commonly blocked by ISPs and cloud providers.
 */
public final class SmtpCheck {

    public record SmtpResult(CheckStatus status, String message) {}

    private static final int SMTP_PORT = 25;
    private static final String PROBE_SENDER = "verify@example.com";
    private static final String HELO_NAME = "verifier.local";

    private SmtpCheck() {
    }

    /** Tries each MX host in preference order until one gives a definitive answer. */
    public static SmtpResult probe(String email, List<String> mxHosts, int timeoutMs) {
        SmtpResult inconclusive = new SmtpResult(CheckStatus.UNKNOWN, "no MX hosts to try");
        for (String host : mxHosts) {
            try {
                SmtpResult result = probeHost(email, host, timeoutMs);
                if (result.status() != CheckStatus.UNKNOWN) {
                    return result;
                }
                inconclusive = result;
            } catch (IOException e) {
                String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                inconclusive = new SmtpResult(CheckStatus.UNKNOWN,
                        "could not reach mail server (" + host + ": " + reason + ")");
            }
        }
        return inconclusive;
    }

    private static SmtpResult probeHost(String email, String host, int timeoutMs) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, SMTP_PORT), timeoutMs);
            socket.setSoTimeout(timeoutMs);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.US_ASCII);

            int greeting = readReply(in);
            if (greeting != 220) {
                return new SmtpResult(CheckStatus.UNKNOWN, host + " greeted with " + greeting);
            }

            int ehlo = command(in, out, "EHLO " + HELO_NAME);
            if (ehlo != 250) {
                ehlo = command(in, out, "HELO " + HELO_NAME);
                if (ehlo != 250) {
                    quit(in, out);
                    return new SmtpResult(CheckStatus.UNKNOWN, host + " rejected HELO (" + ehlo + ")");
                }
            }

            int mailFrom = command(in, out, "MAIL FROM:<" + PROBE_SENDER + ">");
            if (mailFrom != 250) {
                quit(in, out);
                return new SmtpResult(CheckStatus.UNKNOWN, host + " rejected MAIL FROM (" + mailFrom + ")");
            }

            int rcpt = command(in, out, "RCPT TO:<" + email + ">");
            quit(in, out);

            if (rcpt >= 200 && rcpt < 300) {
                return new SmtpResult(CheckStatus.VALID, host + " accepted recipient (" + rcpt + ")");
            }
            if (rcpt == 550 || rcpt == 551 || rcpt == 553) {
                return new SmtpResult(CheckStatus.INVALID, host + " rejected recipient (" + rcpt + ")");
            }
            return new SmtpResult(CheckStatus.UNKNOWN, host + " inconclusive reply to RCPT TO (" + rcpt + ")");
        }
    }

    private static int command(BufferedReader in, PrintWriter out, String line) throws IOException {
        out.print(line + "\r\n");
        out.flush();
        return readReply(in);
    }

    /** Reads a (possibly multi-line) SMTP reply and returns its status code. */
    private static int readReply(BufferedReader in) throws IOException {
        String line;
        do {
            line = in.readLine();
            if (line == null) {
                throw new IOException("connection closed by server");
            }
        } while (line.length() >= 4 && line.charAt(3) == '-');
        if (line.length() < 3) {
            throw new IOException("malformed SMTP reply: " + line);
        }
        try {
            return Integer.parseInt(line.substring(0, 3));
        } catch (NumberFormatException e) {
            throw new IOException("malformed SMTP reply: " + line);
        }
    }

    private static void quit(BufferedReader in, PrintWriter out) {
        try {
            out.print("QUIT\r\n");
            out.flush();
        } catch (Exception ignored) {
            // best-effort goodbye; the socket is closed by try-with-resources anyway
        }
    }
}
