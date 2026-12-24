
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

    private String subject() {
        return org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName();
    }

    public List<Farm> getAllFarms() {
        return farmRepository.findAllByOwnerSub(subject());
    }

    public Farm createFarm(Farm farm) {
        if (farm.getId() != null) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
        farm.assignOwner(subject());
        return farmRepository.save(farm);
    }

    public Farm getFarmById(Long id) {
        return farmRepository.findByIdAndOwnerSub(id, subject())
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Farm not found"));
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
