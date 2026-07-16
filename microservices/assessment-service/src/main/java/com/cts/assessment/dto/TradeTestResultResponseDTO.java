package com.cts.assessment.dto;

import java.time.LocalDate;
import java.util.List;

import com.cts.assessment.entity.TradeTestResult.OverallOutcome;
import com.cts.assessment.entity.TradeTestResult.Status;

public class TradeTestResultResponseDTO {

    private Long finalResultID, testID, traineeID, courseID;
    private String traineeName, courseName;
    private OverallOutcome overallOutcome;
    private Boolean reassessmentRequired;
    private LocalDate publishedDate;
    private Status status;
    /** Unit-wise CompetencyResult breakdown; populated by the detail endpoint. */
    private List<CompetencyResultResponseDTO> unitWiseBreakdown;

    public TradeTestResultResponseDTO() {}

    public Long getFinalResultID() { return finalResultID; }
    public Long getTestID() { return testID; }
    public Long getTraineeID() { return traineeID; }
    public Long getCourseID() { return courseID; }
    public String getTraineeName() { return traineeName; }
    public String getCourseName() { return courseName; }
    public OverallOutcome getOverallOutcome() { return overallOutcome; }
    public Boolean getReassessmentRequired() { return reassessmentRequired; }
    public LocalDate getPublishedDate() { return publishedDate; }
    public Status getStatus() { return status; }
    public List<CompetencyResultResponseDTO> getUnitWiseBreakdown() { return unitWiseBreakdown; }

    public void setFinalResultID(Long v) { this.finalResultID = v; }
    public void setTestID(Long v) { this.testID = v; }
    public void setTraineeID(Long v) { this.traineeID = v; }
    public void setCourseID(Long v) { this.courseID = v; }
    public void setTraineeName(String v) { this.traineeName = v; }
    public void setCourseName(String v) { this.courseName = v; }
    public void setOverallOutcome(OverallOutcome v) { this.overallOutcome = v; }
    public void setReassessmentRequired(Boolean v) { this.reassessmentRequired = v; }
    public void setPublishedDate(LocalDate v) { this.publishedDate = v; }
    public void setStatus(Status v) { this.status = v; }
    public void setUnitWiseBreakdown(List<CompetencyResultResponseDTO> v) { this.unitWiseBreakdown = v; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private Long finalResultID, testID, traineeID, courseID;
        private String traineeName, courseName;
        private OverallOutcome overallOutcome;
        private Boolean reassessmentRequired;
        private LocalDate publishedDate;
        private Status status;
        private List<CompetencyResultResponseDTO> unitWiseBreakdown;

        public Builder finalResultID(Long v) { this.finalResultID = v; return this; }
        public Builder testID(Long v) { this.testID = v; return this; }
        public Builder traineeID(Long v) { this.traineeID = v; return this; }
        public Builder courseID(Long v) { this.courseID = v; return this; }
        public Builder traineeName(String v) { this.traineeName = v; return this; }
        public Builder courseName(String v) { this.courseName = v; return this; }
        public Builder overallOutcome(OverallOutcome v) { this.overallOutcome = v; return this; }
        public Builder reassessmentRequired(Boolean v) { this.reassessmentRequired = v; return this; }
        public Builder publishedDate(LocalDate v) { this.publishedDate = v; return this; }
        public Builder status(Status v) { this.status = v; return this; }
        public Builder unitWiseBreakdown(List<CompetencyResultResponseDTO> v) { this.unitWiseBreakdown = v; return this; }

        public TradeTestResultResponseDTO build() {
            TradeTestResultResponseDTO d = new TradeTestResultResponseDTO();
            d.finalResultID = finalResultID; d.testID = testID; d.traineeID = traineeID;
            d.courseID = courseID; d.traineeName = traineeName; d.courseName = courseName;
            d.overallOutcome = overallOutcome; d.reassessmentRequired = reassessmentRequired;
            d.publishedDate = publishedDate; d.status = status; d.unitWiseBreakdown = unitWiseBreakdown;
            return d;
        }
    }
}
