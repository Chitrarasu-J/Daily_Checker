package com.dailychecker.security;

import com.dailychecker.entity.User;
import com.dailychecker.service.UserService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final OAuth2AuthorizedClientService authorizedClientService;
    private final UserService userService;
    private final AuthCookieService authCookieService;
    private final String successUrl;
    private final String cookieSameSite;
    private final boolean cookieSecure;

    public OAuth2LoginSuccessHandler(
            OAuth2AuthorizedClientService authorizedClientService,
            UserService userService,
            AuthCookieService authCookieService,
            @Value("${app.oauth2-success-url}") String successUrl,
            @Value("${app.session-cookie-same-site:lax}") String cookieSameSite,
            @Value("${app.session-cookie-secure:false}") boolean cookieSecure) {
        this.authorizedClientService = authorizedClientService;
        this.userService = userService;
        this.authCookieService = authCookieService;
        this.successUrl = successUrl;
        this.cookieSameSite = cookieSameSite;
        this.cookieSecure = cookieSecure;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        if (authentication instanceof OAuth2AuthenticationToken token && authentication.getPrincipal() instanceof OAuth2User principal) {
            OAuth2AuthorizedClient client = authorizedClientService.loadAuthorizedClient(
                    token.getAuthorizedClientRegistrationId(), token.getName());
            String refreshToken = client != null && client.getRefreshToken() != null
                    ? client.getRefreshToken().getTokenValue()
                    : null;
            User user = userService.upsertGoogleUser(principal, refreshToken);
            String jwt = authCookieService.createToken(user.getGoogleSub());
            jakarta.servlet.http.Cookie cookie = new jakarta.servlet.http.Cookie(AuthCookieService.COOKIE_NAME, jwt);
            cookie.setHttpOnly(true);
            cookie.setSecure(cookieSecure);
            cookie.setPath("/");
            cookie.setMaxAge(AuthCookieService.MAX_AGE_SECONDS);
            cookie.setAttribute("SameSite", normalizeSameSite(cookieSameSite));
            response.addCookie(cookie);
        }
        response.sendRedirect(successUrl);
    }

    private String normalizeSameSite(String value) {
        if (value == null) return "Lax";
        return switch (value.trim().toLowerCase()) {
            case "none" -> "None";
            case "strict" -> "Strict";
            default -> "Lax";
        };
    }
}
