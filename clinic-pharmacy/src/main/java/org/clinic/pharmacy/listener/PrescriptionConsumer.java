package org.clinic.pharmacy.listener;

import org.clinic.common.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class PrescriptionConsumer {
    @RabbitListener(queues = RabbitMQConfig.PRESCRIPTION_QUEUE)
    public void handlePrescription(String prescriptionId) {
        System.out.println("💊 药房收到新处方通知：处方ID = " + prescriptionId);
    }
}
