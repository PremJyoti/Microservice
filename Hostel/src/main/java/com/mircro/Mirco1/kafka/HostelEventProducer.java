package com.mircro.Mirco1.kafka;

import com.mircro.Mirco1.Entity.Hostel;
import com.mircro.Mirco1.event.EventType;
import com.mircro.Mirco1.event.HostelEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
public class HostelEventProducer {

    private static final Logger log = LoggerFactory.getLogger(HostelEventProducer.class);

    private final KafkaTemplate<String, HostelEvent> kafkaTemplate;

    @Value("${app.kafka.topics.hostel-events}")
    private String hostelEventsTopic;

    public HostelEventProducer(KafkaTemplate<String, HostelEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(EventType eventType, Hostel hostel) {
        HostelEvent event = new HostelEvent(
                eventType,
                hostel.getHostelID(),
                hostel.getHostelName(),
                hostel.getStudentId()
        );
        String key = String.valueOf(hostel.getStudentId());
        kafkaTemplate.send(hostelEventsTopic, key, event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish {} event for hostelId={}", eventType, hostel.getHostelID(), ex);
                    } else {
                        log.info("Published {} event for hostelId={} studentId={} to {}",
                                eventType, hostel.getHostelID(), hostel.getStudentId(), hostelEventsTopic);
                    }
                });
    }
}
