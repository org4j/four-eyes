package io.github.org4j.foureyes.service.impl;

import io.github.org4j.error.exception.GeneralException;
import io.github.org4j.foureyes.constant.FourEyesConstants;
import io.github.org4j.foureyes.entity.ApprovalRequest;
import io.github.org4j.foureyes.enums.FourEyesExceptionStatus;
import io.github.org4j.foureyes.enums.RequestState;
import io.github.org4j.foureyes.event.ApprovalRequested;
import io.github.org4j.foureyes.event.RequestApproved;
import io.github.org4j.foureyes.event.RequestRejected;
import io.github.org4j.foureyes.mapper.FourEyesMapper;
import io.github.org4j.foureyes.model.ApprovalRequestDto;
import io.github.org4j.foureyes.model.ApprovalRequestPage;
import io.github.org4j.foureyes.model.Ask;
import io.github.org4j.foureyes.repository.ApprovalRequestRepository;
import io.github.org4j.foureyes.service.FourEyes;
import io.github.org4j.foureyes.service.FourEyesAction;
import io.github.org4j.foureyes.service.Staff;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.support.TransactionTemplate;

@RequiredArgsConstructor
public class FourEyesImpl implements FourEyes {

  private final ApprovalRequestRepository requests;
  private final Map<String, FourEyesAction> actions;
  private final Staff staff;
  private final TransactionTemplate transaction;
  private final ApplicationEventPublisher events;
  private final FourEyesMapper mapper;
  private final Clock clock;

  @Override
  public ApprovalRequestDto ask(Ask ask) {
    FourEyesAction action = action(ask.action());
    Instant now = clock.instant();
    Duration timeLimit = action.timeLimit();
    ApprovalRequest request =
        new ApprovalRequest(
            action.name(),
            ask.subjectId(),
            action.permission(),
            ask.details(),
            ask.comment(),
            staff.current(),
            now,
            timeLimit == null ? null : now.plus(timeLimit));
    return Objects.requireNonNull(
        transaction.execute(
            status -> {
              expireLapsed(action.name(), ask.subjectId(), now);
              try {
                requests.saveAndFlush(request);
              } catch (DataIntegrityViolationException e) {
                throw new GeneralException(FourEyesExceptionStatus.FOUR_EYES_WAITING, e);
              }
              ApprovalRequestDto asked = mapper.toDto(request, now);
              events.publishEvent(new ApprovalRequested(asked));
              return asked;
            }));
  }

  @Override
  public ApprovalRequestDto approve(UUID id) {
    return Objects.requireNonNull(
        transaction.execute(
            status -> {
              Instant now = clock.instant();
              ApprovalRequestDto approved = decide(id, RequestState.APPROVED, null, now);
              action(approved.action()).approve(approved);
              events.publishEvent(new RequestApproved(approved));
              return approved;
            }));
  }

  @Override
  public ApprovalRequestDto reject(UUID id, String comment) {
    return Objects.requireNonNull(
        transaction.execute(
            status -> {
              ApprovalRequestDto rejected =
                  decide(id, RequestState.REJECTED, comment, clock.instant());
              events.publishEvent(new RequestRejected(rejected));
              return rejected;
            }));
  }

  @Override
  public ApprovalRequestPage find(@Nullable RequestState state, boolean mine, int page, int size) {
    Instant now = clock.instant();
    return mapper.toPage(
        requests.findPageByStateAndRequestedBy(
            state, mine ? staff.current() : null, now, PageRequest.of(page, size)),
        now);
  }

  private ApprovalRequestDto decide(
      UUID id, RequestState state, @Nullable String comment, Instant now) {
    ApprovalRequest request =
        requests
            .findLockedById(id)
            .orElseThrow(() -> new GeneralException(FourEyesExceptionStatus.FOUR_EYES_NOT_FOUND));
    if (request.stateAt(now) != RequestState.WAITING) {
      throw new GeneralException(FourEyesExceptionStatus.FOUR_EYES_CLOSED);
    }
    String decider = staff.current();
    if (request.getRequestedBy().equals(decider)) {
      throw new GeneralException(FourEyesExceptionStatus.FOUR_EYES_OWN);
    }
    if (!staff.holds(request.getPermission())) {
      throw new GeneralException(FourEyesExceptionStatus.FOUR_EYES_NOT_ALLOWED);
    }
    request.decide(state, decider, comment, now);
    return mapper.toDto(request, now);
  }

  // A lapsed request says WAITING until written, and would hold the unique index against a new
  // one. Flushed now: Hibernate runs inserts before updates.
  private void expireLapsed(String action, String subjectId, Instant now) {
    requests
        .findLockedByActionAndSubjectIdAndState(action, subjectId, RequestState.WAITING)
        .filter(waiting -> waiting.stateAt(now) == RequestState.EXPIRED)
        .ifPresent(
            lapsed -> {
              lapsed.expire();
              requests.flush();
            });
  }

  private FourEyesAction action(String name) {
    FourEyesAction action = actions.get(name);
    if (action == null) {
      throw new IllegalStateException(FourEyesConstants.ACTION_MISSING.formatted(name));
    }
    return action;
  }
}
