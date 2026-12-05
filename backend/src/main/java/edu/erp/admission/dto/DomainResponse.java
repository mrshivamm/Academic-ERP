package edu.erp.admission.dto;
import edu.erp.admission.model.Domain;
public record DomainResponse(Long id, String code, String name) {
    public static DomainResponse from(Domain d) { return new DomainResponse(d.getId(), d.getCode(), d.getName()); }
}
