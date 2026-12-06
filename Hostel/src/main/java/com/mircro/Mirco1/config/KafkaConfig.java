package com.mircro.Mirco1.config;

import com.mircro.Mirco1.event.HostelEvent;
import com.mircro.Mirco1.event.StudentEvent;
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
    public ProducerFactory<String, HostelEvent> hostelEventProducerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        props.put(JsonSerializer.ADD_TYPE_INFO_HEADERS, false);
        return new DefaultKafkaProducerFactory<>(props);
    }

    @Bean
    public KafkaTemplate<String, HostelEvent> hostelEventKafkaTemplate() {
        return new KafkaTemplate<>(hostelEventProducerFactory());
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
    public ConsumerFactory<String, StudentEvent> studentEventConsumerFactory() {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

        JsonDeserializer<StudentEvent> jsonDeserializer = new JsonDeserializer<>(StudentEvent.class, false);
        jsonDeserializer.addTrustedPackages("*");
        ErrorHandlingDeserializer<StudentEvent> valueDeserializer = new ErrorHandlingDeserializer<>(jsonDeserializer);

        return new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), valueDeserializer);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, StudentEvent> studentEventListenerContainerFactory(
            KafkaTemplate<String, Object> dltKafkaTemplate) {
        ConcurrentKafkaListenerContainerFactory<String, StudentEvent> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(studentEventConsumerFactory());

        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                new DeadLetterPublishingRecoverer(dltKafkaTemplate),
                new FixedBackOff(1000L, 2));
        factory.setCommonErrorHandler(errorHandler);
        return factory;
    }
}
