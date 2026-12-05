package edu.erp.admission.model;

import jakarta.persistence.*;

@Entity
@Table(name = "domains", uniqueConstraints = @UniqueConstraint(columnNames = "code"))
public class Domain {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 12)
    private String code;
    @Column(nullable = false, unique = true, length = 100)
    private String name;
    @Column(nullable = false, length = 5)
    private String rollPrefix;
    @Column(nullable = false)
    private boolean active = true;

    protected Domain() {}
    public Domain(String code, String name, String rollPrefix) {
        this.code = code; this.name = name; this.rollPrefix = rollPrefix; this.active = true;
    }
    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getRollPrefix() { return rollPrefix; }
    public boolean isActive() { return active; }
}
