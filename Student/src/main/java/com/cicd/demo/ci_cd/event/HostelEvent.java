package com.cicd.demo.ci_cd.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class HostelEvent {
    private EventType eventType;
    private int hostelID;
    private String hostelName;
    private int studentId;
}
