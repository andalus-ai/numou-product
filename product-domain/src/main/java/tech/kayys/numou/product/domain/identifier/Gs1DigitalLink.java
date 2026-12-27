package tech.kayys.numou.product.domain.identifier;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Objects;

/**
 * Minimal, validated GS1 Digital Link representation for a GTIN primary key.
 *
 * <p>This value object handles the canonical AI (01) product-identification
 * path only. It does not encode lot/serial qualifiers or claim full GS1
 * Digital Link URI syntax conformance.</p>
 */
public record Gs1DigitalLink(IdentifierValue gtin, URI uri) {
    private static final String PRIMARY_KEY_AI = "01";

    public Gs1DigitalLink {
        Objects.requireNonNull(gtin, "gtin cannot be null");
        Objects.requireNonNull(uri, "uri cannot be null");
        if (!isGtinScheme(gtin.scheme())) {
            throw new IllegalArgumentException("GS1 Digital Link primary key must be a GTIN");
        }
        URI normalized = normalizeResolver(uri);
        if (!normalized.equals(uri)) {
            throw new IllegalArgumentException("Digital Link URI must use a normalized HTTPS resolver URI");
        }
        String expectedPath = "/" + PRIMARY_KEY_AI + "/" + gtin.normalizedValue();
        if (!expectedPath.equals(uri.getRawPath()) || uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException("Digital Link URI path must contain only the GTIN primary key");
        }
    }

    public static Gs1DigitalLink create(URI resolverBase, String submittedGtin) {
        IdentifierValue value = IdentifierValue.of(IdentifierScheme.GTIN, submittedGtin);
        URI base = normalizeResolver(resolverBase);
        try {
            URI link = new URI(base.getScheme(), null, base.getHost(), base.getPort(),
                    base.getRawPath() + "/" + PRIMARY_KEY_AI + "/" + value.normalizedValue(),
                    null, null);
            return new Gs1DigitalLink(value, link);
        } catch (URISyntaxException failure) {
            throw new IllegalArgumentException("Unable to create GS1 Digital Link URI", failure);
        }
    }

    /**
     * Parses a primary-key-only Digital Link for the configured resolver.
     * Resolver matching is exact to prevent accepting arbitrary external URLs.
     */
    public static Gs1DigitalLink parse(URI resolverBase, URI candidate) {
        URI base = normalizeResolver(resolverBase);
        Objects.requireNonNull(candidate, "candidate cannot be null");
        if (!"https".equalsIgnoreCase(candidate.getScheme())
                || !sameAuthority(base, candidate)
                || candidate.getRawQuery() != null
                || candidate.getRawFragment() != null
                || candidate.getUserInfo() != null) {
            throw new IllegalArgumentException("Digital Link must use the configured HTTPS resolver");
        }
        String prefix = base.getRawPath();
        String path = candidate.getRawPath();
        if (!path.startsWith(prefix + "/")) {
            throw new IllegalArgumentException("Digital Link path is outside the configured resolver base");
        }
        String remainder = path.substring(prefix.length() + 1);
        String[] segments = remainder.split("/", -1);
        if (segments.length != 2 || !PRIMARY_KEY_AI.equals(segments[0])) {
            throw new IllegalArgumentException("Only the GS1 GTIN primary-key path /01/{gtin} is supported");
        }
        IdentifierValue value = IdentifierValue.of(IdentifierScheme.GTIN, segments[1]);
        return new Gs1DigitalLink(value, candidate);
    }

    private static URI normalizeResolver(URI resolver) {
        Objects.requireNonNull(resolver, "resolverBase cannot be null");
        if (!"https".equalsIgnoreCase(resolver.getScheme())
                || resolver.getHost() == null
                || resolver.getUserInfo() != null
                || resolver.getQuery() != null
                || resolver.getFragment() != null) {
            throw new IllegalArgumentException("Resolver base must be an absolute HTTPS URI without credentials, query, or fragment");
        }
        String path = resolver.getRawPath() == null ? "" : resolver.getRawPath();
        while (path.endsWith("/") && !path.isEmpty()) path = path.substring(0, path.length() - 1);
        try {
            return new URI("https", null, resolver.getHost().toLowerCase(Locale.ROOT),
                    resolver.getPort(), path, null, null);
        } catch (URISyntaxException failure) {
            throw new IllegalArgumentException("Invalid resolver base URI", failure);
        }
    }

    private static boolean sameAuthority(URI left, URI right) {
        return left.getHost().equalsIgnoreCase(right.getHost()) && left.getPort() == right.getPort();
    }

    private static boolean isGtinScheme(IdentifierScheme scheme) {
        return scheme == IdentifierScheme.GTIN || scheme == IdentifierScheme.GTIN_8
                || scheme == IdentifierScheme.GTIN_12 || scheme == IdentifierScheme.GTIN_13
                || scheme == IdentifierScheme.GTIN_14;
    }
}
