package com.cts.assessment.client.dto;

/** Lightweight view of a training-service {@code Trainee}. */
public class TraineeContract {

    private Long traineeID;
    private String name;

    public TraineeContract() {}

    public Long getTraineeID() { return traineeID; }
    public void setTraineeID(Long traineeID) { this.traineeID = traineeID; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}