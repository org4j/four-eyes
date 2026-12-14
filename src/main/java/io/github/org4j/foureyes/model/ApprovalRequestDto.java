package io.github.org4j.foureyes.model;

import io.github.org4j.foureyes.enums.RequestState;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ApprovalRequestDto(
    UUID id,
    String action,
    String subjectId,
    @Nullable String details,
    String comment,
    String requestedBy,
    Instant requestedAt,
    @Nullable Instant expiresAt,
    RequestState state,
    @Nullable String decidedBy,
    @Nullable Instant decidedAt,
    @Nullable String decisionComment) {}
