package com.efss.dungchung;

import org.springframework.amqp.core.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình Exchange, Queue và Dead Letter Queue (DLQ) cho RabbitMQ khi bật tích hợp hàng đợi.
 */
@Configuration
@ConditionalOnProperty(name = "efss.rabbitmq.enabled", havingValue = "true")
public class CauHinhRabbitMq {
    public static final String TRAO_DOI_SU_KIEN_EFSS = "efss.events.exchange";
    public static final String TRAO_DOI_LOI_EFSS = "efss.dlx.exchange";
    public static final String HANG_DOI_MUA_HANG = "efss.purchase.queue";
    public static final String HANG_DOI_LOI_MUA_HANG = "efss.purchase.dlq";
    public static final String HANG_DOI_OUTBOX = "efss.outbox.queue";
    public static final String HANG_DOI_LOI_OUTBOX = "efss.outbox.dlq";

    @Bean
    public TopicExchange traoDoiSuKienEfss() {
        return new TopicExchange(TRAO_DOI_SU_KIEN_EFSS, true, false);
    }

    @Bean
    public DirectExchange traoDoiTinNhanLoi() {
        return new DirectExchange(TRAO_DOI_LOI_EFSS, true, false);
    }

    @Bean
    public Queue hangDoiMuaHang() {
        return QueueBuilder.durable(HANG_DOI_MUA_HANG)
                .withArgument("x-dead-letter-exchange", TRAO_DOI_LOI_EFSS)
                .withArgument("x-dead-letter-routing-key", HANG_DOI_LOI_MUA_HANG)
                .build();
    }

    @Bean
    public Queue hangDoiLoiMuaHang() {
        return QueueBuilder.durable(HANG_DOI_LOI_MUA_HANG).build();
    }

    @Bean
    public Queue hangDoiOutbox() {
        return QueueBuilder.durable(HANG_DOI_OUTBOX)
                .withArgument("x-dead-letter-exchange", TRAO_DOI_LOI_EFSS)
                .withArgument("x-dead-letter-routing-key", HANG_DOI_LOI_OUTBOX)
                .build();
    }

    @Bean
    public Queue hangDoiLoiOutbox() {
        return QueueBuilder.durable(HANG_DOI_LOI_OUTBOX).build();
    }

    @Bean
    public Binding lienKetMuaHang() {
        return BindingBuilder.bind(hangDoiMuaHang()).to(traoDoiSuKienEfss()).with("purchase.request");
    }

    @Bean
    public Binding lienKetLoiMuaHang() {
        return BindingBuilder.bind(hangDoiLoiMuaHang()).to(traoDoiTinNhanLoi()).with(HANG_DOI_LOI_MUA_HANG);
    }

    @Bean
    public Binding lienKetOutbox() {
        return BindingBuilder.bind(hangDoiOutbox()).to(traoDoiSuKienEfss()).with("outbox.#");
    }

    @Bean
    public Binding lienKetLoiOutbox() {
        return BindingBuilder.bind(hangDoiLoiOutbox()).to(traoDoiTinNhanLoi()).with(HANG_DOI_LOI_OUTBOX);
    }
}
