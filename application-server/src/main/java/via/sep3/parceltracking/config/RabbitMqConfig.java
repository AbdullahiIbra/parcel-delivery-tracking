package via.sep3.parceltracking.config;

import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

  // Spring applies this converter to the application's RabbitTemplate.
  @Bean
  public JacksonJsonMessageConverter rabbitJsonMessageConverter() {
    return new JacksonJsonMessageConverter();
  }
}