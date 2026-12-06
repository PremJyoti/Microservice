package com.cicd.demo.ci_cd.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class StudentEvent {
    private EventType eventType;
    private int studentId;
    private String studentName;
    private int studentRollNumber;
    private String studentEmail;
    private int hostelId;
}
