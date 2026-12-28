package com.makerverse.platform.projects;

import tools.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import javax.sql.DataSource;
import java.time.Duration;
import java.util.UUID;

/** Paper wiring requires the separately enabled V1 studio configuration. */
@Configuration(proxyBeanMethods = false)
@Profile({"makerverse-disposable-e2e", "persistent-acceptance", "production-studios"})
@ConditionalOnProperty(name = "makerverse.paper.integration.enabled", havingValue = "true")
public class PaperProjectIntegrationConfiguration {
    @Bean
    PaperProjectPersistence paperProjectPersistence(DataSource dataSource, ObjectMapper mapper,
            @Value("${makerverse.paper.database-clock.fence-wait:10s}") Duration fenceWait) {
        return new PaperProjectPersistence(dataSource, mapper, fenceWait);
    }

    @Bean
    PaperMutationAuthority paperMutationAuthority(
            @Value("${makerverse.database-clock.lineage-id:}") String lineageId,
            @Value("${makerverse.database-clock.authority-epoch:}") String authorityEpoch) {
        return PaperMutationAuthority.parse(lineageId, authorityEpoch);
    }

    record PaperMutationAuthority(UUID lineageId, UUID authorityEpoch) {
        static PaperMutationAuthority parse(String lineage, String epoch) {
            try {
                UUID lineageId = UUID.fromString(lineage);
                UUID authorityEpoch = UUID.fromString(epoch);
                if (!lineageId.toString().equals(lineage) || !authorityEpoch.toString().equals(epoch))
                    throw new IllegalArgumentException("noncanonical database clock authority");
                return new PaperMutationAuthority(lineageId, authorityEpoch);
            } catch (RuntimeException invalid) {
                throw new IllegalStateException("Paper integration requires canonical database clock authority identifiers", invalid);
            }
        }
    }
}
