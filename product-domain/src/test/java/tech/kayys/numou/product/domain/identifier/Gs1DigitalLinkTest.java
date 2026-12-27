package tech.kayys.numou.product.domain.identifier;

import org.junit.jupiter.api.Test;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

class Gs1DigitalLinkTest {
    private static final URI RESOLVER = URI.create("https://id.gs1.org");

    @Test
    void createsAndParsesGtinPrimaryKeyLink() {
        Gs1DigitalLink created = Gs1DigitalLink.create(RESOLVER, "4006381333931");

        assertEquals("https://id.gs1.org/01/4006381333931", created.uri().toString());
        Gs1DigitalLink parsed = Gs1DigitalLink.parse(RESOLVER, created.uri());
        assertEquals("4006381333931", parsed.gtin().normalizedValue());
    }

    @Test
    void preservesLeadingZeroesInGtin14() {
        Gs1DigitalLink link = Gs1DigitalLink.create(RESOLVER, "04006381333931");
        assertEquals("04006381333931", link.gtin().normalizedValue());
        assertTrue(link.uri().toString().endsWith("/01/04006381333931"));
    }

    @Test
    void rejectsInvalidGtinAndUntrustedResolver() {
        assertThrows(IllegalArgumentException.class,
                () -> Gs1DigitalLink.create(RESOLVER, "4006381333932"));
        assertThrows(IllegalArgumentException.class,
                () -> Gs1DigitalLink.parse(RESOLVER, URI.create("https://evil.example/01/4006381333931")));
        assertThrows(IllegalArgumentException.class,
                () -> Gs1DigitalLink.create(URI.create("http://id.gs1.org"), "4006381333931"));
    }

    @Test
    void rejectsUnsupportedQualifierAndQueryPaths() {
        assertThrows(IllegalArgumentException.class,
                () -> Gs1DigitalLink.parse(RESOLVER,
                        URI.create("https://id.gs1.org/01/4006381333931/10/LOT-1")));
        assertThrows(IllegalArgumentException.class,
                () -> Gs1DigitalLink.parse(RESOLVER,
                        URI.create("https://id.gs1.org/01/4006381333931?foo=bar")));
    }
}
