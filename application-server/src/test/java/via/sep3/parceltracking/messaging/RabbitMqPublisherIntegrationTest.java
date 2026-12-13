package via.sep3.parceltracking.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(
    named = "RUN_RABBITMQ_TESTS",
    matches = "true"
)
class RabbitMqPublisherIntegrationTest {

  @Test
  void publishesPersistentJsonWithBrokerConfirmation() throws Exception {
    CachingConnectionFactory connection =
        new CachingConnectionFactory("localhost", 5673);

    connection.setUsername("parcel_dev");
    connection.setPassword("parcel_dev_local");

    // Test messages stay separate from the application's virtual host.
    connection.setVirtualHost("publisher-test");
    connection.setPublisherConfirmType(
        CachingConnectionFactory.ConfirmType.CORRELATED
    );
    connection.setPublisherReturns(true);

    try {
      RabbitTemplate template = new RabbitTemplate(connection);
      template.setMandatory(true);
      template.setMessageConverter(new JacksonJsonMessageConverter());

      RabbitAdmin admin = new RabbitAdmin(connection);
      TopicExchange exchange = new TopicExchange("shipment.events", true, false);

      // Each run gets its own temporary queue.
      Queue queue = new Queue(
          "publisher-test." + UUID.randomUUID(),
          false,
          true,
          true
      );

      admin.declareExchange(exchange);
      admin.declareQueue(queue);
      admin.declareBinding(
          BindingBuilder.bind(queue)
              .to(exchange)
              .with("shipment.status.*")
      );

      Instant occurredAt = Instant.parse("2026-12-09T12:00:00Z");
      ShipmentStatusChangedEvent event = ShipmentStatusChangedEvent.create(
          occurredAt,
          123,
          42,
          "publisher-test-tracking",
          7,
          "OUT_FOR_DELIVERY",
          "DELIVERED"
      );

      RabbitMqPublisher publisher = new RabbitMqPublisher(template);

      assertTrue(
          publisher.publishStatusChanged(event),
          "The broker should confirm a routed publication"
      );

      Message received = template.receive(queue.getName(), 5000);
      assertNotNull(received, "The event should reach the queue");

      assertEquals(
          MessageDeliveryMode.PERSISTENT,
          received.getMessageProperties().getReceivedDeliveryMode()
      );
      assertEquals(
          "application/json",
          received.getMessageProperties().getContentType()
      );
      assertEquals(
          event.eventId().toString(),
          received.getMessageProperties().getMessageId()
      );

      var json = new JsonMapper().readTree(received.getBody());

      assertEquals(event.eventId().toString(), json.path("eventId").asText());
      assertEquals("ShipmentStatusChanged", json.path("eventType").asText());
      assertEquals(1, json.path("eventVersion").asInt());
      assertEquals(
          occurredAt,
          Instant.parse(json.path("occurredAt").asText())
      );

      var payload = json.path("payload");
      assertEquals(123, payload.path("trackingEventId").asInt());
      assertEquals(42, payload.path("shipmentId").asInt());
      assertEquals(7, payload.path("customerId").asInt());
      assertEquals(
          "publisher-test-tracking",
          payload.path("trackingNumber").asText()
      );
      assertEquals("OUT_FOR_DELIVERY", payload.path("oldStatus").asText());
      assertEquals("DELIVERED", payload.path("newStatus").asText());
    } finally {
      // Closing the connection also removes its exclusive test queue.
      connection.destroy();
    }
  }
}