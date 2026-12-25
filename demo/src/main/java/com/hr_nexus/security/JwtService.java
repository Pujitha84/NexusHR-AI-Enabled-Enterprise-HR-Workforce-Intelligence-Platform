package com.hr_nexus.security;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.hr_nexus.auth.AppUser;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Issues and checks access and refresh tokens.
 *
 * The signing secret comes from JWT_SECRET (at least 32 characters). When it
 * is not set a random secret is generated at start-up, so tokens stop working
 * after a restart; set JWT_SECRET in production.
 *
 * Refresh tokens are rotated: using one revokes it and issues a new pair.
 * The revoked list is kept in memory, which suits a single instance.
 */
@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    public record Claims(String email, String role, Long employeeId, int version, String id, Instant expires) {
    }

    private final byte[] key;
    private final long accessSeconds;
    private final long refreshSeconds;
    private final Map<String, Instant> revoked = new ConcurrentHashMap<>();

    public JwtService(
            @Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.access-minutes:15}") long accessMinutes,
            @Value("${app.jwt.refresh-days:7}") long refreshDays) {
        if (secret == null || secret.isBlank()) {
            byte[] random = new byte[48];
            new SecureRandom().nextBytes(random);
            this.key = random;
            log.warn("JWT_SECRET is not set: using a random secret for this run. "
                    + "Tokens will stop working after a restart.");
        } else {
            if (secret.length() < 32) {
                throw new IllegalStateException(
                        "JWT_SECRET must be at least 32 characters long");
            }
            this.key = secret.getBytes(StandardCharsets.UTF_8);
        }
        this.accessSeconds = accessMinutes * 60;
        this.refreshSeconds = refreshDays * 24 * 60 * 60;
    }

    public long accessSeconds() {
        return accessSeconds;
    }

    public String createAccessToken(AppUser user) {
        return create(user, "access", accessSeconds);
    }

    public String createRefreshToken(AppUser user) {
        return create(user, "refresh", refreshSeconds);
    }

    public Optional<Claims> parseAccess(String token) {
        return parse(token, "access");
    }

    /** A refresh token is valid once: it is revoked as soon as it is read. */
    public Optional<Claims> consumeRefresh(String token) {
        Optional<Claims> claims = parse(token, "refresh");
        claims.ifPresent(c -> revoke(c.id(), c.expires()));
        return claims;
    }

    public void revokeRefresh(String token) {
        parse(token, "refresh").ifPresent(c -> revoke(c.id(), c.expires()));
    }

    private void revoke(String id, Instant expires) {
        purgeExpired();
        revoked.put(id, expires);
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        revoked.entrySet().removeIf(entry -> entry.getValue().isBefore(now));
    }

    private String create(AppUser user, String type, long lifetimeSeconds) {
        Instant now = Instant.now();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", user.getEmail());
        claims.put("role", user.getRole());
        claims.put("eid", user.getEmployeeId());
        claims.put("ver", user.getSessionVersion());
        claims.put("typ", type);
        claims.put("jti", UUID.randomUUID().toString());
        claims.put("iat", now.getEpochSecond());
        claims.put("exp", now.getEpochSecond() + lifetimeSeconds);
        return JwtCodec.encode(claims, key);
    }

    private Optional<Claims> parse(String token, String expectedType) {
        Map<String, Object> map = JwtCodec.decode(token, key);
        if (map == null || !expectedType.equals(map.get("typ"))) {
            return Optional.empty();
        }
        try {
            Instant expires = Instant.ofEpochSecond(((Number) map.get("exp")).longValue());
            if (expires.isBefore(Instant.now())) {
                return Optional.empty();
            }
            String id = String.valueOf(map.get("jti"));
            if (revoked.containsKey(id)) {
                return Optional.empty();
            }
            Object eid = map.get("eid");
            Object version = map.get("ver");
            return Optional.of(new Claims(
                    String.valueOf(map.get("sub")),
                    String.valueOf(map.get("role")),
                    eid == null ? null : ((Number) eid).longValue(),
                    version == null ? 0 : ((Number) version).intValue(),
                    id, expires));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }
}
