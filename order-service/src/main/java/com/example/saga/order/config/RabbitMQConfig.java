package com.example.saga.order.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // Exchange
    public static final String SAGA_EXCHANGE = "saga.exchange";
    
    // Queues
    public static final String ORDER_QUEUE = "order.queue";
    public static final String PAYMENT_QUEUE = "payment.queue";
    public static final String INVENTORY_QUEUE = "inventory.queue";
    
    // Routing Keys
    public static final String ORDER_CREATED_KEY = "order.created";
    public static final String PAYMENT_COMPLETED_KEY = "payment.completed";
    public static final String PAYMENT_FAILED_KEY = "payment.failed";
    public static final String PAYMENT_REFUNDED_KEY = "payment.refunded";
    public static final String INVENTORY_RESERVED_KEY = "inventory.reserved";
    public static final String INVENTORY_FAILED_KEY = "inventory.failed";
    public static final String SAGA_COMPLETED_KEY = "saga.completed";

    @Bean
    public TopicExchange sagaExchange() {
        return new TopicExchange(SAGA_EXCHANGE);
    }

    @Bean
    public Queue orderQueue() {
        return QueueBuilder.durable(ORDER_QUEUE).build();
    }

    @Bean
    public Queue paymentQueue() {
        return QueueBuilder.durable(PAYMENT_QUEUE).build();
    }

    @Bean
    public Queue inventoryQueue() {
        return QueueBuilder.durable(INVENTORY_QUEUE).build();
    }

    // Bindings for Order Service - listens for saga completion and failures
    @Bean
    public Binding orderSagaCompletedBinding(Queue orderQueue, TopicExchange sagaExchange) {
        return BindingBuilder.bind(orderQueue).to(sagaExchange).with(SAGA_COMPLETED_KEY);
    }

    @Bean
    public Binding orderPaymentFailedBinding(Queue orderQueue, TopicExchange sagaExchange) {
        return BindingBuilder.bind(orderQueue).to(sagaExchange).with(PAYMENT_FAILED_KEY);
    }

    @Bean
    public Binding orderPaymentRefundedBinding(Queue orderQueue, TopicExchange sagaExchange) {
        return BindingBuilder.bind(orderQueue).to(sagaExchange).with(PAYMENT_REFUNDED_KEY);
    }

    // Bindings for Payment Service - listens for order created and inventory failed
    @Bean
    public Binding paymentOrderCreatedBinding(Queue paymentQueue, TopicExchange sagaExchange) {
        return BindingBuilder.bind(paymentQueue).to(sagaExchange).with(ORDER_CREATED_KEY);
    }

    @Bean
    public Binding paymentInventoryFailedBinding(Queue paymentQueue, TopicExchange sagaExchange) {
        return BindingBuilder.bind(paymentQueue).to(sagaExchange).with(INVENTORY_FAILED_KEY);
    }

    // Bindings for Inventory Service - listens for payment completed
    @Bean
    public Binding inventoryPaymentCompletedBinding(Queue inventoryQueue, TopicExchange sagaExchange) {
        return BindingBuilder.bind(inventoryQueue).to(sagaExchange).with(PAYMENT_COMPLETED_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(jsonMessageConverter());
        return rabbitTemplate;
    }
}
