package com.cts.springboot.dto;

import java.time.LocalDate;

import com.cts.springboot.model.Employer.Status;

public class EmployerResponseDTO {
    private Long employerID; private String companyName, industrySector, address, contactPerson;
    private Integer apprenticeshipCapacity; private LocalDate registrationDate; private Status status;

    public EmployerResponseDTO() {}
    public Long getEmployerID() { return employerID; }
    public String getCompanyName() { return companyName; }
    public String getIndustrySector() { return industrySector; }
    public String getAddress() { return address; }
    public String getContactPerson() { return contactPerson; }
    public Integer getApprenticeshipCapacity() { return apprenticeshipCapacity; }
    public LocalDate getRegistrationDate() { return registrationDate; }
    public Status getStatus() { return status; }
    public void setEmployerID(Long v) { this.employerID = v; }
    public void setCompanyName(String v) { this.companyName = v; }
    public void setIndustrySector(String v) { this.industrySector = v; }
    public void setAddress(String v) { this.address = v; }
    public void setContactPerson(String v) { this.contactPerson = v; }
    public void setApprenticeshipCapacity(Integer v) { this.apprenticeshipCapacity = v; }
    public void setRegistrationDate(LocalDate v) { this.registrationDate = v; }
    public void setStatus(Status v) { this.status = v; }

    public static Builder builder() { return new Builder(); }
    public static class Builder {
        private Long employerID; private String companyName, industrySector, address, contactPerson;
        private Integer apprenticeshipCapacity; private LocalDate registrationDate; private Status status;
        public Builder employerID(Long v) { this.employerID = v; return this; }
        public Builder companyName(String v) { this.companyName = v; return this; }
        public Builder industrySector(String v) { this.industrySector = v; return this; }
        public Builder address(String v) { this.address = v; return this; }
        public Builder contactPerson(String v) { this.contactPerson = v; return this; }
        public Builder apprenticeshipCapacity(Integer v) { this.apprenticeshipCapacity = v; return this; }
        public Builder registrationDate(LocalDate v) { this.registrationDate = v; return this; }
        public Builder status(Status v) { this.status = v; return this; }
        public EmployerResponseDTO build() {
            EmployerResponseDTO d = new EmployerResponseDTO();
            d.employerID=employerID; d.companyName=companyName; d.industrySector=industrySector;
            d.address=address; d.contactPerson=contactPerson;
            d.apprenticeshipCapacity=apprenticeshipCapacity;
            d.registrationDate=registrationDate; d.status=status; return d;
        }
    }
}