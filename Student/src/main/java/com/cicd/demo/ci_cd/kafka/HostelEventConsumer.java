package com.cicd.demo.ci_cd.kafka;

import com.cicd.demo.ci_cd.enitity.Hostel;
import com.cicd.demo.ci_cd.event.EventType;
import com.cicd.demo.ci_cd.event.HostelEvent;
import com.cicd.demo.ci_cd.repo.HostelReplicaRepo;
import com.cicd.demo.ci_cd.repo.StudentRepo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HostelEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(HostelEventConsumer.class);

    private final HostelReplicaRepo hostelReplicaRepo;
    private final StudentRepo studentRepo;

    public HostelEventConsumer(HostelReplicaRepo hostelReplicaRepo, StudentRepo studentRepo) {
        this.hostelReplicaRepo = hostelReplicaRepo;
        this.studentRepo = studentRepo;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.hostel-events}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "hostelEventListenerContainerFactory"
    )
    @Transactional
    public void consume(HostelEvent event) {
        log.info("Received {} event for hostelId={} studentId={}",
                event.getEventType(), event.getHostelID(), event.getStudentId());

        if (event.getEventType() == EventType.DELETED) {
            if (hostelReplicaRepo.existsById(event.getHostelID())) {
                hostelReplicaRepo.deleteById(event.getHostelID());
            }
            studentRepo.findById(event.getStudentId()).ifPresent(student -> {
                if (student.getHostelId() == event.getHostelID()) {
                    student.setHostelId(0);
                    studentRepo.save(student);
                }
            });
            return;
        }

        Hostel replica = hostelReplicaRepo.findById(event.getHostelID()).orElseGet(Hostel::new);
        replica.setHostelID(event.getHostelID());
        replica.setHostelName(event.getHostelName());
        replica.setStudentId(event.getStudentId());
        hostelReplicaRepo.save(replica);

        studentRepo.findById(event.getStudentId()).ifPresent(student -> {
            if (student.getHostelId() != event.getHostelID()) {
                student.setHostelId(event.getHostelID());
                studentRepo.save(student);
            }
        });
    }
}
