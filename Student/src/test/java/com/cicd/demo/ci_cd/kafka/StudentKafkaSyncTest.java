package com.cicd.demo.ci_cd.kafka;

import com.cicd.demo.ci_cd.enitity.Hostel;
import com.cicd.demo.ci_cd.enitity.Student;
import com.cicd.demo.ci_cd.event.EventType;
import com.cicd.demo.ci_cd.event.HostelEvent;
import com.cicd.demo.ci_cd.event.StudentEvent;
import com.cicd.demo.ci_cd.repo.HostelReplicaRepo;
import com.cicd.demo.ci_cd.repo.StudentRepo;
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
class StudentKafkaSyncTest {

    @Mock
    private KafkaTemplate<String, StudentEvent> kafkaTemplate;

    @Mock
    private HostelReplicaRepo hostelReplicaRepo;

    @Mock
    private StudentRepo studentRepo;

    private StudentEventProducer producer;
    private HostelEventConsumer consumer;

    @BeforeEach
    void setUp() {
        producer = new StudentEventProducer(kafkaTemplate);
        ReflectionTestUtils.setField(producer, "studentEventsTopic", "student-events");
        consumer = new HostelEventConsumer(hostelReplicaRepo, studentRepo);
    }

    @Test
    void publishSendsStudentEventKeyedByStudentId() {
        Student student = new Student(5, "Alice", 101, "alice@example.com", List.of("DSA"), 10, null);
        when(kafkaTemplate.send(eq("student-events"), eq("5"), any(StudentEvent.class)))
                .thenReturn(new CompletableFuture<>());

        producer.publish(EventType.UPDATED, student);

        ArgumentCaptor<StudentEvent> captor = ArgumentCaptor.forClass(StudentEvent.class);
        verify(kafkaTemplate).send(eq("student-events"), eq("5"), captor.capture());
        assertEquals(EventType.UPDATED, captor.getValue().getEventType());
        assertEquals(5, captor.getValue().getStudentId());
        assertEquals(10, captor.getValue().getHostelId());
    }

    @Test
    void consumeCreatedHostelUpsertsReplicaAndUpdatesStudentHostelId() {
        Student student = new Student(5, "Alice", 101, "alice@example.com", List.of("DSA"), 0, null);
        when(hostelReplicaRepo.findById(10)).thenReturn(Optional.empty());
        when(studentRepo.findById(5)).thenReturn(Optional.of(student));

        HostelEvent event = new HostelEvent(EventType.CREATED, 10, "Sunrise Hostel", 5);
        consumer.consume(event);

        ArgumentCaptor<Hostel> replicaCaptor = ArgumentCaptor.forClass(Hostel.class);
        verify(hostelReplicaRepo).save(replicaCaptor.capture());
        assertEquals(10, replicaCaptor.getValue().getHostelID());
        assertEquals("Sunrise Hostel", replicaCaptor.getValue().getHostelName());
        assertEquals(5, replicaCaptor.getValue().getStudentId());
        assertEquals(10, student.getHostelId());
        verify(studentRepo).save(student);
    }

    @Test
    void consumeDeletedHostelRemovesReplicaAndResetsStudentHostelId() {
        Student student = new Student(5, "Alice", 101, "alice@example.com", List.of("DSA"), 10, null);
        when(hostelReplicaRepo.existsById(10)).thenReturn(true);
        when(studentRepo.findById(5)).thenReturn(Optional.of(student));

        HostelEvent event = new HostelEvent(EventType.DELETED, 10, "Sunrise Hostel", 5);
        consumer.consume(event);

        verify(hostelReplicaRepo).deleteById(10);
        assertEquals(0, student.getHostelId());
        verify(studentRepo).save(student);
    }
}
