package edu.erp.admission.dto;
import edu.erp.admission.model.AppUser;
public record CurrentUserResponse(String email, String fullName, String role) {
    public static CurrentUserResponse from(AppUser u) { return new CurrentUserResponse(u.getEmail(), u.getFullName(), u.getRole().name()); }
}
