
package tn.aquawise.farmplot.service;
import tn.aquawise.farmplot.dto.IrrigationSetupRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.aquawise.farmplot.dto.PlotRequest;
import tn.aquawise.farmplot.dto.PlotResponse;
import tn.aquawise.farmplot.entity.Farm;
import tn.aquawise.farmplot.entity.Plot;
import tn.aquawise.farmplot.repository.FarmRepository;
import tn.aquawise.farmplot.repository.PlotRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class PlotService {

    private final PlotRepository plotRepository;
    private final FarmRepository farmRepository;

    public PlotService(
            PlotRepository plotRepository,
            FarmRepository farmRepository) {
        this.plotRepository = plotRepository;
        this.farmRepository = farmRepository;
    }

    // Create a plot inside a farm

    @Transactional
    public PlotResponse createPlot(UUID farmId, PlotRequest request) {

        Farm farm = getFarm(farmId);

        validateRequest(request);
        validateFarmArea(farm, request.areaM2());

        Plot plot = new Plot();

        plot.setFarm(farm);
        plot.setName(request.name().trim());
        plot.setAreaM2(request.areaM2());
        plot.setLatitude(request.latitude());
        plot.setLongitude(request.longitude());
        plot.setIrrigationMethod(request.irrigationMethod());
        plot.setEfficiencyFraction(request.efficiencyFraction());
        plot.setFlowLps(request.flowLps());
        plot.setArchived(false);

        return toResponse(plotRepository.save(plot));
    }

    // Retrieve a plot using its UUID

    @Transactional(readOnly = true)
    public PlotResponse getPlotById(UUID plotId) {

        Plot plot = plotRepository.findById(plotId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Plot not found"
                ));

        return toResponse(plot);
    }

    // Retrieve all plots of a farm

    @Transactional(readOnly = true)
    public List<PlotResponse> getPlotsByFarm(UUID farmId) {

        getFarm(farmId);

        return plotRepository.findAllByFarm_PublicId(farmId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // Find the parent farm

    private Farm getFarm(UUID farmId) {

        return farmRepository.findByPublicId(farmId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Farm not found"
                ));
    }

    // Validate input

    private void validateRequest(PlotRequest request) {

        if (request.name() == null || request.name().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Plot name is required"
            );
        }

        if (request.areaM2() == null
                || request.areaM2().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Plot area must be greater than zero"
            );
        }

        BigDecimal efficiency = request.efficiencyFraction();

        if (efficiency != null
                && (efficiency.compareTo(BigDecimal.ZERO) <= 0
                || efficiency.compareTo(BigDecimal.ONE) > 0)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Efficiency must be greater than 0 and at most 1"
            );
        }

        if (request.flowLps() != null
                && request.flowLps().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Flow must be greater than zero"
            );
        }

        validateCoordinates(
                request.latitude(),
                request.longitude()
        );
    }

    // Validate geographic coordinates

    private void validateCoordinates(
            BigDecimal latitude,
            BigDecimal longitude) {

        if ((latitude == null) != (longitude == null)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Latitude and longitude must be provided together"
            );
        }

        if (latitude != null &&
                (latitude.compareTo(BigDecimal.valueOf(-90)) < 0
                        || latitude.compareTo(BigDecimal.valueOf(90)) > 0)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid latitude"
            );
        }

        if (longitude != null &&
                (longitude.compareTo(BigDecimal.valueOf(-180)) < 0
                        || longitude.compareTo(BigDecimal.valueOf(180)) > 0)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid longitude"
            );
        }
    }

    // Prevent plots from exceeding the total farm area

    private void validateFarmArea(Farm farm, BigDecimal newArea) {

        BigDecimal farmArea = farm.getAreaM2();

        if (farmArea == null) {
            return;
        }

        BigDecimal existingArea = plotRepository
                .findAllByFarm_PublicId(farm.getPublicId())
                .stream()
                .map(Plot::getAreaM2)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (existingArea.add(newArea).compareTo(farmArea) > 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "PLOT_AREA_EXCEEDS_FARM"
            );
        }
    }

    // Convert entity into response DTO

    private PlotResponse toResponse(Plot plot) {

        Farm farm = plot.getFarm();

        BigDecimal latitude = plot.getLatitude();
        BigDecimal longitude = plot.getLongitude();

        String locationSource = null;

        if (latitude != null && longitude != null) {
            locationSource = "PLOT";

        } else if (farm.getLatitude() != null
                && farm.getLongitude() != null) {

            latitude = farm.getLatitude();
            longitude = farm.getLongitude();
            locationSource = "FARM";
        }

        return new PlotResponse(
                plot.getId(),
                farm.getPublicId(),
                plot.getName(),
                plot.getAreaM2(),
                latitude,
                longitude,
                locationSource,
                plot.getIrrigationMethod(),
                plot.getEfficiencyFraction(),
                plot.getEfficiencyKind(),
                plot.getFlowLps(),
                plot.isArchived(),
                true
        );
    }

    @Transactional
    public PlotResponse updateIrrigationSetup(
            UUID plotId,
            IrrigationSetupRequest request) {

        Plot plot = plotRepository.findById(plotId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Plot not found"
                ));

        BigDecimal efficiency = request.efficiencyFraction();

        if (efficiency != null
                && (efficiency.compareTo(BigDecimal.ZERO) <= 0
                || efficiency.compareTo(BigDecimal.ONE) > 0
                || efficiency.stripTrailingZeros().scale() > 6)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid irrigation efficiency"
            );
        }

        BigDecimal flow = request.flowLps();

        if (flow != null
                && (flow.compareTo(BigDecimal.ZERO) <= 0
                || flow.stripTrailingZeros().scale() > 3
                || flow.compareTo(new BigDecimal("999999999.999")) > 0)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid flow"
            );
        }

        plot.setIrrigationMethod(request.irrigationMethod());
        plot.setEfficiencyFraction(efficiency);
        plot.setFlowLps(flow);

        return toResponse(plotRepository.save(plot));
    }

}
