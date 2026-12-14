package io.github.org4j.foureyes.property;

import io.github.org4j.foureyes.constant.FourEyesConstants;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Where the requests live.
 *
 * @param transactionManager the name of the app's JPA transaction manager bean for the schema that
 *     includes {@code db/changelog/platform-four-eyes.yaml}
 * @param entityManagerFactory the name of the app's entity manager factory bean for that schema; it
 *     names {@code io.github.org4j.foureyes.entity.ApprovalRequest} among its entities
 */
@Validated
@ConfigurationProperties(FourEyesConstants.PROPERTIES_PREFIX)
public record FourEyesProperties(
    @NotBlank String transactionManager, @NotBlank String entityManagerFactory) {}
