package io.github.org4j.foureyes.model;

import java.util.List;

public record ApprovalRequestPage(
    List<ApprovalRequestDto> requests, int page, int size, long total) {}
