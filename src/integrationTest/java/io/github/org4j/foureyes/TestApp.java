package io.github.org4j.foureyes;

import io.github.org4j.foureyes.entity.ApprovalRequest;
import io.github.org4j.foureyes.model.ApprovalRequestDto;
import io.github.org4j.foureyes.service.FourEyesAction;
import io.github.org4j.foureyes.service.Staff;
import io.github.org4j.persistence.EnableModulePersistence;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/** An app with its own schema, a clock the tests move, and two actions that keep what they did. */
@Configuration(proxyBeanMethods = false)
@EnableAutoConfiguration
@EnableTransactionManagement
@EnableModulePersistence(
    schema = "app",
    prefix = "app.db.app",
    changelog = "db/changelog/app.yaml",
    entities = ApprovalRequest.class)
class TestApp {

  static final class MovingClock extends Clock {

    private volatile Instant now = Instant.parse("2026-12-14T09:00:00Z");

    void move(Duration by) {
      now = now.plus(by);
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }

  static final class Acting implements Staff {

    private volatile String name = "nobody";
    private volatile Set<String> permissions = Set.of();

    void as(String name, String... permissions) {
      this.name = name;
      this.permissions = Set.of(permissions);
    }

    @Override
    public String current() {
      return name;
    }

    @Override
    public boolean holds(String permission) {
      return permissions.contains(permission);
    }
  }

  static final class Recording implements FourEyesAction {

    final List<ApprovalRequestDto> approved = new ArrayList<>();
    volatile boolean failing;
    private final String name;
    private final String permission;
    private final @Nullable Duration timeLimit;

    Recording(String name, String permission, @Nullable Duration timeLimit) {
      this.name = name;
      this.permission = permission;
      this.timeLimit = timeLimit;
    }

    @Override
    public String name() {
      return name;
    }

    @Override
    public String permission() {
      return permission;
    }

    @Override
    public @Nullable Duration timeLimit() {
      return timeLimit;
    }

    @Override
    public void approve(ApprovalRequestDto request) {
      if (failing) {
        throw new IllegalStateException("failing");
      }
      approved.add(request);
    }
  }

  @Bean
  MovingClock clock() {
    return new MovingClock();
  }

  @Bean
  Acting acting() {
    return new Acting();
  }

  @Bean
  Recording unblock() {
    return new Recording("unblock", "COMPLIANCE", Duration.ofHours(24));
  }

  @Bean
  Recording endRule() {
    return new Recording("end-rule", "CHECKER", null);
  }
}
