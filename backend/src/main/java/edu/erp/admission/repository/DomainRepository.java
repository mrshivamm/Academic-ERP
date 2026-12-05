package edu.erp.admission.repository;
import edu.erp.admission.model.Domain;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface DomainRepository extends JpaRepository<Domain, Long> {
    List<Domain> findByActiveTrueOrderByNameAsc();
}
