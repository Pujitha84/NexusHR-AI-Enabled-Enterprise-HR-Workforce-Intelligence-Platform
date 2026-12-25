package com.hr_nexus.security;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.session.data.redis.RedisSessionRepository;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Runs in CI, or locally with TEST_REDIS=true and Redis on port 6379. */
@SpringBootTest
@ActiveProfiles("redis")
@EnabledIfEnvironmentVariable(named = "TEST_REDIS", matches = "true")
class RedisSessionTest {

    @Autowired
    private SessionRepository<? extends Session> sessions;

    @Test
    void sessionsAreStoredInRedis() {
        assertInstanceOf(RedisSessionRepository.class, sessions);
        roundTrip(sessions);
    }

    private static <S extends Session> void roundTrip(SessionRepository<S> repository) {
        S session = repository.createSession();
        session.setAttribute(AccountStatusFilter.VERSION, 3);
        repository.save(session);

        Session found = repository.findById(session.getId());
        assertEquals(3, found.<Integer>getAttribute(AccountStatusFilter.VERSION));
        repository.deleteById(session.getId());
    }
}
