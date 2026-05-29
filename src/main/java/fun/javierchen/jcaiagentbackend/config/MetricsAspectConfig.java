package fun.javierchen.jcaiagentbackend.config;

import io.micrometer.core.annotation.Timed;
import io.micrometer.core.aop.TimedAspect;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 启用 {@link Timed} 注解支持
 * <p>
 * 使用方式：在方法上添加 @Timed(value = "xxx", description = "...") 即可自动记录耗时
 */
@Configuration
public class MetricsAspectConfig {

    @Bean
    public TimedAspect timedAspect(MeterRegistry registry) {
        return new TimedAspect(registry);
    }
}
