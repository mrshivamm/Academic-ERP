package edu.erp.admission.service;

import edu.erp.admission.model.*;
import edu.erp.admission.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.client.userinfo.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.core.user.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {
    private final AppUserRepository users;
    private final Set<String> adminEmails;

    public CustomOAuth2UserService(AppUserRepository users, @Value("${app.admin-emails:}") String configuredAdmins) {
        this.users = users;
        this.adminEmails = Arrays.stream(configuredAdmins.split(","))
            .map(String::trim).filter(s -> !s.isBlank()).map(String::toLowerCase).collect(java.util.stream.Collectors.toSet());
    }

    @Override @Transactional
    public OAuth2User loadUser(OAuth2UserRequest request) throws OAuth2AuthenticationException {
        OAuth2User googleUser = super.loadUser(request);
        String email = googleUser.getAttribute("email");
        String name = googleUser.getAttribute("name");
        Boolean verified = googleUser.getAttribute("email_verified");
        if (verified == null) verified = googleUser.getAttribute("verified_email");
        if (email == null || !Boolean.TRUE.equals(verified)) {
            throw new OAuth2AuthenticationException(new OAuth2Error("invalid_user_info"), "A verified Google email is required");
        }
        String normalized = email.toLowerCase(Locale.ROOT);
        Role role = adminEmails.contains(normalized) ? Role.ADMIN : Role.NORMAL_USER;
        AppUser appUser = users.findByEmailIgnoreCase(normalized)
            .map(existing -> {
                existing.setFullName(name == null ? normalized : name);
                // Re-evaluate server-side allowlist on every login; never trust browser role data.
                existing.setRole(role);
                return existing;
            }).orElseGet(() -> new AppUser(normalized, name == null ? normalized : name, role));
        users.save(appUser);
        return new DefaultOAuth2User(
            Collections.singleton(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + role.name())),
            googleUser.getAttributes(), "sub");
    }
}
