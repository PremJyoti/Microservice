package com.cicd.demo.ci_cd.enitity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "hostel_replica")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class Hostel {

    @Id
    private int hostelID;

    private String hostelName;

    private int studentId;

}
