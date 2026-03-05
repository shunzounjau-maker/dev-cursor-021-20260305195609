package com.campus.cms;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

@Component
@Order(1)
public class AuthFilter extends OncePerRequestFilter {
    public static final String ATTR_USER = "authUser";
    private final AuthUtil authUtil;

    public AuthFilter(AuthUtil authUtil) {
        this.authUtil = authUtil;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring("Bearer ".length());
            Map<String, Object> payload = authUtil.verifyToken(token);
            if (payload != null) {
                request.setAttribute(ATTR_USER, payload);
            }
        }
        filterChain.doFilter(request, response);
    }
}
