package com.dgb.cloudbox.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {
    // Constants avoid typos. The publisher and the consumer must use the SAME strings.
    public static final String EXCHANGE = "cloudbox.vm";
    public static final String QUEUE = "vm.provision.queue";
    public static final String ROUTING_KEY = "vm.provision";

    /**
     * The exchange: the router. Producers send here, never to the queue directly.
     * Args: name, durable=true (survives broker restart), autoDelete=false
     * (don't delete the exchange when the last queue unbinds).
     */
    @Bean
    DirectExchange vmExchange() { return new DirectExchange(EXCHANGE, true, false); }

    /**
     * The binding: the rule "messages arriving at EXCHANGE with routing key
     * ROUTING_KEY go to QUEUE". Without it, messages are silently dropped.
     * Spring injects the two beans above as method parameters.
     */
    @Bean
    Binding provisionBinding(Queue provisionQueue, DirectExchange vmExchange) {
        return BindingBuilder.bind(provisionQueue).to(vmExchange).with(ROUTING_KEY);
    }

    /**
     * The queue: the buffer where messages wait for a consumer.
     * durable() means the queue definition survives a restart.
     * (Messages additionally need to be persistent; Spring sends them as
     * persistent by default.)
     */
    @Bean
    Queue provisionQueue() { return QueueBuilder.durable(QUEUE).build(); }

    /**
     * Serialization: how a Java object becomes bytes on the wire.
     * Spring Boot detects a MessageConverter bean and plugs it into RabbitTemplate
     * (and later into the listener side), so both sides speak JSON. Without it,
     * you'd get Java serialization: unreadable in the UI and Java-only.
     */
    @Bean
    MessageConverter jsonConverter() { return new JacksonJsonMessageConverter(); }
}
