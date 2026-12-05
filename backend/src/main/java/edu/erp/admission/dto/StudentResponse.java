
package edu.erp.admission.dto;

import edu.erp.admission.model.Student;
import java.time.Instant;

public record StudentResponse(
        Long id,
        String rollNumber,
        String firstName,
        String lastName,
        String email,
        String photographPath,
        Long domainId,
        String domainName,
        Integer admissionYear,
        Instant admittedAt,
        boolean active
) {
    public static StudentResponse from(Student student) {
        return new StudentResponse(
                student.getId(),
                student.getRollNumber(),
                student.getFirstName(),
                student.getLastName(),
                student.getEmail(),
                student.getPhotographPath(),
                student.getDomain().getId(),
                student.getDomain().getName(),
                student.getAdmissionYear(),
                student.getAdmittedAt(),
                student.isActive()
        );
    }
}
