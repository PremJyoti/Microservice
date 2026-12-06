package com.mircro.Mirco1.kafka;

import com.mircro.Mirco1.Entity.Hostel;
import com.mircro.Mirco1.HostelRepository.hostelRepository;
import com.mircro.Mirco1.event.EventType;
import com.mircro.Mirco1.event.StudentEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StudentEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(StudentEventConsumer.class);

    private final hostelRepository hostelRepository;
    private final HostelEventProducer hostelEventProducer;

    public StudentEventConsumer(hostelRepository hostelRepository, HostelEventProducer hostelEventProducer) {
        this.hostelRepository = hostelRepository;
        this.hostelEventProducer = hostelEventProducer;
    }

    @KafkaListener(
            topics = "${app.kafka.topics.student-events}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "studentEventListenerContainerFactory"
    )
    @Transactional
    public void consume(StudentEvent event) {
        log.info("Received {} event for studentId={} hostelId={}",
                event.getEventType(), event.getStudentId(), event.getHostelId());

        if (event.getEventType() == EventType.DELETED) {
            List<Hostel> assignedHostels = hostelRepository.findByStudentId(event.getStudentId());
            if (!assignedHostels.isEmpty()) {
                hostelRepository.deleteAll(assignedHostels);
                log.info("Deleted {} hostel record(s) for deleted studentId={}",
                        assignedHostels.size(), event.getStudentId());
            }
            return;
        }

        if ((event.getEventType() == EventType.CREATED || event.getEventType() == EventType.UPDATED)
                && event.getHostelId() > 0) {
            hostelRepository.findById(event.getHostelId()).ifPresent(hostel -> {
                if (hostel.getStudentId() != event.getStudentId()) {
                    hostel.setStudentId(event.getStudentId());
                    Hostel updated = hostelRepository.save(hostel);
                    hostelEventProducer.publish(EventType.UPDATED, updated);
                    log.info("Synced hostelId={} to studentId={}", updated.getHostelID(), updated.getStudentId());
                }
            });
        }
    }
}
