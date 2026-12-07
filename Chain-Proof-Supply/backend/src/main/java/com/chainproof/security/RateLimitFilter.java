package com.chainproof.security;

import com.chainproof.config.ChainProofProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitService rateLimitService;
    private final ChainProofProperties props;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(RateLimitService rateLimitService,
                           ChainProofProperties props,
                           ObjectMapper objectMapper) {
        this.rateLimitService = rateLimitService;
        this.props = props;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        Integer limit = limitFor(path);
        if (limit != null) {
            String client = clientIp(request);
            String key = path + ":" + client;
            if (!rateLimitService.tryAcquire(key, limit)) {
                response.setStatus(429);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setHeader("Retry-After", "60");
                objectMapper.writeValue(response.getOutputStream(), Map.of(
                        "timestamp", Instant.now().toString(),
                        "status", 429,
                        "error", "Too Many Requests",
                        "message", "Rate limit exceeded. Please retry later.",
                        "path", path
                ));
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private Integer limitFor(String path) {
        if (path.startsWith("/api/public/verify")) {
            return props.getRateLimit().getPublicVerifyPerMinute();
        }
        if (path.startsWith("/api/auth/login")) {
            return props.getRateLimit().getLoginPerMinute();
        }
        return null;
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
