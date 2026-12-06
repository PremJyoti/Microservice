package com.mircro.Mirco1.Entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Table(name="hostel")
public class Hostel {


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int hostelID;

    private String hostelName;

    private int studentId;

}
