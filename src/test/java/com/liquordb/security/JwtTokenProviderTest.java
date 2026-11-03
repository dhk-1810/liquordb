package com.liquordb.security;

import com.liquordb.exception.auth.InvalidTokenException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jose.crypto.MACSigner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private JwtTokenProvider jwtTokenProvider;
    private final String secret = "this-is-a-very-secure-secret-key-that-has-at-least-256-bits-length";

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecret(secret);
        jwtProperties.setIssuer("liquordb");
        jwtProperties.setAccessTokenValidityInMs(3600000L); // 1시간
        jwtProperties.setRefreshTokenValidityInMs(86400000L); // 24시간

        jwtTokenProvider = new JwtTokenProvider(jwtProperties);
        jwtTokenProvider.init();
    }

    @Test
    @DisplayName("정상 발급된 HS256 토큰 검증 성공")
    void validAccessToken_success() {
        UUID userId = UUID.randomUUID();
        String token = jwtTokenProvider.createAccessToken(userId, "test@example.com", "ROLE_USER");

        assertThat(jwtTokenProvider.validateAccessToken(token)).isTrue();
        JWTClaimsSet claims = jwtTokenProvider.getClaims(token);
        assertThat(claims.getSubject()).isEqualTo("test@example.com");
        assertThat(claims.getClaim("role")).isEqualTo("ROLE_USER");
    }

    @Test
    @DisplayName("비로그인 상황(null 또는 빈 토큰)에서는 예외 없이 false 반환")
    void nonLogin_emptyOrNullToken_returnsFalseWithoutException() {
        assertThat(jwtTokenProvider.validateAccessToken(null)).isFalse();
        assertThat(jwtTokenProvider.validateAccessToken("")).isFalse();
        assertThat(jwtTokenProvider.validateAccessToken("   ")).isFalse();

        assertThatThrownBy(() -> jwtTokenProvider.getClaims(null))
                .isInstanceOf(InvalidTokenException.class);
        assertThatThrownBy(() -> jwtTokenProvider.getClaims(""))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    @DisplayName("alg: none 공격 토큰은 InvalidTokenException 발생 및 검증 실패")
    void noneAlgorithmToken_rejected() {
        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
                .issuer("liquordb")
                .subject("attacker@example.com")
                .claim("role", "ROLE_ADMIN")
                .claim("type", "ACCESS")
                .expirationTime(new Date(System.currentTimeMillis() + 60000))
                .build();

        // alg: none 토큰 (PlainJWT serialize: eyJhbGciOiJub25lIn0.ey... 형태)
        PlainJWT plainJWT = new PlainJWT(claimsSet);
        String noneToken = plainJWT.serialize();

        assertThat(jwtTokenProvider.validateAccessToken(noneToken)).isFalse();
        assertThatThrownBy(() -> jwtTokenProvider.getClaims(noneToken))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    @DisplayName("허용 알고리즘(HS256)이 아닌 다른 알고리즘(HS384 등) 헤더 변조 토큰은 거부")
    void unsupportedAlgorithmToken_rejected() throws Exception {
        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
                .issuer("liquordb")
                .subject("attacker@example.com")
                .claim("role", "ROLE_ADMIN")
                .claim("type", "ACCESS")
                .expirationTime(new Date(System.currentTimeMillis() + 60000))
                .build();

        // HS384 알고리즘 헤더로 SignedJWT 생성 및 서명
        SignedJWT tamperedJwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS384), claimsSet);
        tamperedJwt.sign(new MACSigner(secret.getBytes()));

        // 허용되지 않은 알고리즘이므로 getClaims 검증 시 InvalidTokenException 발생해야 함
        String tamperedToken = tamperedJwt.serialize();

        assertThat(jwtTokenProvider.validateAccessToken(tamperedToken)).isFalse();
        assertThatThrownBy(() -> jwtTokenProvider.getClaims(tamperedToken))
                .isInstanceOf(InvalidTokenException.class);
    }
}
