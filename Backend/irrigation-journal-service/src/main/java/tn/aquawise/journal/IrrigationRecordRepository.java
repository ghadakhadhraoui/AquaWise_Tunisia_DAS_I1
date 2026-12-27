package tn.aquawise.journal;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// Spring Data supplies save, findById and delete; UUID is the primary-key type.
public interface IrrigationRecordRepository extends JpaRepository<IrrigationRecord, UUID> {
    // Spring builds a query from this name: one plot, inclusive dates, oldest first.
    List<IrrigationRecord> findByPlotIdAndDateBetweenOrderByDateAsc(
            UUID plotId, LocalDate from, LocalDate to);
}
