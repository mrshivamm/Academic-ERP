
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

import java.util.List;

@RestController
@Validated
@RequestMapping("/api")
public class ApiController {

    private final DomainRepository domains;
    private final StudentRepository students;
    private final AppUserRepository users;
    private final AdmissionService admission;

    public ApiController(
            DomainRepository domains,
            StudentRepository students,
            AppUserRepository users,
            AdmissionService admission
    ) {
        this.domains = domains;
        this.students = students;
        this.users = users;
        this.admission = admission;
    }

    // ==========================================
    // HEALTH CHECK
    // ==========================================

    @GetMapping("/health")
    public String health() {
        return "OK";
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
                                .body(
                                        "Your admission record is inactive. "
                                        + "Please contact the administration."
                                );
                    }

                    return ResponseEntity.ok(
                            StudentResponse.from(student)
                    );
                })
                .orElseGet(() ->
                        ResponseEntity.notFound().build()
                );
    }
}
