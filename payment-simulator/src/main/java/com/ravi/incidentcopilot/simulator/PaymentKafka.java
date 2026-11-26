package com.ravi.incidentcopilot.simulator;

import static com.ravi.incidentcopilot.contracts.SimulatorContract.*;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
class PaymentKafka {
    @Bean NewTopic payments() { return topic(PAYMENT_TOPIC); }
    @Bean NewTopic paymentDeadLetters() { return topic(PAYMENT_DLT); }
    @Bean NewTopic paymentAlerts() { return topic(ALERTS); }

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }

    @Bean
    DefaultErrorHandler paymentErrors(PaymentWorkload payments) {
        return new DefaultErrorHandler((record, error) -> payments.deadLetter(record), new FixedBackOff(500, 2));
    }
}
