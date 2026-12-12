package via.sep3.parceltracking.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class RabbitMqPublisher implements IMessagePublisher {

  private static final Logger log =
      LoggerFactory.getLogger(RabbitMqPublisher.class);

  private static final String EXCHANGE = "shipment.events";
  private static final String ROUTING_KEY = "shipment.status.changed";

  // One initial attempt, followed by at most three retries.
  private static final int MAX_ATTEMPTS = 4;
  private static final long CONFIRM_TIMEOUT_SECONDS = 5;

  private final RabbitTemplate rabbitTemplate;

  public RabbitMqPublisher(RabbitTemplate rabbitTemplate) {
    this.rabbitTemplate = rabbitTemplate;
  }

  @Override
  public boolean publishStatusChanged(ShipmentStatusChangedEvent event) {
    Objects.requireNonNull(event, "Event is required");

    for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
      // Each attempt has separate confirmation tracking.
      // The eventId inside the message stays unchanged for deduplication.
      CorrelationData correlation = new CorrelationData(
          event.eventId() + "-attempt-" + attempt
      );

      try {
        rabbitTemplate.convertAndSend(
            EXCHANGE,
            ROUTING_KEY,
            event,
            message -> {
              message.getMessageProperties()
                  .setDeliveryMode(MessageDeliveryMode.PERSISTENT);
              message.getMessageProperties()
                  .setMessageId(event.eventId().toString());
              return message;
            },
            correlation
        );

        CorrelationData.Confirm confirm = correlation.getFuture()
            .get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);

        // A broker acknowledgement alone does not prove routing.
        // Mandatory publishing returns messages with no matching queue.
        if (confirm.ack() && correlation.getReturned() == null) {
          log.info("Published shipment event {}", event.eventId());
          return true;
        }

        log.warn(
            "Event {} attempt {} was rejected or returned: {}",
            event.eventId(),
            attempt,
            confirm.reason()
        );
      } catch (InterruptedException exception) {
        Thread.currentThread().interrupt();
        log.warn("Publication interrupted for event {}", event.eventId());
        return false;
      } catch (AmqpException | ExecutionException | TimeoutException exception) {
        log.warn(
            "Event {} attempt {} failed: {}",
            event.eventId(),
            attempt,
            exception.getMessage()
        );
      }

      if (attempt < MAX_ATTEMPTS) {
        try {
          // Retry after 500 ms, then 1 second, then 2 seconds.
          Thread.sleep(500L << (attempt - 1));
        } catch (InterruptedException exception) {
          Thread.currentThread().interrupt();
          return false;
        }
      }
    }

    // Publishing cannot undo the database change already committed.
    log.error(
        "Event {} could not be confirmed after {} attempts. "
            + "The status remains saved; notification may be missing. "
            + "An unconfirmed attempt may also have reached the broker.",
        event.eventId(),
        MAX_ATTEMPTS
    );

    return false;
  }
}