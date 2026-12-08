
package edu.erp.admission.controller;

import edu.erp.admission.dto.*;
import edu.erp.admission.model.*;
import edu.erp.admission.repository.*;
import edu.erp.admission.service.AdmissionService;

import jakarta.validation.constraints.*;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpSession;

import java.util.List;
import java.util.Map;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.springframework.beans.factory.annotation.Value;

@RestController
@Validated
@RequestMapping("/api")
public class ApiController {

    private final DomainRepository domains;
    private final StudentRepository students;
    private final AppUserRepository users;
    private final AdmissionService admission;
    private final Path uploadRoot;

    public ApiController(
            DomainRepository domains,
            StudentRepository students,
            AppUserRepository users,
            AdmissionService admission,
            @Value("${app.upload-dir:./uploads}") String uploadDir
    ) {
        this.domains = domains;
        this.students = students;
        this.users = users;
        this.admission = admission;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    // ==========================================
    // HEALTH CHECK
    // ==========================================

    @GetMapping("/health")
    public String health() {
        return "OK";
    }

    // ==========================================
    // CSRF BOOTSTRAP FOR THE LOGIN SCREEN
    // ==========================================

    @GetMapping("/auth/csrf")
    public ResponseEntity<Void> csrfBootstrap() {
        // Spring Security's CSRF filter creates the XSRF-TOKEN cookie
        // while handling this permitted GET request.
        return ResponseEntity.noContent().build();
    }

    // ==========================================
    // SELECT LOGIN WORKSPACE BEFORE GOOGLE OAUTH
    // ==========================================

    @PostMapping("/auth/select-role")
    public ResponseEntity<?> selectLoginRole(
            @RequestBody Map<String, String> request,
            HttpSession session
    ) {
        String selectedRole = request.get("role");

        if (!"STUDENT".equals(selectedRole)
                && !"ADMIN".equals(selectedRole)) {
            return ResponseEntity.badRequest().body(
                    Map.of("message", "Choose either Student or Administrator.")
            );
        }

        // This is only the user's requested workspace, not an authority.
        // The OAuth success handler compares it with the server-assigned role.
        session.setAttribute("SELECTED_LOGIN_ROLE", selectedRole);

        return ResponseEntity.noContent().build();
    }

    // ==========================================
    // CURRENT USER
    // ==========================================

    @GetMapping("/auth/me")
    public CurrentUserResponse me(
            @AuthenticationPrincipal OidcUser principal
    ) {
        String email = principal.getAttribute("email");

        AppUser user = users.findByEmailIgnoreCase(email)
                .orElseThrow();

        return CurrentUserResponse.from(user);
    }

    // ==========================================
    // ACADEMIC DOMAINS
    // ==========================================

    @GetMapping("/domains")
    public List<DomainResponse> domainList() {
        return domains.findByActiveTrueOrderByNameAsc()
                .stream()
                .map(DomainResponse::from)
                .toList();
    }

    // ==========================================
    // STUDENT SELF-REGISTRATION
    // ==========================================

    @PostMapping(
            value = "/students/me",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @PreAuthorize("hasRole('NORMAL_USER')")
    public ResponseEntity<StudentResponse> studentAdmission(
            @AuthenticationPrincipal OidcUser principal,

            @RequestParam
            @NotBlank
            @Size(max = 80)
            String firstName,

            @RequestParam
            @NotBlank
            @Size(max = 80)
            String lastName,

            @RequestParam
            @NotNull
            Long domainId,

            @RequestPart(required = false)
            MultipartFile photograph
    ) {
        String email = principal.getAttribute("email");

        Student saved = admission.admit(
                firstName,
                lastName,
                email,
                domainId,
                photograph
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(StudentResponse.from(saved));
    }

    // ==========================================
    // ADMIN CREATES ADMISSION
    // ==========================================

    @PostMapping(
            value = "/students",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StudentResponse> adminCreateStudent(
            @RequestParam
            @NotBlank
            @Size(max = 80)
            String firstName,

            @RequestParam
            @NotBlank
            @Size(max = 80)
            String lastName,

            @RequestParam
            @NotBlank
            @Email
            @Size(max = 254)
            String email,

            @RequestParam
            @NotNull
            Long domainId,

            @RequestPart(required = false)
            MultipartFile photograph
    ) {
        Student saved = admission.admit(
                firstName,
                lastName,
                email,
                domainId,
                photograph
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(StudentResponse.from(saved));
    }

    // ==========================================
    // ADMIN: ACTIVE STUDENTS ONLY
    // ==========================================

    @GetMapping("/students")
    @PreAuthorize("hasRole('ADMIN')")
    public List<StudentResponse> allActiveStudents() {
        return students.findAllByActiveTrueOrderByAdmittedAtDesc()
                .stream()
                .map(StudentResponse::from)
                .toList();
    }

    // ==========================================
    // ADMIN: ALL STUDENTS (ACTIVE + INACTIVE)
    // ==========================================

    @GetMapping("/admin/students/all")
    @PreAuthorize("hasRole('ADMIN')")
    public List<StudentResponse> allStudentsIncludingInactive() {
        return students.findAllByOrderByAdmittedAtDesc()
                .stream()
                .map(StudentResponse::from)
                .toList();
    }

    // ==========================================
    // ADMIN: UPDATE ACTIVE STUDENT
    // ==========================================

    @PutMapping(
            value = "/students/{id}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StudentResponse> updateStudent(
            @PathVariable Long id,

            @RequestParam
            @NotBlank
            @Size(max = 80)
            String firstName,

            @RequestParam
            @NotBlank
            @Size(max = 80)
            String lastName,

            @RequestParam
            @NotBlank
            @Email
            @Size(max = 254)
            String email,

            @RequestParam
            @NotNull
            Long domainId,

            @RequestPart(required = false)
            MultipartFile photograph
    ) {
        Student updated = admission.updateStudent(
                id,
                firstName,
                lastName,
                email,
                domainId,
                photograph
        );

        return ResponseEntity.ok(StudentResponse.from(updated));
    }

    // ==========================================
    // ADMIN: DELETE = MARK INACTIVE
    // ==========================================

    @DeleteMapping("/students/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteStudent(
            @PathVariable Long id
    ) {
        admission.deleteStudent(id);

        return ResponseEntity.noContent().build();
    }

    // ==========================================
    // STUDENT: VIEW OWN ADMISSION
    // ==========================================

    @GetMapping("/students/me")
    @PreAuthorize("hasRole('NORMAL_USER')")
    public ResponseEntity<?> myAdmission(
            @AuthenticationPrincipal OidcUser principal
    ) {
        String email = principal.getAttribute("email");

        return students.findByEmailIgnoreCase(email)
                .<ResponseEntity<?>>map(student -> {

                    if (!student.isActive()) {
                        return ResponseEntity
                                .status(HttpStatus.GONE)
                                .contentType(MediaType.APPLICATION_JSON)
                                .body(java.util.Map.of(
                                        "status", HttpStatus.GONE.value(),
                                        "error", "ADMISSION_INACTIVE",
                                        "message", "Your admission record is inactive. Please contact the administration."
                                ));
                    }

                    return ResponseEntity.ok(
                            StudentResponse.from(student)
                    );
                })
                .orElseGet(() ->
                        ResponseEntity.notFound().build()
                );
    }

    // STUDENT: securely stream only the authenticated student's photograph
    @GetMapping("/students/me/photo")
    @PreAuthorize("hasRole('NORMAL_USER')")
    public ResponseEntity<org.springframework.core.io.Resource> myPhotograph(
            @AuthenticationPrincipal OidcUser principal
    ) {
        String email = principal.getAttribute("email");
        Student student = students.findByEmailIgnoreCase(email)
                .filter(Student::isActive)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Active student admission was not found."));

        String relativePath = student.getPhotographPath();
        if (relativePath == null || relativePath.isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Student photograph is not available.");
        }

        Path photoPath = uploadRoot.resolve(relativePath).normalize();
        if (!photoPath.startsWith(uploadRoot) || !Files.isRegularFile(photoPath)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Student photograph is not available.");
        }
        try {
            String contentType = Files.probeContentType(photoPath);
            if (contentType == null || !contentType.startsWith("image/")) {
                contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
            }
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header("Cache-Control", "private, no-store")
                    .body(new org.springframework.core.io.FileSystemResource(photoPath));
        } catch (java.io.IOException ex) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read student photograph.");
        }
    }

}
