package edu.erp.admission.model;

import jakarta.persistence.*;

@Entity
@Table(name = "roll_number_counters", uniqueConstraints = @UniqueConstraint(columnNames = "domain_id"))
public class RollNumberCounter {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(optional = false) @JoinColumn(name = "domain_id", nullable = false, unique = true)
    private Domain domain;
    @Column(nullable = false)
    private long nextValue;

    protected RollNumberCounter() {}
    public RollNumberCounter(Domain domain, long nextValue) { this.domain = domain; this.nextValue = nextValue; }
    public long takeAndAdvance() { return nextValue++; }
}
