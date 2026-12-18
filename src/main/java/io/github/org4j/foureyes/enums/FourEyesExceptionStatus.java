package io.github.org4j.foureyes.enums;

import io.github.org4j.error.exception.StatusThrowable;

public enum FourEyesExceptionStatus implements StatusThrowable {
  APPROVAL_NOT_FOUND,
  APPROVAL_OWN,
  APPROVAL_NOT_ALLOWED,
  APPROVAL_WAITING,
  APPROVAL_CLOSED;

  @Override
  public String getType() {
    return name();
  }
}
