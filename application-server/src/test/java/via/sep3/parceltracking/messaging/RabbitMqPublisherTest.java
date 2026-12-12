package via.sep3.parceltracking.messaging;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RabbitMqPublisherTest {

  @Test
  void returnsFalseAfterRetriesWhenMessageCannotBeRouted() {
    RabbitTemplate template = mock(RabbitTemplate.class);

    ShipmentStatusChangedEvent event = ShipmentStatusChangedEvent.create(
        Instant.parse("2026-12-09T12:00:00Z"),
        123,
        42,
        "test-tracking",
        7,
        "OUT_FOR_DELIVERY",
        "DELIVERED"
    );

    doAnswer(invocation -> {
      CorrelationData correlation = invocation.getArgument(4);

      // Simulate a broker accepting the publication but returning
      // the message because no queue matches its routing key.
      correlation.setReturned(new ReturnedMessage(
          new Message(new byte[0], new MessageProperties()),
          312,
          "NO_ROUTE",
          "shipment.events",
          "shipment.status.changed"
      ));

      correlation.getFuture().complete(
          new CorrelationData.Confirm(true, null)
      );

      return null;
    }).when(template).convertAndSend(
        anyString(),
        anyString(),
        any(Object.class),
        any(MessagePostProcessor.class),
        any(CorrelationData.class)
    );

    RabbitMqPublisher publisher = new RabbitMqPublisher(template);

    assertFalse(publisher.publishStatusChanged(event));

    // Initial attempt plus three retries, all using the same event.
    verify(template, times(4)).convertAndSend(
        eq("shipment.events"),
        eq("shipment.status.changed"),
        same(event),
        any(MessagePostProcessor.class),
        any(CorrelationData.class)
    );
  }
}
