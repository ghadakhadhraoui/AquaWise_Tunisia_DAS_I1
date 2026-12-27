package tn.aquawise.farmplot.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.aquawise.farmplot.dto.FarmAccessResponse;
import tn.aquawise.farmplot.dto.PlotAccessResponse;
import tn.aquawise.farmplot.entity.Farm;
import tn.aquawise.farmplot.entity.Plot;
import tn.aquawise.farmplot.repository.FarmRepository;
import tn.aquawise.farmplot.repository.PlotRepository;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class InternalAccessService {

    private final FarmRepository farmRepository;
    private final PlotRepository plotRepository;

    public InternalAccessService(
            FarmRepository farmRepository,
            PlotRepository plotRepository) {

        this.farmRepository = farmRepository;
        this.plotRepository = plotRepository;
    }

    // =====================================
    // FARM ACCESS VERIFICATION
    // =====================================

    public FarmAccessResponse checkFarmAccess(
            UUID farmId,
            String ownerSub) {

        validateOwner(ownerSub);

        Farm farm = farmRepository.findByPublicId(farmId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Farm not found"
                ));

        if (!ownerSub.equals(farm.getOwnerSub())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "FARM_NOT_OWNED"
            );
        }

        return new FarmAccessResponse(
                farm.getPublicId(),
                farm.getOwnerSub(),
                true
        );
    }

    // =====================================
    // PLOT ACCESS VERIFICATION
    // =====================================

    public PlotAccessResponse checkPlotAccess(
            UUID plotId,
            String ownerSub) {

        validateOwner(ownerSub);

        Plot plot = plotRepository.findById(plotId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Plot not found"
                ));

        Farm farm = plot.getFarm();

        if (!ownerSub.equals(farm.getOwnerSub())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "PLOT_NOT_OWNED"
            );
        }

        // Resolve plot coordinates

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

        return new PlotAccessResponse(
                plot.getId(),
                farm.getPublicId(),
                farm.getOwnerSub(),
                true,
                plot.getAreaM2(),
                latitude,
                longitude,
                locationSource,
                plot.isArchived()
        );
    }

    // =====================================
    // AUTHENTICATED OWNER VALIDATION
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
}