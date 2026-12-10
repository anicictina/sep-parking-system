package rs.sep.psp.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Background jobs, e.g. the QR payment status check. Disabled with psp.scheduling.enabled=false (tests). */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "psp.scheduling.enabled", havingValue = "true", matchIfMissing = true)
class SchedulingConfiguration {
}
