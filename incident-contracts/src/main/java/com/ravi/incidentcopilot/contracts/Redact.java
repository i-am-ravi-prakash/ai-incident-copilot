package com.ravi.incidentcopilot.contracts;

/** Best effort only. Providers must also filter sensitive records at source. */
public final class Redact {
    private Redact() {}
    public static String text(String value) {
        return value.replaceAll("(?i)bearer\\s+[^\\s,;]+", "Bearer [redacted]")
                .replaceAll("(?i)(password|(?:transaction|m)?pin\\b|secret|token|api[_-]?key|authorization|cookie)[\\\"'\\s:=]+[^,;\\n]+", "$1=[redacted]")
                .replaceAll("(?i)(gh[pousr]_|github_pat_|sk-)[a-zA-Z0-9_-]+", "[redacted]")
                .replaceAll("[\\w.+-]+@[\\w.-]+\\.[a-zA-Z]{2,}", "[email]")
                .replaceAll("\\b[0-9]{10,19}\\b", "[number]");
    }
}
