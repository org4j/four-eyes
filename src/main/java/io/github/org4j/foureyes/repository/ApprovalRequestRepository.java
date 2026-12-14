package io.github.org4j.foureyes.repository;

import io.github.org4j.foureyes.entity.ApprovalRequest;
import io.github.org4j.foureyes.enums.RequestState;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ApprovalRequestRepository extends Repository<ApprovalRequest, UUID> {

  ApprovalRequest saveAndFlush(ApprovalRequest request);

  // Locked, not updated in bulk: a bulk update clears the caller's persistence context.
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<ApprovalRequest> findLockedById(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<ApprovalRequest> findLockedByActionAndSubjectIdAndState(
      String action, String subjectId, RequestState state);

  void flush();

  @Query(
      """
      select r from ApprovalRequest r
      where (:state is null
          or (r.state = :state and (r.state <> io.github.org4j.foureyes.enums.RequestState.WAITING
              or r.expiresAt is null or r.expiresAt > :now))
          or (:state = io.github.org4j.foureyes.enums.RequestState.EXPIRED
              and r.state = io.github.org4j.foureyes.enums.RequestState.WAITING and r.expiresAt <= :now))
        and (:requestedBy is null or r.requestedBy = :requestedBy)
      order by r.requestedAt desc
      """)
  Page<ApprovalRequest> findPageByStateAndRequestedBy(
      @Nullable RequestState state, @Nullable String requestedBy, Instant now, Pageable page);
}
