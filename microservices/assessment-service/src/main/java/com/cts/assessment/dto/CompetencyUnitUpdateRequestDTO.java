package com.cts.assessment.dto;

import com.cts.assessment.entity.CompetencyUnit.AssessmentMethod;
import com.cts.assessment.entity.CompetencyUnit.Status;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class CompetencyUnitUpdateRequestDTO {
    @NotBlank(message = "Unit name is required") private String unitName;
    @NotBlank(message = "Unit code is required") private String unitCode;
    private String performanceCriteria;
    private String evidenceRequired;
    @NotNull(message = "Assessment method is required") private AssessmentMethod assessmentMethod;
    @NotNull(message = "Status is required") private Status status;

    public CompetencyUnitUpdateRequestDTO() {}
    public String getUnitName() { return unitName; }
    public String getUnitCode() { return unitCode; }
    public String getPerformanceCriteria() { return performanceCriteria; }
    public String getEvidenceRequired() { return evidenceRequired; }
    public AssessmentMethod getAssessmentMethod() { return assessmentMethod; }
    public Status getStatus() { return status; }
    public void setUnitName(String v) { this.unitName = v; }
    public void setUnitCode(String v) { this.unitCode = v; }
    public void setPerformanceCriteria(String v) { this.performanceCriteria = v; }
    public void setEvidenceRequired(String v) { this.evidenceRequired = v; }
    public void setAssessmentMethod(AssessmentMethod v) { this.assessmentMethod = v; }
    public void setStatus(Status v) { this.status = v; }
}
