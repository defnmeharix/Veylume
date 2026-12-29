package com.fraudgpt.backend.agent;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebAgentToolsTests {

    @Test
    void urlValidatorBlocksLocalPrivateAndTailscaleTargets() throws Exception {
        assertThrows(IllegalArgumentException.class,
                () -> SafePublicUrlValidator.validatePublicHttpsUrl("http://example.com"));
        assertThrows(IllegalArgumentException.class,
                () -> SafePublicUrlValidator.validatePublicHttpsUrl("https://localhost/admin"));
        assertThrows(IllegalArgumentException.class,
                () -> SafePublicUrlValidator.validatePublicHttpsUrl("https://user:pass@example.com"));
        assertThrows(IllegalArgumentException.class,
                () -> SafePublicUrlValidator.validatePublicHttpsUrl("https://my-mac.example000.ts.net/api"));
        assertThrows(IllegalArgumentException.class,
                () -> SafePublicUrlValidator.validatePublicHttpsUrl("https://example.com:8443/test"));

        assertTrue(SafePublicUrlValidator.isBlockedAddress(InetAddress.getByName("127.0.0.1")));
        assertTrue(SafePublicUrlValidator.isBlockedAddress(InetAddress.getByName("10.0.0.1")));
        assertTrue(SafePublicUrlValidator.isBlockedAddress(InetAddress.getByName("172.16.0.1")));
        assertTrue(SafePublicUrlValidator.isBlockedAddress(InetAddress.getByName("192.168.1.1")));
        assertTrue(SafePublicUrlValidator.isBlockedAddress(InetAddress.getByName("169.254.169.254")));
        assertTrue(SafePublicUrlValidator.isBlockedAddress(InetAddress.getByName("100.64.0.1")));
        assertTrue(SafePublicUrlValidator.isBlockedAddress(InetAddress.getByName("::1")));
        assertFalse(SafePublicUrlValidator.isBlockedAddress(InetAddress.getByName("93.184.216.34")));
    }

    @Test
    void webSearchParserExtractsHttpsResultsAndSkipsUnsafeLinks() {
        String html = """
                <a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fspring.io%2Fguides">Spring <b>Guides</b></a>
                <a class="result__snippet">Official Spring &amp; Boot tutorials.</a>
                <a class="result__a" href="http://insecure.example.com">Insecure</a>
                <a class="result__snippet">Should be skipped.</a>
                """;
        List<Map<String, String>> results = WebSearchTool.parseResults(html);
        assertEquals(1, results.size());
        assertEquals("https://spring.io/guides", results.get(0).get("url"));
        assertEquals("Spring Guides", results.get(0).get("title"));
        assertEquals("Official Spring & Boot tutorials.", results.get(0).get("snippet"));
    }

    @Test
    void webReadPageStripsScriptsStylesAndTags() {
        String html = """
                <html><head><style>body{color:red}</style><script>alert(1)</script></head>
                <body><h1>Hello &amp; Welcome</h1><p>Readable   content.</p></body></html>
                """;
        assertEquals("Hello & Welcome Readable content.", WebReadPageTool.extractReadableText(html));
    }
}
