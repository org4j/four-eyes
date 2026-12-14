package io.github.org4j.foureyes.entity;

import io.github.org4j.foureyes.enums.RequestState;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Persistable;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ApprovalRequest implements Persistable<UUID> {

  @Id private UUID id;
  private String action;
  private String subjectId;
  private String permission;
  private @Nullable String details;
  private String comment;
  private String requestedBy;
  private Instant requestedAt;
  private @Nullable Instant expiresAt;

  @Enumerated(EnumType.STRING)
  private RequestState state;

  private @Nullable String decidedBy;
  private @Nullable Instant decidedAt;
  private @Nullable String decisionComment;

  @Transient
  @Getter(AccessLevel.NONE)
  private boolean stored;

  public ApprovalRequest(
      String action,
      String subjectId,
      String permission,
      @Nullable String details,
      String comment,
      String requestedBy,
      Instant requestedAt,
      @Nullable Instant expiresAt) {
    this.id = UUID.randomUUID();
    this.action = action;
    this.subjectId = subjectId;
    this.permission = permission;
    this.details = details;
    this.comment = comment;
    this.requestedBy = requestedBy;
    this.requestedAt = requestedAt;
    this.expiresAt = expiresAt;
    this.state = RequestState.WAITING;
  }

  public RequestState stateAt(Instant now) {
    return state == RequestState.WAITING && expiresAt != null && !expiresAt.isAfter(now)
        ? RequestState.EXPIRED
        : state;
  }

  public void decide(RequestState outcome, String decider, @Nullable String comment, Instant now) {
    state = outcome;
    decidedBy = decider;
    decisionComment = comment;
    decidedAt = now;
  }

  public void expire() {
    state = RequestState.EXPIRED;
  }

  @Override
  public boolean isNew() {
    return !stored;
  }

  @PostLoad
  @PostPersist
  void markStored() {
    stored = true;
  }
}
