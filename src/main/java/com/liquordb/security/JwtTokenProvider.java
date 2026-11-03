package com.liquordb.security;

import com.liquordb.exception.auth.InvalidTokenException;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.text.ParseException;
import java.util.Date;
import java.util.UUID;

/**
 * 토큰 생성, 검증, Claim 추출, 유효성 검사 등 수행.
 */
@RequiredArgsConstructor
@Component
@Slf4j
public class JwtTokenProvider {

    private final JwtProperties jwtProperties;
    private JWSSigner signer;
    private JWSVerifier verifier;
    private static final String TOKEN_TYPE_ACCESS = "ACCESS";
    private static final String TOKEN_TYPE_REFRESH = "REFRESH";
    private static final JWSAlgorithm ALLOWED_ALGORITHM = JWSAlgorithm.HS256;

    // 토큰 서명과 검증에 필요한 암호화 도구를 초기화
    @PostConstruct
    public void init() {
        try {
            byte[] secretKey = jwtProperties.getSecret().getBytes();
            this.signer = new MACSigner(secretKey); // 토큰에 서명하기 위한 객체
            this.verifier = new MACVerifier(secretKey); // 변조 여부 검증하기 위한 객체
        } catch (JOSEException e) {
            throw new RuntimeException("JWT Key Init Failed", e);
        }
    }

    public String createAccessToken(UUID id, String email, String role) {
        return generateToken(id, email, role, jwtProperties.getAccessTokenValidityInMs(), TOKEN_TYPE_ACCESS);
    }

    public String createCustomAccessToken(UUID id, String email, String role, long validityInMilliseconds) {
        return generateToken(id, email, role, validityInMilliseconds, TOKEN_TYPE_ACCESS);
    }

    public String createRefreshToken(UUID id, String email, String role) {
        return generateToken(id, email, role, jwtProperties.getRefreshTokenValidityInMs(), TOKEN_TYPE_REFRESH);
    }

    // JWT 토큰 생성
    private String generateToken(UUID id, String username, String role, long validityInMilliseconds, String type) {
        try {
            Date now = new Date();
            Date expirationTime = new Date(now.getTime() + validityInMilliseconds);

            // Claims 구성
            JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                    .issuer(jwtProperties.getIssuer())
                    .subject(username)
                    .issueTime(now)
                    .expirationTime(expirationTime)
                    .claim("role", role)
                    .claim("type", type);

            if (id != null) {
                builder.claim("id", id.toString());
            }

            JWTClaimsSet claimsSet = builder.build();

            SignedJWT signedJWT = new SignedJWT(
                    new JWSHeader(JWSAlgorithm.HS256), // 헤더 설정
                    claimsSet
            );

            signedJWT.sign(signer); // 서명
            return signedJWT.serialize();

        } catch (JOSEException e) {
            log.error("Error generating token", e);
            throw new RuntimeException("Error generating token", e);
        }
    }

    // 토큰 내부 데이터(Claims) 추출
    public JWTClaimsSet getClaims(String token) {
        if (!StringUtils.hasText(token)) {
            throw new InvalidTokenException();
        }

        try {
            SignedJWT signedJWT = SignedJWT.parse(token);

            // 허용 알고리즘 고정 검증 (alg: none 및 알고리즘 교체 공격 방어)
            JWSAlgorithm algorithm = signedJWT.getHeader().getAlgorithm();
            if (!ALLOWED_ALGORITHM.equals(algorithm)) {
                log.warn("지원되지 않거나 비정상적인 JWT 알고리즘입니다: {}", algorithm);
                throw new InvalidTokenException();
            }

            if (!signedJWT.verify(verifier)) {
                throw new InvalidTokenException();
            }

            JWTClaimsSet claims = signedJWT.getJWTClaimsSet();
            Date expirationTime = claims.getExpirationTime();

            if (expirationTime != null && expirationTime.before(new Date())) {
                throw new RuntimeException("Expired JWT Token");
            }

            return claims;
        } catch (ParseException | JOSEException e) {
            log.error("Invalid Token: {}", e.getMessage());
            throw new InvalidTokenException();
        }
    }

    // 토큰 유효성 검사
    public boolean validateAccessToken(String token) {
        if (!StringUtils.hasText(token)) {
            return false;
        }

        try {
            JWTClaimsSet claims = getClaims(token);
            // 필요 시 토큰 타입 체크 추가
            return claims.getStringClaim("type").equals("ACCESS");
        } catch (Exception e) {
            return false;
        }
    }

    // Refresh Token 검증
    public boolean validateRefreshToken(String token) {
        if (!StringUtils.hasText(token)) {
            return false;
        }

        try {
            JWTClaimsSet claims = getClaims(token);
            return claims.getStringClaim("type").equals("REFRESH");
        } catch (Exception e) {
            return false;
        }
    }

//    public String getUsernameFromToken(String token) {
//        try {
//            JWTClaimsSet claims = getClaims(token);
//            return claims.getSubject();
//        } catch (Exception e) {
//            log.error("Failed to extract username from token: {}", e.getMessage());
//            throw new RuntimeException("Invalid Token while extracting username", e);
//        }
//    }

    public long getRemainingExpiration(String accessToken) {
        try {
            JWTClaimsSet claims = getClaims(accessToken);
            Date expirationTime = claims.getExpirationTime();
            if (expirationTime == null) {
                return 0;
            }

            long diff = expirationTime.getTime() - System.currentTimeMillis();
            return Math.max(0, diff); // 음수 리턴 방지

        }  catch (Exception e) {
            log.error("Failed to extract expiration time from token: {}", e.getMessage());
            return 0;
        }
    }
}