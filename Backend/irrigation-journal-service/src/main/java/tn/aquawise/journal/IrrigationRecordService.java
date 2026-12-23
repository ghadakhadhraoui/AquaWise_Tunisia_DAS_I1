package tn.aquawise.journal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// Spring creates this class to hold journal rules, separate from HTTP handling.
@Service
// Database changes in a method commit together or roll back on a runtime failure.
@Transactional
public class IrrigationRecordService {
    private final IrrigationRecordRepository repository;
    private final PlotAccessService access;
    private final org.springframework.context.ApplicationEventPublisher events;

    // Constructor injection: Spring supplies the repository that this service needs.
    public IrrigationRecordService(IrrigationRecordRepository repository, PlotAccessService access,
            org.springframework.context.ApplicationEventPublisher events) {
        this.repository = repository;
        this.access = access;
        this.events = events;
    }

    // Validate the date range before reading the matching records.
    public List<IrrigationRecord> findRecords(UUID plotId, LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "from must be on or before to.");
        }
        access.check(plotId);
        return repository.findByPlotIdAndDateBetweenOrderByDateAsc(plotId, from, to);
    }

    // findById may be empty. The lambda () -> creates a 404 error when no row exists.
    public IrrigationRecord findRecord(UUID id) {
        IrrigationRecord record = repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Irrigation record not found."));
        access.check(record.getPlotId());
        return record;
    }

    // Work out the volume label first, then save the new row.
    public IrrigationRecord create(IrrigationRecordRequest input) {
        FarmPlotClient.PlotAccess owner = access.check(input.getPlotId());
        IrrigationRecord record = new IrrigationRecord();
        copyInput(input, record);
        prepareVolume(record);
        IrrigationRecord saved = repository.save(record);
        if (owner != null) events.publishEvent(new IrrigationSaved(saved.getId(), owner.ownerSub(),
                owner.farmId(), saved.getPlotId(), saved.getDate(), saved.getVolumeM3(), saved.getVolumeKind()));
        return saved;
    }

    // PUT replaces editable values but keeps the existing record's generated ID.
    public IrrigationRecord update(UUID id, IrrigationRecordRequest input) {
        IrrigationRecord record = findRecord(id);
        if (!record.getPlotId().equals(input.getPlotId())) access.check(input.getPlotId());
        copyInput(input, record);
        prepareVolume(record);
        return repository.save(record);
    }

    // Six assignments shared by create and update; no mapper framework is needed.
    private void copyInput(IrrigationRecordRequest input, IrrigationRecord record) {
        record.setPlotId(input.getPlotId());
        record.setDate(input.getDate());
        record.setVolumeM3(input.getVolumeM3());
        record.setDurationMin(input.getDurationMin());
        record.setFlowLps(input.getFlowLps());
        record.setNote(input.getNote());
    }

    // Looking up the record first gives a clear 404 if the ID does not exist.
    public void delete(UUID id) {
        repository.delete(findRecord(id));
    }

    // A supplied volume wins; otherwise estimate from minutes and flow if possible.
    private void prepareVolume(IrrigationRecord record) {
        if (record.getVolumeM3() != null) {
            record.setVolumeKind("DECLARED");
        } else if (record.getDurationMin() != null && record.getFlowLps() != null) {
            // Minutes * 60 * litres/second / 1000 = cubic metres.
            record.setVolumeM3(record.getDurationMin().multiply(record.getFlowLps())
                    .multiply(new BigDecimal("0.06")));
            record.setVolumeKind("ESTIMATED");
        } else if (record.getDurationMin() != null) {
            // Minutes alone cannot tell us the volume. Leave it null instead of zero.
            record.setVolumeKind("UNKNOWN");
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Provide volumeM3 or durationMin. Flow alone is not enough.");
        }
    }
}
