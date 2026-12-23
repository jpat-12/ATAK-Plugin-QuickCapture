package com.atakmap.android.plugintemplate.util;

import java.net.URI;
import java.util.Locale;

/**
 * Decides whether the saved ArcGIS token may be attached to a request.
 *
 * <p>Project definitions and QR codes can name any host, so the token is never attached just
 * because a project points somewhere. It is attached automatically only over https to ArcGIS
 * Online ({@code arcgis.com} and its subdomains). Any other https host needs the user's explicit
 * approval for that host. Plain http never gets the token.
 *
 * <p>Pure {@code java.*} so it can be unit-tested off-device.
 */
public final class TokenHostPolicy {

    public enum Decision {
        /** https to ArcGIS Online: attach the token. */
        ATTACH,
        /** https to another host: attach only if the user approves this host. */
        ASK,
        /** Not https, or not a usable URL: never attach the token. */
        NEVER
    }

    private TokenHostPolicy() {}

    public static Decision decide(String url) {
        URI uri = parse(url);
        if (uri == null || !"https".equalsIgnoreCase(uri.getScheme())) return Decision.NEVER;
        // Credentials in the URL ("https://www.arcgis.com@other.host/") are a classic way to
        // disguise the real host; refuse rather than reason about them.
        if (uri.getRawUserInfo() != null) return Decision.NEVER;
        String host = hostOf(url);
        if (host.isEmpty()) return Decision.NEVER;
        return isArcGisOnline(host) ? Decision.ATTACH : Decision.ASK;
    }

    /** Lower-cased host of {@code url}, or "" if it has none. */
    public static String hostOf(String url) {
        URI uri = parse(url);
        String host = uri == null ? null : uri.getHost();
        return host == null ? "" : host.toLowerCase(Locale.US);
    }

    static boolean isArcGisOnline(String host) {
        return host.equals("arcgis.com") || host.endsWith(".arcgis.com");
    }

    private static URI parse(String url) {
        if (url == null) return null;
        try {
            return new URI(url.trim());
        } catch (Exception e) {
            return null;
        }
    }
}
