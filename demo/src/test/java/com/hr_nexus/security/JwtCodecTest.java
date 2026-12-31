package com.hr_nexus.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class JwtCodecTest {

    private static final byte[] KEY =
            "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);

    private static Map<String, Object> claims() {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", "hr@example.com");
        claims.put("role", "HR");
        return claims;
    }

    @Test
    void roundTripKeepsClaims() {
        String token = JwtCodec.encode(claims(), KEY);

        Map<String, Object> decoded = JwtCodec.decode(token, KEY);

        assertNotNull(decoded);
        assertEquals("hr@example.com", decoded.get("sub"));
        assertEquals("HR", decoded.get("role"));
    }

    @Test
    void wrongKeyIsRejected() {
        String token = JwtCodec.encode(claims(), KEY);
        byte[] other = "ffffffffffffffffffffffffffffffff".getBytes(StandardCharsets.UTF_8);

        assertNull(JwtCodec.decode(token, other));
    }

    @Test
    void tamperedPayloadIsRejected() {
        String[] parts = JwtCodec.encode(claims(), KEY).split("\\.");

        assertNull(JwtCodec.decode(parts[0] + "." + parts[1] + "x." + parts[2], KEY));
    }

    @Test
    void garbageIsRejected() {
        assertNull(JwtCodec.decode("not-a-token", KEY));
        assertNull(JwtCodec.decode(null, KEY));
    }
}
