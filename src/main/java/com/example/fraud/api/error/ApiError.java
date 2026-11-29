package com.example.fraud.api.error;

import java.time.Instant;

/** Stable error contract returned by all API exception handlers. */
public record ApiError(Instant timestamp, int status, String message) {}
