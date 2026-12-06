package com.cicd.demo.ci_cd.config;

import com.cicd.demo.ci_cd.event.HostelEvent;
import com.cicd.demo.ci_cd.event.StudentEvent;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${spring.kafka.consumer.group-id}")
    private String groupId;

    @Value("${app.kafka.topics.hostel-events}")
    private String hostelEventsTopic;

    @Value("${app.kafka.topics.student-events}")
    private String studentEventsTopic;

    @Bean
    public NewTopic hostelEventsTopic() {
        return TopicBuilder.name(hostelEventsTopic).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic hostelEventsDltTopic() {
        return TopicBuilder.name(hostelEventsTopic + ".DLT").partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic studentEventsTopic() {
        return TopicBuilder.name(studentEventsTopic).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic studentEventsDltTopic() {
        return TopicBuilder.name(studentEventsTopic + ".DLT").partitions(1).replicas(1).build();
    }

    @Bean
    public ProducerFactory<String, StudentEvent> studentEventProducerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        props.put(JsonSerializer.ADD_TYPE_INFO_HEADERS, false);
        return new DefaultKafkaProducerFactory<>(props);
    }

    @Bean
    public KafkaTemplate<String, StudentEvent> studentEventKafkaTemplate() {
        return new KafkaTemplate<>(studentEventProducerFactory());
    }

    @Bean
    public KafkaTemplate<String, Object> dltKafkaTemplate() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        JsonSerializer<Object> jsonSerializer = new JsonSerializer<>();
        jsonSerializer.setAddTypeInfo(false);
        DelegatingByTypeSerializer valueSerializer = new DelegatingByTypeSerializer(
                Map.of(byte[].class, new ByteArraySerializer(), Object.class, jsonSerializer));
        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(props, new StringSerializer(), valueSerializer));
    }

    @Bean
    public ConsumerFactory<String, HostelEvent> hostelEventConsumerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        JsonDeserializer<HostelEvent> jsonDeserializer = new JsonDeserializer<>(HostelEvent.class, false);
        jsonDeserializer.addTrustedPackages("*");
        ErrorHandlingDeserializer<HostelEvent> valueDeserializer = new ErrorHandlingDeserializer<>(jsonDeserializer);

        return new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), valueDeserializer);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, HostelEvent> hostelEventListenerContainerFactory(
            KafkaTemplate<String, Object> dltKafkaTemplate) {
        ConcurrentKafkaListenerContainerFactory<String, HostelEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(hostelEventConsumerFactory());

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                new DeadLetterPublishingRecoverer(dltKafkaTemplate),
                new FixedBackOff(1000L, 2));
        factory.setCommonErrorHandler(errorHandler);
        return factory;
    }
}
