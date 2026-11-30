package tn.aquawise.events;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Versioned integration event published after MS6 persists an actual irrigation record. */
public record IrrigationRecorded(int schemaVersion, UUID eventId, UUID recordId, Long plotId,
                                 String ownerSub, LocalDate date, BigDecimal volumeM3) { }
