package ch.reinhard.cashcontrol.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "cashcontrol.import.aktiv", havingValue = "true")
public class SchedulingConfig {
}
