package tn.aquawise.journal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** A record was created, changed or deleted. MS5 keeps its copy of the volume up to date with it. */
public record IrrigationSaved(UUID recordId, String ownerSub, UUID farmId, UUID plotId,
                              LocalDate date, BigDecimal volumeM3, String volumeKind, boolean deleted, java.time.Instant recordedAt) {}
