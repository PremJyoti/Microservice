package com.cicd.demo.ci_cd.repo;

import com.cicd.demo.ci_cd.enitity.Hostel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HostelReplicaRepo extends JpaRepository<Hostel, Integer> {

    List<Hostel> findByStudentId(int studentId);

    void deleteByStudentId(int studentId);
}
