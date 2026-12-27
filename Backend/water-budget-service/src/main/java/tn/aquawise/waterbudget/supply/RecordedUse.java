package tn.aquawise.waterbudget.supply;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** The volumes that the farmer wrote in the journal of MS6. */
public interface RecordedUse {
    List<StorageProjection.Recorded> since(String ownerSub, UUID farmId, LocalDate from);
}
