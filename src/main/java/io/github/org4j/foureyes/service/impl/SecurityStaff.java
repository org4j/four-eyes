package io.github.org4j.foureyes.service.impl;

import io.github.org4j.foureyes.service.Staff;
import io.github.org4j.security.CurrentUser;
import java.util.Objects;

public class SecurityStaff implements Staff {

  @Override
  public String current() {
    return Objects.requireNonNullElse(CurrentUser.name(), CurrentUser.requiredId());
  }

  @Override
  public boolean holds(String permission) {
    return CurrentUser.hasRealmRole(permission);
  }
}
