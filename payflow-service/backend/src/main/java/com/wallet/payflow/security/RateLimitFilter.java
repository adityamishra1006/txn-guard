package com.wallet.payflow.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private final StringRedisTemplate redisRemplate;

    private static final int MAX_ATTEMPT = 5;
    private static final Duration WINDOW = Duration.ofSeconds(60);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        if(!request.getRequestURI().equals("/api/v1/users/login")){
            chain.doFilter(request, response);
            return;
        }

        String ip = request.getRemoteAddr();
        String key = "login_attempts:" + ip;

        Long attempts = redisRemplate.opsForValue().increment(key);

        if(attempts != null && attempts == 1L){
            redisRemplate.expire(key, WINDOW);
        }

        if(attempts  != null && attempts > MAX_ATTEMPT){
            response.setStatus(429);
            response.setContentType("text/plain");
            response.getWriter().write("Too many login attempts.Please try again later.");
            return;
        }
        chain.doFilter(request, response);
    }
}
