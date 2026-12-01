
package tn.aquawise.farmplot.service;

import org.springframework.stereotype.Service;
import tn.aquawise.farmplot.entity.Farm;
import tn.aquawise.farmplot.repository.FarmRepository;

import java.util.List;

@Service
public class FarmService {

    private final FarmRepository farmRepository;

    public FarmService(FarmRepository farmRepository) {
        this.farmRepository = farmRepository;
    }

    public List<Farm> getAllFarms() {
        return farmRepository.findAll();
    }

    public Farm createFarm(Farm farm) {
        return farmRepository.save(farm);
    }

    public Farm getFarmById(Long id) {
        return farmRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Farm not found"));
    }

    public Farm updateFarm(Long id, Farm updatedFarm) {
        Farm farm = getFarmById(id);
        farm.setName(updatedFarm.getName());
        farm.setLocation(updatedFarm.getLocation());
        farm.setAreaHectares(updatedFarm.getAreaHectares());
        return farmRepository.save(farm);
    }

    public void deleteFarm(Long id) {
        Farm farm = getFarmById(id);
        farmRepository.delete(farm);
    }
}
