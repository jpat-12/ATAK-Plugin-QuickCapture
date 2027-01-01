package com.atakmap.android.plugintemplate.util;

import java.net.URI;

/** Shortens values before they reach a log so tokens and query strings never do. */
public final class LogRedact {

    private LogRedact() {}

    /**
     * {@code scheme://host/path} with the query, fragment and any user info removed, or just the
     * length for text that is not a URL with a host (a bare item ID, free text, etc.).
     */
    public static String url(String value) {
        if (value == null) return "null";
        try {
            URI uri = new URI(value.trim());
            if (uri.getScheme() != null && uri.getHost() != null) {
                String path = uri.getRawPath() == null ? "" : uri.getRawPath();
                boolean hadMore = uri.getRawQuery() != null || uri.getRawFragment() != null
                        || uri.getRawUserInfo() != null;
                return uri.getScheme() + "://" + uri.getHost()
                        + (uri.getPort() >= 0 ? ":" + uri.getPort() : "")
                        + path + (hadMore ? " [query redacted]" : "");
            }
        } catch (Exception ignored) {
            // fall through
        }
        return "<" + value.length() + " chars>";
    }
}
