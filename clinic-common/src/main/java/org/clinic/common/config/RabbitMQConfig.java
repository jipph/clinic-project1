package org.clinic.common.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    // 三个常量：队列名、交换机名、路由键
    public static final String PRESCRIPTION_QUEUE = "prescription.queue";
    public static final String PRESCRIPTION_EXCHANGE = "prescription.exchange";
    public static final String PRESCRIPTION_ROUTING_KEY = "prescription.routing";

    @Bean
    public Queue prescriptionQueue(){
        return new Queue(PRESCRIPTION_QUEUE,true);
    }

    @Bean
    public DirectExchange prescriptionExchange(){
        return new DirectExchange(PRESCRIPTION_EXCHANGE,true,false);
    }
    @Bean
    public Binding prescriptionBinding() {
        return BindingBuilder.bind(prescriptionQueue())
                .to(prescriptionExchange())
                .with(PRESCRIPTION_ROUTING_KEY);
    }
}
