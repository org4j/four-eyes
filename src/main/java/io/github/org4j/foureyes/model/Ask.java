package io.github.org4j.foureyes.model;

import org.jspecify.annotations.Nullable;

public record Ask(String action, String subjectId, String comment, @Nullable String details) {}
