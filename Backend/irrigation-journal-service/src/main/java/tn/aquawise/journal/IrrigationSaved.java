package tn.aquawise.journal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record IrrigationSaved(UUID recordId, String ownerSub, UUID farmId, UUID plotId,
                              LocalDate date, BigDecimal volumeM3, String volumeKind) {}