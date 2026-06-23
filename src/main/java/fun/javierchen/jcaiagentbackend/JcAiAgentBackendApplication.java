package fun.javierchen.jcaiagentbackend;

import fun.javierchen.jcaiagentbackend.voice.config.VoiceProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableJpaAuditing
@EnableConfigurationProperties(VoiceProperties.class)
public class JcAiAgentBackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(JcAiAgentBackendApplication.class, args);
    }
}
