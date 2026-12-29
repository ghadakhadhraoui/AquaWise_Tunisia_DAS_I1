package tn.aquawise.waterdemand.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/** Error format shared by the team: a stable code, a message, and the missing fields (if any). */
public record ApiError(
        @Schema(example = "ET0_MISSING") String code,
        @Schema(example = "No ET0 for one or more days.") String message,
        @Schema(example = "[\"et0Mm 2027-07-06\"]") List<String> missing) {}
