package com.example.attendance.leave.dto;

import jakarta.validation.constraints.NotNull;

public record VersionRequest(
        @NotNull Long version
) {
}
