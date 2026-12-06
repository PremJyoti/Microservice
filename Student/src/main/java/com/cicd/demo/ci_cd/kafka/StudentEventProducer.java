package com.cicd.demo.ci_cd.kafka;

import com.cicd.demo.ci_cd.enitity.Student;
import com.cicd.demo.ci_cd.event.EventType;
import com.cicd.demo.ci_cd.event.StudentEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class StudentEventProducer {

    private static final Logger log = LoggerFactory.getLogger(StudentEventProducer.class);

    private final KafkaTemplate<String, StudentEvent> kafkaTemplate;

    @Value("${app.kafka.topics.student-events}")
    private String studentEventsTopic;

    public StudentEventProducer(KafkaTemplate<String, StudentEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(EventType eventType, Student student) {
        StudentEvent event = new StudentEvent(
                eventType,
                student.getId(),
                student.getStudentName(),
                student.getStudentRollNumber(),
                student.getStudentEmail(),
                student.getHostelId()
        );
        String key = String.valueOf(student.getId());
        kafkaTemplate.send(studentEventsTopic, key, event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish {} event for studentId={}", eventType, student.getId(), ex);
                    } else {
                        log.info("Published {} event for studentId={} hostelId={} to {}",
                                eventType, student.getId(), student.getHostelId(), studentEventsTopic);
                    }
                });
    }
}
