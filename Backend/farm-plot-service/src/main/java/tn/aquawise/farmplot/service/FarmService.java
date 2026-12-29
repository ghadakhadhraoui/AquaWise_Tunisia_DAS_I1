package tn.aquawise.farmplot.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.aquawise.farmplot.dto.FarmRequest;
import tn.aquawise.farmplot.dto.FarmResponse;
import tn.aquawise.farmplot.entity.Farm;
import tn.aquawise.farmplot.entity.Plot;
import tn.aquawise.farmplot.repository.FarmRepository;
import tn.aquawise.farmplot.repository.PlotRepository;

import java.math.BigDecimal;
import java.util.List;

@Service
public class FarmService {

    private final FarmRepository farmRepository;
    private final PlotRepository plotRepository;

    public FarmService(
            FarmRepository farmRepository,
            PlotRepository plotRepository) {

        this.farmRepository = farmRepository;
        this.plotRepository = plotRepository;
    }

    // =====================================
    // STANDARDIZED FARM API
    // =====================================

    @Transactional
    public FarmResponse createFarmV1(
            FarmRequest request,
            String ownerSub) {

        validateOwner(ownerSub);
        validateName(request.name());

        if (request.latitude() == null
                || request.longitude() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Latitude and longitude are required"
            );
        }

        validateCoordinates(
                request.latitude(),
                request.longitude()
        );

        validateArea(request.areaM2());

        Farm farm = new Farm();

        farm.setOwnerSub(ownerSub);
        farm.setName(request.name().trim());
        farm.setLatitude(request.latitude());
        farm.setLongitude(request.longitude());
        farm.setAreaM2(request.areaM2());

        return toResponse(farmRepository.save(farm));
    }

    @Transactional(readOnly = true)
    public List<FarmResponse> getAllFarmsV1(String ownerSub) {

        validateOwner(ownerSub);

        return farmRepository.findAllByOwnerSub(ownerSub)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // Convert Farm entity into response DTO

    private FarmResponse toResponse(Farm farm) {

        return new FarmResponse(
                farm.getPublicId(),
                farm.getName(),
                farm.getLatitude(),
                farm.getLongitude(),
                farm.getAreaM2(),
                farm.getCreatedAt()
        );
    }

    // =====================================
    // LEGACY FARM API
    // =====================================

    public List<Farm> getAllFarms() {

        return farmRepository.findAll();
    }

    @Transactional
    public Farm createFarm(Farm farm) {

        validateFarm(farm);

        return farmRepository.save(farm);
    }

    public Farm getFarmById(Long id) {

        return farmRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Farm not found"
                ));
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Farm updateFarm(Long id, Farm updatedFarm) {

        Farm farm = getFarmById(id);

        validateFarm(updatedFarm);

        farmRepository.lockForArea(farm.getPublicId());
        BigDecimal totalPlotArea = plotRepository
                .findAllByFarm_PublicId(farm.getPublicId())
                .stream()
                .filter(plot -> !plot.isArchived())
                .map(Plot::getAreaM2)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (updatedFarm.getAreaM2().compareTo(totalPlotArea) < 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Farm area cannot be smaller than its total plot area"
            );
        }

        farm.setName(updatedFarm.getName().trim());
        farm.setLocation(updatedFarm.getLocation().trim());
        farm.setAreaM2(updatedFarm.getAreaM2());

        if (updatedFarm.getLatitude() != null
                && updatedFarm.getLongitude() != null) {

            farm.setLatitude(updatedFarm.getLatitude());
            farm.setLongitude(updatedFarm.getLongitude());
        }

        return farmRepository.save(farm);
    }

    @Transactional
    public void deleteFarm(Long id) {

        Farm farm = getFarmById(id);

        if (!plotRepository
                .findAllByFarm_PublicId(farm.getPublicId())
                .isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete a farm containing plots"
            );
        }

        farmRepository.delete(farm);
    }

    // =====================================
    // VALIDATION
    // =====================================

    private void validateOwner(String ownerSub) {

        if (ownerSub == null
                || ownerSub.isBlank()
                || ownerSub.length() > 255) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Valid authenticated user required"
            );
        }
    }

    private void validateFarm(Farm farm) {

        validateName(farm.getName());

        if (farm.getLocation() == null
                || farm.getLocation().isBlank()
                || farm.getLocation().length() > 255) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid farm location is required"
            );
        }

        if (farm.getAreaM2() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Farm area is required"
            );
        }

        validateArea(farm.getAreaM2());

        validateCoordinates(
                farm.getLatitude(),
                farm.getLongitude()
        );
    }

    private void validateName(String name) {

        if (name == null
                || name.isBlank()
                || name.length() > 255) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid farm name is required"
            );
        }
    }

    private void validateArea(BigDecimal areaM2) {

        // Farm area is optional in the standardized API

        if (areaM2 == null) {
            return;
        }

        if (areaM2.compareTo(BigDecimal.ZERO) <= 0
                || areaM2.stripTrailingZeros().scale() > 2
                || areaM2.compareTo(
                new BigDecimal("9999999999999.99")) > 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid farm area in square metres"
            );
        }
    }

    private void validateCoordinates(
            BigDecimal latitude,
            BigDecimal longitude) {

        if ((latitude == null) != (longitude == null)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Latitude and longitude must be provided together"
            );
        }

        if (latitude != null
                && (latitude.compareTo(BigDecimal.valueOf(-90)) < 0
                || latitude.compareTo(BigDecimal.valueOf(90)) > 0
                || latitude.stripTrailingZeros().scale() > 6)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid latitude"
            );
        }

        if (longitude != null
                && (longitude.compareTo(BigDecimal.valueOf(-180)) < 0
                || longitude.compareTo(BigDecimal.valueOf(180)) > 0
                || longitude.stripTrailingZeros().scale() > 6)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid longitude"
            );
        }
    }
}