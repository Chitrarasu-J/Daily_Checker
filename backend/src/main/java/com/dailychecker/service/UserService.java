package com.dailychecker.service;

import com.dailychecker.dto.UserDto;
import com.dailychecker.entity.User;
import com.dailychecker.repository.UserRepository;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public User upsertGoogleUser(OAuth2User principal, String refreshToken) {
        Map<String, Object> attrs = principal.getAttributes();
        String sub = stringAttr(attrs, "sub");
        String email = stringAttr(attrs, "email");
        String name = stringAttr(attrs, "name");
        String picture = stringAttr(attrs, "picture");

        User user = userRepository.findByGoogleSub(sub)
                .or(() -> userRepository.findByEmail(email))
                .orElseGet(User::new);

        user.setGoogleSub(sub);
        user.setEmail(email);
        user.setName(name != null && !name.isBlank() ? name : email);
        user.setPictureUrl(picture);
        if (refreshToken != null && !refreshToken.isBlank()) {
            user.setGoogleRefreshToken(refreshToken);
        }
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public User getCurrentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof OAuth2User principal)) {
            throw new UnauthorizedException("Not authenticated");
        }
        String sub = principal.getAttribute("sub");
        if (sub == null) {
            throw new UnauthorizedException("Missing user identity");
        }
        return userRepository.findByGoogleSub(sub).orElseThrow(() -> new UnauthorizedException("User not found"));
    }

    @Transactional(readOnly = true)
    public UserDto toDto(User user) {
        return new UserDto(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPictureUrl(),
                user.getGoogleRefreshToken() != null && !user.getGoogleRefreshToken().isBlank(),
                user.getGeminiApiKey() != null && !user.getGeminiApiKey().isBlank(),
                user.getSyncTime(),
                user.getClearTime(),
                user.getTimezone()
        );
    }

    private String stringAttr(Map<String, Object> attrs, String key) {
        Object v = attrs.get(key);
        return v == null ? null : String.valueOf(v);
    }

    public static class UnauthorizedException extends RuntimeException {
        public UnauthorizedException(String message) { super(message); }
    }
}
