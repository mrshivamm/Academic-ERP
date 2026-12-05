package edu.erp.admission.repository;
import edu.erp.admission.model.RollNumberCounter;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
public interface RollNumberCounterRepository extends JpaRepository<RollNumberCounter, Long> {
    java.util.Optional<RollNumberCounter> findByDomainId(Long domainId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from RollNumberCounter c where c.domain.id = :domainId")
    Optional<RollNumberCounter> findLockedByDomainId(@Param("domainId") Long domainId);
}
