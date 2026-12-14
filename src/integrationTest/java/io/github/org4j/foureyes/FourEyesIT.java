package io.github.org4j.foureyes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.org4j.error.exception.GeneralException;
import io.github.org4j.foureyes.TestApp.Acting;
import io.github.org4j.foureyes.TestApp.MovingClock;
import io.github.org4j.foureyes.TestApp.Recording;
import io.github.org4j.foureyes.entity.ApprovalRequest;
import io.github.org4j.foureyes.enums.FourEyesExceptionStatus;
import io.github.org4j.foureyes.enums.RequestState;
import io.github.org4j.foureyes.event.ApprovalRequested;
import io.github.org4j.foureyes.event.RequestApproved;
import io.github.org4j.foureyes.event.RequestRejected;
import io.github.org4j.foureyes.model.ApprovalRequestDto;
import io.github.org4j.foureyes.model.ApprovalRequestPage;
import io.github.org4j.foureyes.model.Ask;
import io.github.org4j.foureyes.service.FourEyes;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ResourceBundle;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(classes = TestApp.class)
@RecordApplicationEvents
class FourEyesIT {

  static final ResourceBundle IMAGES = ResourceBundle.getBundle("images");
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(IMAGES.getString("postgres"));

  static {
    POSTGRES.start();
    try (Connection connection =
        DriverManager.getConnection(
            POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
      connection.createStatement().execute("CREATE SCHEMA app");
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  @DynamicPropertySource
  static void store(DynamicPropertyRegistry registry) {
    registry.add("app.db.app.url", POSTGRES::getJdbcUrl);
    registry.add("app.db.app.username", POSTGRES::getUsername);
    registry.add("app.db.app.password", POSTGRES::getPassword);
  }

  @Autowired FourEyes fourEyes;
  @Autowired Acting acting;
  @Autowired MovingClock clock;
  @Autowired Recording unblock;
  @Autowired Recording endRule;
  @Autowired ApplicationEvents events;

  @Autowired
  @Qualifier("appEntityManagerFactory")
  EntityManagerFactory entityManagers;

  @Autowired
  @Qualifier("appTransactionManager")
  PlatformTransactionManager transactionManager;

  String subject = UUID.randomUUID().toString();
  final String asker = "asker-" + subject;

  @Test
  void anotherPersonWithThePermissionApprovesAndTheActionRuns() {
    ApprovalRequestDto asked = askUnblock();
    acting.as("checker", "COMPLIANCE");

    ApprovalRequestDto approved = fourEyes.approve(asked.id());

    assertThat(approved.state()).isEqualTo(RequestState.APPROVED);
    assertThat(approved.decidedBy()).isEqualTo("checker");
    assertThat(approved.details()).isEqualTo("{\"reason\":\"FRAUD_CLEARED\"}");
    assertThat(unblock.approved).contains(approved);
    assertThat(events.stream(ApprovalRequested.class)).contains(new ApprovalRequested(asked));
    assertThat(events.stream(RequestApproved.class)).contains(new RequestApproved(approved));
  }

  @Test
  void theAskerCannotDecide() {
    ApprovalRequestDto asked = askUnblock();
    acting.as(asker, "COMPLIANCE");

    refused(FourEyesExceptionStatus.FOUR_EYES_OWN, () -> fourEyes.approve(asked.id()));
    refused(FourEyesExceptionStatus.FOUR_EYES_OWN, () -> fourEyes.reject(asked.id(), "no"));
  }

  @Test
  void aDeciderWithoutThePermissionIsRefused() {
    ApprovalRequestDto asked = askUnblock();
    acting.as("checker", "CHECKER");

    refused(FourEyesExceptionStatus.FOUR_EYES_NOT_ALLOWED, () -> fourEyes.approve(asked.id()));
    assertThat(stateOf(asked)).isEqualTo(RequestState.WAITING);
  }

  @Test
  void oneRequestWaitsPerActionAndSubject() {
    askUnblock();

    refused(FourEyesExceptionStatus.FOUR_EYES_WAITING, this::askUnblock);
    acting.as(asker);
    assertThat(fourEyes.ask(new Ask("end-rule", subject, "end it", null)).state())
        .isEqualTo(RequestState.WAITING);
  }

  @Test
  void aLapsedRequestExpiresAndFreesItsSubject() {
    ApprovalRequestDto lapsed = askUnblock();
    clock.move(Duration.ofHours(24));
    acting.as("checker", "COMPLIANCE");

    refused(FourEyesExceptionStatus.FOUR_EYES_CLOSED, () -> fourEyes.approve(lapsed.id()));
    assertThat(stateOf(lapsed)).isEqualTo(RequestState.EXPIRED);
    assertThat(askUnblock().state()).isEqualTo(RequestState.WAITING);
    assertThat(stateOf(lapsed)).isEqualTo(RequestState.EXPIRED);
  }

  @Test
  void aRequestWithoutATimeLimitWaitsUntilDecided() {
    acting.as(asker);
    ApprovalRequestDto asked = fourEyes.ask(new Ask("end-rule", subject, "end it", null));
    clock.move(Duration.ofDays(1000));
    acting.as("checker", "CHECKER");

    assertThat(asked.expiresAt()).isNull();
    assertThat(fourEyes.approve(asked.id()).state()).isEqualTo(RequestState.APPROVED);
    assertThat(endRule.approved).extracting(ApprovalRequestDto::id).contains(asked.id());
  }

  @Test
  void aRequestIsDecidedOnce() {
    ApprovalRequestDto asked = askUnblock();
    acting.as("checker", "COMPLIANCE");
    fourEyes.approve(asked.id());

    refused(FourEyesExceptionStatus.FOUR_EYES_CLOSED, () -> fourEyes.reject(asked.id(), "no"));
    refused(FourEyesExceptionStatus.FOUR_EYES_CLOSED, () -> fourEyes.approve(asked.id()));
  }

  @Test
  void aRejectionKeepsItsCommentAndRunsNothing() {
    ApprovalRequestDto asked = askUnblock();
    acting.as("checker", "COMPLIANCE");

    ApprovalRequestDto rejected = fourEyes.reject(asked.id(), "not cleared yet");

    assertThat(rejected.state()).isEqualTo(RequestState.REJECTED);
    assertThat(rejected.decisionComment()).isEqualTo("not cleared yet");
    assertThat(unblock.approved).extracting(ApprovalRequestDto::id).doesNotContain(asked.id());
    assertThat(events.stream(RequestRejected.class)).contains(new RequestRejected(rejected));
  }

  @Test
  void anActionThatFailsLeavesTheRequestWaiting() {
    ApprovalRequestDto asked = askUnblock();
    acting.as("checker", "COMPLIANCE");
    unblock.failing = true;
    try {
      assertThatThrownBy(() -> fourEyes.approve(asked.id()))
          .isInstanceOf(IllegalStateException.class);
    } finally {
      unblock.failing = false;
    }

    assertThat(stateOf(asked)).isEqualTo(RequestState.WAITING);
  }

  @Test
  void decidingKeepsWhatTheCallerLoadedAttached() {
    ApprovalRequestDto loaded = askUnblock();
    subject = UUID.randomUUID().toString();
    ApprovalRequestDto asked = askUnblock();
    acting.as("checker", "COMPLIANCE");
    EntityManager entities = SharedEntityManagerCreator.createSharedEntityManager(entityManagers);

    new TransactionTemplate(transactionManager)
        .executeWithoutResult(
            status -> {
              ApprovalRequest held = entities.find(ApprovalRequest.class, loaded.id());
              fourEyes.approve(asked.id());
              assertThat(entities.contains(held)).isTrue();
            });
  }

  @Test
  void anUnknownRequestIsNotFound() {
    acting.as("checker", "COMPLIANCE");

    refused(FourEyesExceptionStatus.FOUR_EYES_NOT_FOUND, () -> fourEyes.approve(UUID.randomUUID()));
  }

  @Test
  void theQueueShowsOnesOwnRequestsByState() {
    ApprovalRequestDto waiting = askUnblock();
    acting.as(asker);
    clock.move(Duration.ofSeconds(1));
    ApprovalRequestDto rejected = fourEyes.ask(new Ask("end-rule", subject, "end it", null));
    acting.as("checker", "CHECKER");
    fourEyes.reject(rejected.id(), "keep it");
    acting.as(asker);

    ApprovalRequestPage mine = fourEyes.find(null, true, 0, 10);
    ApprovalRequestPage mineWaiting = fourEyes.find(RequestState.WAITING, true, 0, 10);

    assertThat(mine.requests())
        .extracting(ApprovalRequestDto::id)
        .containsExactly(rejected.id(), waiting.id());
    assertThat(mineWaiting.requests())
        .extracting(ApprovalRequestDto::id)
        .containsExactly(waiting.id());
    assertThat(mine.total()).isEqualTo(2);
  }

  private ApprovalRequestDto askUnblock() {
    acting.as(asker);
    clock.move(Duration.ofSeconds(1));
    return fourEyes.ask(
        new Ask("unblock", subject, "cleared by fraud", "{\"reason\":\"FRAUD_CLEARED\"}"));
  }

  private RequestState stateOf(ApprovalRequestDto request) {
    acting.as(asker);
    return fourEyes.find(null, true, 0, 100).requests().stream()
        .filter(found -> found.id().equals(request.id()))
        .findFirst()
        .orElseThrow()
        .state();
  }

  private static void refused(FourEyesExceptionStatus status, ThrowingCallable call) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            GeneralException.class, e -> assertThat(e.getStatus()).isEqualTo(status));
  }
}
