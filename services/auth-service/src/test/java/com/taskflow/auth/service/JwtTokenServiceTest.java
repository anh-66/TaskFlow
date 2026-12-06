package com.taskflow.auth.service;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.taskflow.auth.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtTokenServiceTest {

    @Test
    void accessTokenContainsIdentityClaimsAndNoRole() throws Exception {
        KeyPair pair = generateRsaKeyPair();
        JwtTokenService tokenService = tokenService(pair, Clock.systemUTC());
        User user = user();
        JwtDecoder decoder = decoder(pair);

        Jwt jwt = decoder.decode(tokenService.issue(user).value());

        assertEquals(user.getId().toString(), jwt.getClaimAsString("userId"));
        assertEquals(user.getEmail(), jwt.getClaimAsString("email"));
        assertEquals(Set.of("sub", "userId", "email", "iat", "exp"), jwt.getClaims().keySet());
        assertFalse(jwt.getClaims().containsKey("role"));
    }

    @Test
    void decoderRejectsAnExpiredAccessToken() throws Exception {
        KeyPair pair = generateRsaKeyPair();
        Clock pastClock = Clock.fixed(Instant.now().minus(Duration.ofHours(1)), ZoneOffset.UTC);
        JwtTokenService tokenService = tokenService(pair, pastClock);

        String expiredToken = tokenService.issue(user()).value();

        assertThrows(JwtException.class, () -> decoder(pair).decode(expiredToken));
    }

    private static JwtTokenService tokenService(KeyPair pair, Clock clock) {
        RSAKey rsaKey = new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                .privateKey((RSAPrivateKey) pair.getPrivate())
                .keyID("test-key")
                .build();
        return new JwtTokenService(new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(rsaKey))),
                clock, Duration.ofMinutes(15), "test-key");
    }

    private static JwtDecoder decoder(KeyPair pair) {
        return NimbusJwtDecoder.withPublicKey((RSAPublicKey) pair.getPublic())
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
    }

    private static KeyPair generateRsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static User user() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("member@example.com");
        return user;
    }
}
