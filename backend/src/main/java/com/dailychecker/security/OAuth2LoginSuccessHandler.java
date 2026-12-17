package com.dailychecker.security;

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
    private final String successUrl;

    public OAuth2LoginSuccessHandler(
            OAuth2AuthorizedClientService authorizedClientService,
            UserService userService,
            @Value("${app.oauth2-success-url}") String successUrl) {
        this.authorizedClientService = authorizedClientService;
        this.userService = userService;
        this.successUrl = successUrl;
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
            userService.upsertGoogleUser(principal, refreshToken);
        }
        response.sendRedirect(successUrl);
    }
}
