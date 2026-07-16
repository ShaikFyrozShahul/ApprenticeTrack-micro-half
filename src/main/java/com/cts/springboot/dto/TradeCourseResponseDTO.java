package com.cts.springboot.dto;

import com.cts.springboot.model.TradeCourse.QualificationLevel;
import com.cts.springboot.model.TradeCourse.Status;

public class TradeCourseResponseDTO {
    private Long courseID;
    private String courseName;
    private String tradeCode;
    private String sector;
    private Integer durationWeeks;
    private Integer classroomWeeks;
    private Integer ojtWeeks;
    private QualificationLevel qualificationLevel;
    private Status status;

    public TradeCourseResponseDTO() {}
    public Long getCourseID() { return courseID; }
    public String getCourseName() { return courseName; }
    public String getTradeCode() { return tradeCode; }
    public String getSector() { return sector; }
    public Integer getDurationWeeks() { return durationWeeks; }
    public Integer getClassroomWeeks() { return classroomWeeks; }
    public Integer getOjtWeeks() { return ojtWeeks; }
    public QualificationLevel getQualificationLevel() { return qualificationLevel; }
    public Status getStatus() { return status; }
    public void setCourseID(Long v) { this.courseID = v; }
    public void setCourseName(String v) { this.courseName = v; }
    public void setTradeCode(String v) { this.tradeCode = v; }
    public void setSector(String v) { this.sector = v; }
    public void setDurationWeeks(Integer v) { this.durationWeeks = v; }
    public void setClassroomWeeks(Integer v) { this.classroomWeeks = v; }
    public void setOjtWeeks(Integer v) { this.ojtWeeks = v; }
    public void setQualificationLevel(QualificationLevel v) { this.qualificationLevel = v; }
    public void setStatus(Status v) { this.status = v; }

    public static Builder builder() { return new Builder(); }
    public static class Builder {
        private Long courseID;
        private String courseName;
        private String tradeCode;
        private String sector;
        private Integer durationWeeks;
        private Integer classroomWeeks;
        private Integer ojtWeeks;
        private QualificationLevel qualificationLevel;
        private Status status;
        public Builder courseID(Long v) { this.courseID = v; return this; }
        public Builder courseName(String v) { this.courseName = v; return this; }
        public Builder tradeCode(String v) { this.tradeCode = v; return this; }
        public Builder sector(String v) { this.sector = v; return this; }
        public Builder durationWeeks(Integer v) { this.durationWeeks = v; return this; }
        public Builder classroomWeeks(Integer v) { this.classroomWeeks = v; return this; }
        public Builder ojtWeeks(Integer v) { this.ojtWeeks = v; return this; }
        public Builder qualificationLevel(QualificationLevel v) { this.qualificationLevel = v; return this; }
        public Builder status(Status v) { this.status = v; return this; }
        public TradeCourseResponseDTO build() {
            TradeCourseResponseDTO d = new TradeCourseResponseDTO();
            d.courseID = courseID; d.courseName = courseName; d.tradeCode = tradeCode;
            d.sector = sector; d.durationWeeks = durationWeeks; d.classroomWeeks = classroomWeeks;
            d.ojtWeeks = ojtWeeks; d.qualificationLevel = qualificationLevel; d.status = status;
            return d;
        }
    }
}
