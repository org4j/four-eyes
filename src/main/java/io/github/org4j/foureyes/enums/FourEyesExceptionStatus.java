package io.github.org4j.foureyes.enums;

import io.github.org4j.error.exception.StatusThrowable;

public enum FourEyesExceptionStatus implements StatusThrowable {
  FOUR_EYES_NOT_FOUND,
  FOUR_EYES_OWN,
  FOUR_EYES_NOT_ALLOWED,
  FOUR_EYES_WAITING,
  FOUR_EYES_CLOSED;

  @Override
  public String getType() {
    return name();
  }
}
