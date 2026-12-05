
package edu.erp.admission.service;

import edu.erp.admission.model.Domain;
import edu.erp.admission.model.Student;
import edu.erp.admission.model.RollNumberCounter;
import edu.erp.admission.repository.DomainRepository;
import edu.erp.admission.repository.StudentRepository;
import edu.erp.admission.repository.RollNumberCounterRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.time.Year;
import java.util.Set;
import java.util.UUID;

@Service
public class AdmissionService {

    private final StudentRepository students;
    private final DomainRepository domains;
    private final RollNumberCounterRepository counters;
    private final Path uploadRoot;

    private static final long MAX_PHOTO_SIZE = 5 * 1024 * 1024;

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp"
    );

    public AdmissionService(
            StudentRepository students,
            DomainRepository domains,
            RollNumberCounterRepository counters,
            @Value("${app.upload-dir}") String uploadDir
    ) {
        this.students = students;
        this.domains = domains;
        this.counters = counters;
        this.uploadRoot = Paths.get(uploadDir)
                .toAbsolutePath()
                .normalize();
    }

    // ==========================================
    // CREATE ADMISSION
    // ==========================================

    @Transactional
    public Student admit(
            String firstName,
            String lastName,
            String email,
            Long domainId,
            MultipartFile photo
    ) {
        validateDetails(firstName, lastName, email);

        String normalizedEmail = email.trim().toLowerCase();

        if (students.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new IllegalArgumentException(
                    "An admission already exists for this email."
            );
        }

        Domain domain = getActiveDomain(domainId);

        if (photo == null || photo.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please upload a student photograph."
            );
        }

        String photoPath = storePhoto(photo);

        try {
            RollNumberCounter counter = counters
                    .findLockedByDomainId(domainId)
                    .orElseThrow(() ->
                            new IllegalStateException(
                                    "Roll number counter is not configured for this domain."
                            )
                    );

            long sequence = counter.takeAndAdvance();

            // Assign admission year once when the student is admitted.
            int admissionYear = Year.now().getValue();

            // Generate roll number using domain prefix + year + sequence.
            String rollNumber = domain.getRollPrefix()
                    + admissionYear
                    + String.format("%03d", sequence);

            Student student = new Student(
                    rollNumber,
                    firstName.trim(),
                    lastName.trim(),
                    normalizedEmail,
                    photoPath,
                    domain,
                    admissionYear
            );

            Student saved = students.saveAndFlush(student);

            deletePhotoAfterRollback(photoPath);

            return saved;

        } catch (RuntimeException ex) {
            deletePhoto(photoPath);
            throw ex;
        }
    }

    // ==========================================
    // UPDATE ACTIVE STUDENT
    // ==========================================

    @Transactional
    public Student updateStudent(
            Long studentId,
            String firstName,
            String lastName,
            String email,
            Long domainId,
            MultipartFile photo
    ) {
        validateDetails(firstName, lastName, email);

        Student student = students.findByIdAndActiveTrue(studentId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Active student not found."
                        )
                );

        String normalizedEmail = email.trim().toLowerCase();

        students.findByEmailIgnoreCase(normalizedEmail)
                .filter(existing -> !existing.getId().equals(studentId))
                .ifPresent(existing -> {
                    throw new IllegalArgumentException(
                            "Another student already uses this email."
                    );
                });

        Domain domain = getActiveDomain(domainId);

        String oldPhotoPath = student.getPhotographPath();
        String newPhotoPath = null;

        if (photo != null && !photo.isEmpty()) {
            newPhotoPath = storePhoto(photo);
        }

        try {
            student.updateDetails(
                    firstName.trim(),
                    lastName.trim(),
                    normalizedEmail,
                    domain
            );

            if (newPhotoPath != null) {
                student.updatePhotograph(newPhotoPath);
            }

            Student updated = students.saveAndFlush(student);

            schedulePhotoCleanup(oldPhotoPath, newPhotoPath);

            return updated;

        } catch (RuntimeException ex) {
            if (newPhotoPath != null) {
                deletePhoto(newPhotoPath);
            }
            throw ex;
        }
    }

    // ==========================================
    // DELETE = MARK INACTIVE
    // NO RESTORE OPERATION
    // ==========================================

    @Transactional
    public void deleteStudent(Long studentId) {

        Student student = students.findByIdAndActiveTrue(studentId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Active student not found."
                        )
                );

        student.archive();

        // Retain database row, photograph, email and roll number.
        students.saveAndFlush(student);
    }

    // ==========================================
    // VALIDATION
    // ==========================================

    private void validateDetails(
            String firstName,
            String lastName,
            String email
    ) {
        if (firstName == null || firstName.isBlank()
                || firstName.length() > 80) {
            throw new IllegalArgumentException(
                    "First name is required and must be at most 80 characters."
            );
        }

        if (lastName == null || lastName.isBlank()
                || lastName.length() > 80) {
            throw new IllegalArgumentException(
                    "Last name is required and must be at most 80 characters."
            );
        }

        if (email == null || email.isBlank()
                || email.length() > 254
                || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException(
                    "Please provide a valid email address."
            );
        }
    }

    private Domain getActiveDomain(Long domainId) {
        if (domainId == null) {
            throw new IllegalArgumentException(
                    "Please select an academic domain."
            );
        }

        return domains.findById(domainId)
                .filter(Domain::isActive)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Please select a valid active domain."
                        )
                );
    }

    // ==========================================
    // STORE PHOTOGRAPH
    // ==========================================

    private String storePhoto(MultipartFile photo) {

        if (photo.getSize() > MAX_PHOTO_SIZE) {
            throw new IllegalArgumentException(
                    "Photograph must be 5 MB or smaller."
            );
        }

        String contentType = photo.getContentType();

        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new IllegalArgumentException(
                    "Photograph must be JPEG, PNG or WebP."
            );
        }

        try {
            Path directory = uploadRoot.resolve("students").normalize();
            Files.createDirectories(directory);

            String extension = switch (contentType) {
                case "image/jpeg" -> ".jpg";
                case "image/png" -> ".png";
                default -> ".webp";
            };

            String filename = UUID.randomUUID() + extension;
            Path target = directory.resolve(filename).normalize();

            if (!target.startsWith(directory)) {
                throw new IllegalArgumentException(
                        "Invalid photograph file path."
                );
            }

            try (var input = photo.getInputStream()) {
                Files.copy(
                        input,
                        target,
                        StandardCopyOption.REPLACE_EXISTING
                );
            }

            return "students/" + filename;

        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Unable to save student photograph.",
                    ex
            );
        }
    }

    // ==========================================
    // SAFE PHOTO DELETION
    // ==========================================

    private void deletePhoto(String relativePath) {
        if (relativePath == null) {
            return;
        }

        try {
            Path target = uploadRoot.resolve(relativePath).normalize();

            if (target.startsWith(uploadRoot)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
            // Do not hide the original error.
        }
    }

    // ==========================================
    // CLEAN NEW PHOTO IF TRANSACTION ROLLS BACK
    // ==========================================

    private void deletePhotoAfterRollback(String photoPath) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status != STATUS_COMMITTED) {
                            deletePhoto(photoPath);
                        }
                    }
                }
        );
    }

    // ==========================================
    // DELETE OLD PHOTO AFTER SUCCESSFUL UPDATE
    // ==========================================

    private void schedulePhotoCleanup(
            String oldPhotoPath,
            String newPhotoPath
    ) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {
                        if (oldPhotoPath != null && newPhotoPath != null) {
                            deletePhoto(oldPhotoPath);
                        }
                    }

                    @Override
                    public void afterCompletion(int status) {
                        if (status != STATUS_COMMITTED && newPhotoPath != null) {
                            deletePhoto(newPhotoPath);
                        }
                    }
                }
        );
    }
}
