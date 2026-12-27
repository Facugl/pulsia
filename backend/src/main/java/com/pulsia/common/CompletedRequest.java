package com.pulsia.common;

import jakarta.validation.constraints.NotNull;

public record CompletedRequest(@NotNull Boolean completed) {}
