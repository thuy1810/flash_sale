package com.efss.shared;

import org.springframework.amqp.core.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "efss.rabbitmq.enabled", havingValue = "true")
public class RabbitMqConfig {
    public static final String EFSS_EXCHANGE = "efss.events.exchange";
    public static final String EFSS_DLX = "efss.dlx.exchange";
    public static final String PURCHASE_QUEUE = "efss.purchase.queue";
    public static final String PURCHASE_DLQ = "efss.purchase.dlq";
    public static final String OUTBOX_QUEUE = "efss.outbox.queue";
    public static final String OUTBOX_DLQ = "efss.outbox.dlq";

    @Bean
    public TopicExchange efssExchange() {
        return new TopicExchange(EFSS_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(EFSS_DLX, true, false);
    }

    @Bean
    public Queue purchaseQueue() {
        return QueueBuilder.durable(PURCHASE_QUEUE)
                .withArgument("x-dead-letter-exchange", EFSS_DLX)
                .withArgument("x-dead-letter-routing-key", PURCHASE_DLQ)
                .build();
    }

    @Bean
    public Queue purchaseDlq() {
        return QueueBuilder.durable(PURCHASE_DLQ).build();
    }

    @Bean
    public Queue outboxQueue() {
        return QueueBuilder.durable(OUTBOX_QUEUE)
                .withArgument("x-dead-letter-exchange", EFSS_DLX)
                .withArgument("x-dead-letter-routing-key", OUTBOX_DLQ)
                .build();
    }

    @Bean
    public Queue outboxDlq() {
        return QueueBuilder.durable(OUTBOX_DLQ).build();
    }

    @Bean
    public Binding purchaseBinding() {
        return BindingBuilder.bind(purchaseQueue()).to(efssExchange()).with("purchase.request");
    }

    @Bean
    public Binding purchaseDlqBinding() {
        return BindingBuilder.bind(purchaseDlq()).to(deadLetterExchange()).with(PURCHASE_DLQ);
    }

    @Bean
    public Binding outboxBinding() {
        return BindingBuilder.bind(outboxQueue()).to(efssExchange()).with("outbox.#");
    }

    @Bean
    public Binding outboxDlqBinding() {
        return BindingBuilder.bind(outboxDlq()).to(deadLetterExchange()).with(OUTBOX_DLQ);
    }
}
