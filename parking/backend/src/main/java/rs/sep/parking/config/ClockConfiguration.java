package rs.sep.parking.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ClockConfiguration {

    /** Sva poslovna pravila (radno vreme naplate, obracun cene) racunaju se po lokalnom vremenu parking sistema. */
    @Bean
    Clock parkingClock() {
        return Clock.system(ZoneId.of("Europe/Belgrade"));
    }
}
