package io.github.org4j.foureyes.mapper;

import io.github.org4j.foureyes.entity.ApprovalRequest;
import io.github.org4j.foureyes.model.ApprovalRequestDto;
import io.github.org4j.foureyes.model.ApprovalRequestPage;
import java.time.Instant;
import org.springframework.data.domain.Page;

public final class FourEyesMapper {

  public ApprovalRequestDto toDto(ApprovalRequest request, Instant now) {
    return new ApprovalRequestDto(
        request.getId(),
        request.getAction(),
        request.getSubjectId(),
        request.getDetails(),
        request.getComment(),
        request.getRequestedBy(),
        request.getRequestedAt(),
        request.getExpiresAt(),
        request.stateAt(now),
        request.getDecidedBy(),
        request.getDecidedAt(),
        request.getDecisionComment());
  }

  public ApprovalRequestPage toPage(Page<ApprovalRequest> found, Instant now) {
    return new ApprovalRequestPage(
        found.stream().map(request -> toDto(request, now)).toList(),
        found.getNumber(),
        found.getSize(),
        found.getTotalElements());
  }
}
