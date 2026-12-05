
package edu.erp.admission.service;

import edu.erp.admission.model.AppUser;
import edu.erp.admission.model.Role;
import edu.erp.admission.repository.AppUserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CustomOidcUserService extends OidcUserService {

    private final AppUserRepository users;
    private final Set<String> adminEmails;

    public CustomOidcUserService(
            AppUserRepository users,
            @Value("${app.admin-emails:}") String configuredAdmins
    ) {
        this.users = users;

        this.adminEmails = Arrays.stream(configuredAdmins.split(","))
                .map(String::trim)
                .filter(email -> !email.isBlank())
                .map(email -> email.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }

    @Override
    @Transactional
    public OidcUser loadUser(OidcUserRequest request)
            throws OAuth2AuthenticationException {

        OidcUser googleUser = super.loadUser(request);

        String email = googleUser.getEmail();
        String name = googleUser.getClaimAsString("name");
        Boolean verified = googleUser.getClaim("email_verified");

        if (email == null || !Boolean.TRUE.equals(verified)) {
            throw new OAuth2AuthenticationException(
                    new OAuth2Error("invalid_user_info"),
                    "A verified Google email is required"
            );
        }

        String normalizedEmail = email.toLowerCase(Locale.ROOT);

        // Assign roles exclusively from the server-side admin allowlist.
        Role role = adminEmails.contains(normalizedEmail)
                ? Role.ADMIN
                : Role.NORMAL_USER;

        String fullName = (name == null || name.isBlank())
                ? normalizedEmail
                : name;

        AppUser appUser = users.findByEmailIgnoreCase(normalizedEmail)
                .map(existing -> {
                    existing.setFullName(fullName);
                    existing.setRole(role);
                    return existing;
                })
                .orElseGet(() ->
                        new AppUser(normalizedEmail, fullName, role)
                );

        users.save(appUser);

        // Preserve Google's authorities and add the application role.
        Set<GrantedAuthority> authorities =
                new HashSet<>(googleUser.getAuthorities());

        authorities.add(
                new SimpleGrantedAuthority("ROLE_" + role.name())
        );

        return new DefaultOidcUser(
                authorities,
                googleUser.getIdToken(),
                googleUser.getUserInfo(),
                "sub"
        );
    }
}
