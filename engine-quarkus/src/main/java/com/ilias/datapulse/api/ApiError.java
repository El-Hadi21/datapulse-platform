package com.ilias.datapulse.api;

import java.time.Instant;

public record ApiError(String errorCode, String message, Instant timestamp) {
}
