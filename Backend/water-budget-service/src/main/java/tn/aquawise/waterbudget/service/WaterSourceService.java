package tn.aquawise.waterbudget.service;

import org.springframework.stereotype.Service;
import tn.aquawise.waterbudget.model.WaterSource;
import tn.aquawise.waterbudget.repository.WaterSourceRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class WaterSourceService {

    private final WaterSourceRepository repository;

    public WaterSourceService(WaterSourceRepository repository) {
        this.repository = repository;
    }

    public List<WaterSource> findAll() { return repository.findAll(); }

    public Optional<WaterSource> findById(Long id) { return repository.findById(id); }

    public List<WaterSource> findByRegion(String region) { return repository.findByRegion(region); }

    public WaterSource create(WaterSource source) { return repository.save(source); }

    public Optional<WaterSource> update(Long id, WaterSource data) {
        return repository.findById(id).map(existing -> {
            existing.setName(data.getName());
            existing.setType(data.getType());
            existing.setRegion(data.getRegion());
            existing.setCapacityM3(data.getCapacityM3());
            existing.setCurrentLevelM3(data.getCurrentLevelM3());
            return repository.save(existing);
        });
    }

    public boolean delete(Long id) {
        if (!repository.existsById(id)) return false;
        repository.deleteById(id);
        return true;
    }

    // Logique metier : bilan global de l'eau disponible
    public Map<String, Object> summary() {
        List<WaterSource> all = repository.findAll();
        double capacity = all.stream().mapToDouble(WaterSource::getCapacityM3).sum();
        double level = all.stream().mapToDouble(WaterSource::getCurrentLevelM3).sum();
        double rate = capacity == 0 ? 0 : Math.round(level / capacity * 10000) / 100.0;
        return Map.of(
            "sources", all.size(),
            "totalCapacityM3", capacity,
            "totalCurrentLevelM3", level,
            "fillRatePercent", rate);
    }
}