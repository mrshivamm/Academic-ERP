
package edu.erp.admission.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "students", uniqueConstraints = {
    @UniqueConstraint(columnNames = "roll_number"),
    @UniqueConstraint(columnNames = "email")
})
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "student_id")
    private Long id;

    @Column(name = "roll_number", nullable = false, unique = true, length = 20)
    private String rollNumber;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 80)
    private String lastName;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "photograph_path", length = 500)
    private String photographPath;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "domain_id", nullable = false)
    private Domain domain;

    @Column(name = "admission_year", nullable = false)
    private Integer admissionYear;

    @Column(name = "admitted_at", nullable = false)
    private Instant admittedAt = Instant.now();

    @Column(nullable = false)
    private boolean active = true;

    protected Student() {
    }

    public Student(
            String rollNumber,
            String firstName,
            String lastName,
            String email,
            String photographPath,
            Domain domain,
            Integer admissionYear
    ) {
        this.rollNumber = rollNumber;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.photographPath = photographPath;
        this.domain = domain;
        this.admissionYear = admissionYear;
        this.active = true;
    }

    public void updateDetails(
            String firstName,
            String lastName,
            String email,
            Domain domain
    ) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.domain = domain;
    }

    public void updatePhotograph(String photographPath) {
        this.photographPath = photographPath;
    }

    // One-way status change: Active -> Inactive.
    // There is deliberately no restore method.
    public void archive() {
        this.active = false;
    }

    public Long getId() {
        return id;
    }

    public String getRollNumber() {
        return rollNumber;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhotographPath() {
        return photographPath;
    }

    public Domain getDomain() {
        return domain;
    }

    public Integer getAdmissionYear() {
        return admissionYear;
    }

    public Instant getAdmittedAt() {
        return admittedAt;
    }

    public boolean isActive() {
        return active;
    }
}
