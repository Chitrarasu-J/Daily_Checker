package com.dailychecker.security;

import com.dailychecker.entity.User;
import com.dailychecker.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class AuthCookieAuthenticationFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(AuthCookieAuthenticationFilter.class);

    private final AuthCookieService authCookieService;
    private final UserRepository userRepository;

    public AuthCookieAuthenticationFilter(AuthCookieService authCookieService, UserRepository userRepository) {
        this.authCookieService = authCookieService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = readCookie(request, AuthCookieService.COOKIE_NAME);
            String sub = authCookieService.verifyAndGetSub(token);
            if (sub != null) {
                userRepository.findByGoogleSub(sub).ifPresent(user -> {
                    try {
                        OAuth2AuthenticationToken auth = buildAuthentication(user);
                        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    } catch (Exception e) {
                        log.debug("Auth cookie authentication skipped: {}", e.getMessage());
                    }
                });
            }
        }
        filterChain.doFilter(request, response);
    }

    private OAuth2AuthenticationToken buildAuthentication(User user) {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("sub", user.getGoogleSub());
        if (user.getEmail() != null) attrs.put("email", user.getEmail());
        if (user.getName() != null) attrs.put("name", user.getName());
        if (user.getPictureUrl() != null) attrs.put("picture", user.getPictureUrl());
        OAuth2User principal = new DefaultOAuth2User(List.of(new SimpleGrantedAuthority("ROLE_USER")), attrs, "sub");
        return new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");
    }

    private String readCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if (name.equals(c.getName())) return c.getValue();
        }
        return null;
    }
}
