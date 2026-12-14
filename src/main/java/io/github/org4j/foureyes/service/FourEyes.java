package io.github.org4j.foureyes.service;

import io.github.org4j.foureyes.enums.RequestState;
import io.github.org4j.foureyes.model.ApprovalRequestDto;
import io.github.org4j.foureyes.model.ApprovalRequestPage;
import io.github.org4j.foureyes.model.Ask;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public interface FourEyes {

  ApprovalRequestDto ask(Ask ask);

  ApprovalRequestDto approve(UUID id);

  ApprovalRequestDto reject(UUID id, String comment);

  ApprovalRequestPage find(@Nullable RequestState state, boolean mine, int page, int size);
}
