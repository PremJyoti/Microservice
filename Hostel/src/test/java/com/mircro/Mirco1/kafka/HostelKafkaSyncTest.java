package com.mircro.Mirco1.kafka;

import com.mircro.Mirco1.Entity.Hostel;
import com.mircro.Mirco1.HostelRepository.hostelRepository;
import com.mircro.Mirco1.event.EventType;
import com.mircro.Mirco1.event.HostelEvent;
import com.mircro.Mirco1.event.StudentEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HostelKafkaSyncTest {

    @Mock
    private KafkaTemplate<String, HostelEvent> kafkaTemplate;

    @Mock
    private hostelRepository hostelRepository;

    private HostelEventProducer producer;
    private StudentEventConsumer consumer;

    @BeforeEach
    void setUp() {
        producer = new HostelEventProducer(kafkaTemplate);
        ReflectionTestUtils.setField(producer, "hostelEventsTopic", "hostel-events");
        consumer = new StudentEventConsumer(hostelRepository, producer);
    }

    @Test
    void publishSendsHostelEventKeyedByStudentId() {
        Hostel hostel = new Hostel(10, "Sunrise Hostel", 5);
        when(kafkaTemplate.send(eq("hostel-events"), eq("5"), any(HostelEvent.class)))
                .thenReturn(new CompletableFuture<>());

        producer.publish(EventType.CREATED, hostel);

        ArgumentCaptor<HostelEvent> captor = ArgumentCaptor.forClass(HostelEvent.class);
        verify(kafkaTemplate).send(eq("hostel-events"), eq("5"), captor.capture());
        assertEquals(EventType.CREATED, captor.getValue().getEventType());
        assertEquals(10, captor.getValue().getHostelID());
        assertEquals("Sunrise Hostel", captor.getValue().getHostelName());
        assertEquals(5, captor.getValue().getStudentId());
    }

    @Test
    void consumeDeletedStudentRemovesAssignedHostels() {
        List<Hostel> hostels = List.of(new Hostel(10, "Sunrise Hostel", 5));
        when(hostelRepository.findByStudentId(5)).thenReturn(hostels);

        StudentEvent event = new StudentEvent(EventType.DELETED, 5, "Alice", 101, "alice@example.com", 10);
        consumer.consume(event);

        verify(hostelRepository).deleteAll(hostels);
    }

    @Test
    void consumeUpdatedStudentSyncsHostelStudentIdAndPublishesUpdate() {
        Hostel existing = new Hostel(10, "Sunrise Hostel", 0);
        when(hostelRepository.findById(10)).thenReturn(Optional.of(existing));
        when(hostelRepository.save(any(Hostel.class))).thenAnswer(inv -> inv.getArgument(0));
        when(kafkaTemplate.send(eq("hostel-events"), eq("7"), any(HostelEvent.class)))
                .thenReturn(new CompletableFuture<>());

        StudentEvent event = new StudentEvent(EventType.UPDATED, 7, "Bob", 102, "bob@example.com", 10);
        consumer.consume(event);

        assertEquals(7, existing.getStudentId());
        verify(hostelRepository).save(existing);
        verify(kafkaTemplate).send(eq("hostel-events"), eq("7"), any(HostelEvent.class));
    }
}
