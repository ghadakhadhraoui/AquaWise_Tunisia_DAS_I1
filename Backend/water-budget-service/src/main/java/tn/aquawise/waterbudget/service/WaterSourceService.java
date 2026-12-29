package tn.aquawise.waterbudget.service;

import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.waterbudget.client.FarmClient;
import tn.aquawise.waterbudget.model.WaterSource;
import tn.aquawise.waterbudget.repository.WaterSourceRepository;
import tn.aquawise.waterbudget.supply.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Every method works on the sources of one farmer only. */
@Service
public class WaterSourceService {

    private final WaterSourceRepository repository;
    private final StorageReadingRepository readings;
    private final DeliveryRepository deliveries;
    private final FarmClient farms;

    public WaterSourceService(WaterSourceRepository repository, StorageReadingRepository readings, DeliveryRepository deliveries, FarmClient farms) {
        this.repository = repository;
        this.readings = readings;
        this.deliveries = deliveries;
        this.farms = farms;
    }

    @Transactional
    public List<WaterSource> findAll(String owner) {
        return repository.findByOwnerSub(owner);
    }

    public List<WaterSource> findByRegion(String owner, String region) { return repository.findByOwnerSubAndRegion(owner, region); }

    public Optional<WaterSource> findById(String owner, Long id) {
        return repository.findById(id).map(source -> {
            if (!owner.equals(source.getOwnerSub())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cette source appartient a un autre agriculteur");
            return source;
        });
    }

    @Transactional
    public WaterSource create(String owner, String token, WaterSource source, BigDecimal level) {
        source.setOwnerSub(owner);
        checkFarm(source, token);
        return saveWithReading(source, level);
    }

    @Transactional
    public Optional<WaterSource> update(String owner, String token, Long id, WaterSource data, BigDecimal level) {
        return findById(owner, id).map(existing -> {
            boolean otherFarm = data.getFarmId() != null && !data.getFarmId().equals(existing.getFarmId());
            boolean otherLevel = level != null && (existing.getCurrentLevelM3() == null || level.doubleValue() != existing.getCurrentLevelM3());
            existing.setName(data.getName());
            existing.setType(data.getType());
            existing.setRegion(data.getRegion());
            existing.setHasStorage(data.isHasStorage());
            existing.setCapacityM3(data.getCapacityM3());
            if (level != null || !data.isHasStorage()) existing.setCurrentLevelM3(data.getCurrentLevelM3());
            existing.setFlowLps(data.getFlowLps());
            // The level kept from before must also fit in the new capacity
            if (existing.getCapacityM3() != null && existing.getCurrentLevelM3() != null && existing.getCurrentLevelM3() > existing.getCapacityM3())
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le niveau ne doit pas depasser la capacite");
            if (otherFarm) {
                existing.setFarmId(data.getFarmId());
                checkFarm(existing, token);
            }
            return saveWithReading(existing, otherLevel ? level : null);
        });
    }

    @Transactional
    public boolean delete(String owner, Long id) {
        if (findById(owner, id).isEmpty()) return false;
        readings.deleteBySourceId(id);
        deliveries.deleteBySourceId(id);
        repository.deleteById(id);
        return true;
    }

    // Logique metier : bilan des sources de l'agriculteur (les sources sans stockage n'ont pas de niveau)
    public Map<String, Object> summary(String owner) {
        List<WaterSource> all = repository.findByOwnerSub(owner);
        double capacity = all.stream().filter(s -> s.getCapacityM3() != null).mapToDouble(WaterSource::getCapacityM3).sum();
        double level = all.stream().filter(s -> s.getCurrentLevelM3() != null).mapToDouble(WaterSource::getCurrentLevelM3).sum();
        double knownLevel = all.stream().filter(s -> s.getCapacityM3() != null).mapToDouble(WaterSource::getCurrentLevelM3).sum();
        double rate = capacity == 0 ? 0 : Math.round(knownLevel / capacity * 10000) / 100.0;
        return Map.of(
            "sources", all.size(),
            "totalCapacityM3", capacity,
            "totalCurrentLevelM3", level,
            "fillRatePercent", rate);
    }

    /** MS1 owns the farms: it says if this farm belongs to the farmer. */
    private void checkFarm(WaterSource source, String token) {
        UUID farm = source.getFarmId();
        if (farm == null) return;
        FarmClient.FarmAccess access;
        try {
            access = farms.access(farm, token);
        } catch (FeignException error) {
            throw new ResponseStatusException(switch (error.status()) {
                case 401 -> HttpStatus.UNAUTHORIZED;
                case 403 -> HttpStatus.FORBIDDEN;
                case 404 -> HttpStatus.NOT_FOUND;
                default -> HttpStatus.SERVICE_UNAVAILABLE;
            }, "MS1 could not confirm that this farm is yours");
        }
        if (access == null || !access.allowed() || !source.getOwnerSub().equals(access.ownerSub()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This farm belongs to another farmer");
        repository.findByFarmId(farm).filter(other -> !other.getId().equals(source.getId())).ifPresent(other -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This farm already has a water source: " + other.getName());
        });
    }

    /** A level typed with the source is also its newest reading. */
    private WaterSource saveWithReading(WaterSource source, BigDecimal level) {
        WaterSource saved = repository.saveAndFlush(source);
        if (level != null && saved.isHasStorage()) readings.save(new StorageReading(saved.getId(), java.time.Instant.now(), level));
        return saved;
    }
}
