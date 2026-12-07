package com.chainproof.security;

import com.chainproof.config.ChainProofProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final ChainProofProperties props;
    private final SecretKey key;

    public JwtService(ChainProofProperties props) {
        this.props = props;
        this.key = Keys.hmacShaKeyFor(props.getJwt().getSecret().getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(UserPrincipal principal) {
        Instant now = Instant.now();
        Instant expiry = now.plus(props.getJwt().getAccessTokenTtlMinutes(), ChronoUnit.MINUTES);
        return Jwts.builder()
                .subject(principal.getEmail())
                .claim("uid", principal.getId())
                .claim("name", principal.getFullName())
                .claim("orgId", principal.getOrganizationId())
                .claim("orgType", principal.getOrganizationType() != null ? principal.getOrganizationType().name() : null)
                .claim("roles", principal.getRoleNames())
                .issuer(props.getJwt().getIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(props.getJwt().getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isValid(String token) {
        try {
            parse(token);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    public String extractEmail(String token) {
        return parse(token).getSubject();
    }

    public long accessTokenTtlSeconds() {
        return props.getJwt().getAccessTokenTtlMinutes() * 60;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> claimsAsMap(Claims claims) {
        return (Map<String, Object>) (Map<?, ?>) claims;
    }
}
