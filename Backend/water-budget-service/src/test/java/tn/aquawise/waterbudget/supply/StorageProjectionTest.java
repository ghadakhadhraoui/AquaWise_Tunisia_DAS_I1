package tn.aquawise.waterbudget.supply;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;

/** The numbers come from chapters 10 and 14 of the MS5 handbook. */
class StorageProjectionTest {
    private static final LocalDate JULY5 = LocalDate.of(2027, 7, 5);
    private static final UUID PLOT = UUID.randomUUID();
    private static final StorageProjection.Reading READING = new StorageProjection.Reading(JULY5, d("150"));
    private static final StorageProjection.Inflow EXPECTED = new StorageProjection.Inflow(JULY5.plusDays(3), d("100"), false);

    private static BigDecimal d(String value) { return new BigDecimal(value); }
    private static List<StorageProjection.Planned> week(String volume) {
        return JULY5.datesUntil(JULY5.plusDays(7)).map(day -> new StorageProjection.Planned(PLOT, day, volume == null ? null : d(volume))).toList();
    }

    @Test
    void theBasinLastsUntil7JulyWithoutInflow() {
        var result = StorageProjection.of(READING, d("200"), week("38.33"), List.of(), List.of(), JULY5);
        assertThat(result.confirmedOnly().lastCoveredDate()).isEqualTo("2027-07-07");
        assertThat(result.confirmedOnly().firstUncoveredDate()).isEqualTo("2027-07-08");
        assertThat(result.confirmedOnly().days().get(2).stockM3()).isEqualByComparingTo("35.01");
        assertThat(result.assumedDays()).isZero();
    }

    @Test
    void anExpectedDeliveryIsAddedOnlyInTheSecondResult() {
        var result = StorageProjection.of(READING, d("200"), week("38.33"), List.of(), List.of(EXPECTED), JULY5);
        assertThat(result.confirmedOnly().firstUncoveredDate()).isEqualTo("2027-07-08");
        assertThat(result.withExpected().lastCoveredDate()).isEqualTo("2027-07-10");
        assertThat(result.withExpected().firstUncoveredDate()).isEqualTo("2027-07-11");
    }

    @Test
    void aRecordReplacesThePlanAndIsNeverAddedToIt() {
        var records = List.of(new StorageProjection.Recorded(PLOT, JULY5, d("36")));
        var first = StorageProjection.of(READING, null, week("38.33"), records, List.of(), JULY5).confirmedOnly().days().get(0);
        assertThat(first.useM3()).isEqualByComparingTo("36");
        assertThat(first.useKind()).isEqualTo("RECORDED");
    }

    @Test
    void anUnknownRecordKeepsThePlannedVolume() {
        var records = List.of(new StorageProjection.Recorded(PLOT, JULY5, null));
        var result = StorageProjection.of(READING, null, week("38.33"), records, List.of(), JULY5.plusDays(1));
        assertThat(result.confirmedOnly().days().get(0).useM3()).isEqualByComparingTo("38.33");
        assertThat(result.assumedDays()).isEqualTo(1);
    }

    @Test
    void theStockNeverGoesAboveTheCapacity() {
        var result = StorageProjection.of(new StorageProjection.Reading(JULY5, d("180")), d("200"),
            List.of(new StorageProjection.Planned(PLOT, JULY5, d("0"))), List.of(), List.of(new StorageProjection.Inflow(JULY5, d("100"), true)), JULY5);
        assertThat(result.confirmedOnly().days().get(0).stockM3()).isEqualByComparingTo("200");
    }

    @Test
    void anOldReadingOrAMissingValueGivesNoDate() {
        assertThat(StorageProjection.of(READING, null, week("38.33"), List.of(), List.of(), JULY5.plusDays(7)).status()).isEqualTo("PROJECTED");
        assertThat(StorageProjection.of(READING, null, week("38.33"), List.of(), List.of(), JULY5.plusDays(8)).missing()).containsExactly("newStorageReading");
        assertThat(StorageProjection.of(null, null, week("38.33"), List.of(), List.of(), JULY5).missing()).containsExactly("storageReading");
        assertThat(StorageProjection.of(READING, null, week(null), List.of(), List.of(), JULY5).missing()).containsExactly("efficiencyFraction");
        assertThat(StorageProjection.of(READING, null, List.of(), List.of(), List.of(), JULY5).missing()).containsExactly("waterPlan");
    }

    @Test
    void anOverdueDeliveryIsNotCounted() {
        var result = StorageProjection.of(READING, null, week("38.33"), List.of(), List.of(EXPECTED), JULY5.plusDays(4));
        assertThat(result.withExpected().firstUncoveredDate()).isEqualTo("2027-07-08");
    }

    @Test
    void aReceivedVolumeIsDeclaredEstimatedOrUnknown() {
        var delivery = new Delivery();
        delivery.expectedDate = JULY5.plusDays(3);
        delivery.receive(JULY5.plusDays(5), null, d("360"), d("12"));
        assertThat(delivery.receivedVolumeM3).isEqualByComparingTo("259.2");
        assertThat(delivery.volumeKind).isEqualTo("ESTIMATED");
        assertThat(delivery.daysLate(JULY5)).isEqualTo(2);
        delivery.receive(JULY5.plusDays(5), null, d("360"), null);
        assertThat(delivery.receivedVolumeM3).isNull();
        assertThat(delivery.volumeKind).isEqualTo("UNKNOWN");
    }

    @Test
    void aReadingOnlyCountsLaterWithdrawals() {
        var at = java.time.Instant.parse("2027-07-05T12:00:00Z");
        var early = new StorageProjection.Recorded(PLOT, JULY5, d("15"), at.minusSeconds(60)).afterReading(JULY5, at);
        var late = new StorageProjection.Recorded(PLOT, JULY5, d("5"), at.plusSeconds(60)).afterReading(JULY5, at);
        var planned = week("40");
        assertThat(StorageProjection.of(READING, null, planned, List.of(early), List.of(), JULY5)
            .confirmedOnly().days().get(0).stockM3()).isEqualByComparingTo("150");
        assertThat(StorageProjection.of(READING, null, planned, List.of(early, late), List.of(), JULY5)
            .confirmedOnly().days().get(0).stockM3()).isEqualByComparingTo("145");
    }
}
