package io.github.org4j.foureyes.service;

import io.github.org4j.foureyes.model.ApprovalRequestDto;
import java.time.Duration;
import org.jspecify.annotations.Nullable;

/** One action that waits for a second person: the app declares one bean for each. */
public interface FourEyesAction {

  String name();

  /** What the second person must hold to decide. */
  String permission();

  /** How long a request waits for a decision; null waits until decided. */
  @Nullable Duration timeLimit();

  /** Carries out an approved request, in the transaction that approves it. */
  void approve(ApprovalRequestDto request);
}
