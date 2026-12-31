package com.hr_nexus.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Minimal HS256 JSON Web Token encoder and decoder (JDK crypto + Jackson only). */
public final class JwtCodec {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
    private static final String HEADER = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";

    private JwtCodec() {
    }

    public static String encode(Map<String, Object> claims, byte[] key) {
        try {
            String header = ENCODER.encodeToString(HEADER.getBytes(StandardCharsets.UTF_8));
            String payload = ENCODER.encodeToString(MAPPER.writeValueAsBytes(claims));
            String signed = header + "." + payload;
            return signed + "." + ENCODER.encodeToString(sign(signed, key));
        } catch (Exception ex) {
            throw new IllegalStateException("Could not create token", ex);
        }
    }

    /** Returns the claims, or null when the token is malformed or the signature is wrong. */
    public static Map<String, Object> decode(String token, byte[] key) {
        try {
            if (token == null) {
                return null;
            }
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return null;
            }
            byte[] expected = sign(parts[0] + "." + parts[1], key);
            byte[] actual = DECODER.decode(parts[2]);
            if (!MessageDigest.isEqual(expected, actual)) {
                return null;
            }
            // Only HS256 is accepted (rejects "alg":"none" and other tricks)
            Map<String, Object> header = MAPPER.readValue(
                    DECODER.decode(parts[0]), new TypeReference<Map<String, Object>>() {});
            if (!"HS256".equals(header.get("alg"))) {
                return null;
            }
            return MAPPER.readValue(
                    DECODER.decode(parts[1]), new TypeReference<Map<String, Object>>() {});
        } catch (Exception ex) {
            return null;
        }
    }

    private static byte[] sign(String data, byte[] key) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }
}
