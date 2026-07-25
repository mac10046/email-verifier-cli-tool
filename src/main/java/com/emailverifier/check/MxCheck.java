package com.emailverifier.check;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Hashtable;
import java.util.List;

import javax.naming.NameNotFoundException;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.InitialDirContext;

/**
 * DNS lookup of MX records for a domain via JNDI (pure JDK, no libraries).
 * If the domain has no MX record but has an A record, it is still accepted:
 * RFC 5321 allows delivery to the A record host as a fallback.
 */
public final class MxCheck {

    /** Result of an MX lookup: hosts sorted by preference (best first). */
    public record MxResult(Status status, List<String> hosts, String message) {
        public enum Status { FOUND, A_FALLBACK, NOT_FOUND, ERROR }
    }

    private MxCheck() {
    }

    public static MxResult lookup(String domain, int timeoutMs) {
        try {
            List<String> hosts = queryMx(domain, timeoutMs);
            if (!hosts.isEmpty()) {
                return new MxResult(MxResult.Status.FOUND, hosts, "MX: " + String.join(", ", hosts));
            }
            // No MX records — RFC 5321 fallback to the domain's A record
            if (hasARecord(domain, timeoutMs)) {
                return new MxResult(MxResult.Status.A_FALLBACK, List.of(domain),
                        "no MX record, but domain resolves (A record fallback)");
            }
            return new MxResult(MxResult.Status.NOT_FOUND, List.of(), "no MX or A record for domain");
        } catch (NameNotFoundException e) {
            return new MxResult(MxResult.Status.NOT_FOUND, List.of(), "domain does not exist");
        } catch (NamingException e) {
            return new MxResult(MxResult.Status.ERROR, List.of(), "DNS lookup failed: " + rootMessage(e));
        }
    }

    private static List<String> queryMx(String domain, int timeoutMs) throws NamingException {
        InitialDirContext ctx = new InitialDirContext(dnsEnv(timeoutMs));
        try {
            Attributes attrs = ctx.getAttributes(domain, new String[] {"MX"});
            Attribute mx = attrs.get("MX");
            if (mx == null) {
                return List.of();
            }
            // Each value looks like "10 mail.example.com." — sort by the preference number
            record Entry(int pref, String host) {}
            List<Entry> entries = new ArrayList<>();
            for (int i = 0; i < mx.size(); i++) {
                String[] parts = mx.get(i).toString().trim().split("\\s+");
                if (parts.length < 2) {
                    continue;
                }
                String host = parts[1].endsWith(".") ? parts[1].substring(0, parts[1].length() - 1) : parts[1];
                int pref;
                try {
                    pref = Integer.parseInt(parts[0]);
                } catch (NumberFormatException e) {
                    pref = Integer.MAX_VALUE;
                }
                entries.add(new Entry(pref, host));
            }
            return entries.stream()
                    .sorted(Comparator.comparingInt(Entry::pref))
                    .map(Entry::host)
                    .toList();
        } finally {
            ctx.close();
        }
    }

    private static boolean hasARecord(String domain, int timeoutMs) {
        try {
            InitialDirContext ctx = new InitialDirContext(dnsEnv(timeoutMs));
            try {
                Attributes attrs = ctx.getAttributes(domain, new String[] {"A"});
                Attribute a = attrs.get("A");
                return a != null && a.size() > 0;
            } finally {
                ctx.close();
            }
        } catch (NamingException e) {
            return false;
        }
    }

    private static Hashtable<String, String> dnsEnv(int timeoutMs) {
        Hashtable<String, String> env = new Hashtable<>();
        env.put("java.naming.factory.initial", "com.sun.jndi.dns.DnsContextFactory");
        env.put("com.sun.jndi.dns.timeout.initial", String.valueOf(timeoutMs));
        env.put("com.sun.jndi.dns.timeout.retries", "1");
        return env;
    }

    private static String rootMessage(Throwable t) {
        while (t.getCause() != null) {
            t = t.getCause();
        }
        String msg = t.getMessage();
        return msg == null ? t.getClass().getSimpleName() : msg;
    }
}
