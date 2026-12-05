
package edu.erp.admission.repository;

import edu.erp.admission.model.Student;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {

    // Checks active AND inactive records.
    // This prevents an inactive student's email from being registered again.
    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"domain"})
    Optional<Student> findByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"domain"})
    Optional<Student> findByIdAndActiveTrue(Long id);

    @EntityGraph(attributePaths = {"domain"})
    List<Student> findAllByActiveTrueOrderByAdmittedAtDesc();

    @EntityGraph(attributePaths = {"domain"})
    List<Student> findAllByActiveFalseOrderByAdmittedAtDesc();

    // Admin table: returns both active and inactive students.
    @EntityGraph(attributePaths = {"domain"})
    List<Student> findAllByOrderByAdmittedAtDesc();
}
