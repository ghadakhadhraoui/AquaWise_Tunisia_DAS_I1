package tn.aquawise.farmplot.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import tn.aquawise.farmplot.dto.FarmAccessResponse;
import tn.aquawise.farmplot.dto.PlotAccessResponse;
import tn.aquawise.farmplot.entity.Farm;
import tn.aquawise.farmplot.entity.Plot;
import tn.aquawise.farmplot.repository.FarmRepository;
import tn.aquawise.farmplot.repository.PlotRepository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InternalAccessServiceTest {

    @Mock
    private FarmRepository farmRepository;

    @Mock
    private PlotRepository plotRepository;

    private InternalAccessService internalAccessService;

    private Farm farm;
    private Plot plot;

    private UUID farmId;
    private UUID plotId;

    private static final String OWNER = "farmer-test-001";
    private static final String OTHER_OWNER = "farmer-test-002";

    @BeforeEach
    void setUp() {

        internalAccessService = new InternalAccessService(
                farmRepository,
                plotRepository
        );

        farm = new Farm();

        farm.setName("Test Farm");
        farm.setOwnerSub(OWNER);
        farm.setAreaM2(new BigDecimal("10000"));
        farm.setLatitude(new BigDecimal("34.7"));
        farm.setLongitude(new BigDecimal("10.7"));

        farm.prePersist();

        farmId = farm.getPublicId();
        plotId = UUID.randomUUID();

        plot = new Plot();

        plot.setFarm(farm);
        plot.setName("Test Plot");
        plot.setAreaM2(new BigDecimal("5000"));

        // Simulate the UUID normally assigned by JPA
        ReflectionTestUtils.setField(
                plot, "id", plotId
        );
    }

    // Helper methods

    private void mockFarmLookup() {

        when(farmRepository.findByPublicId(farmId))
                .thenReturn(Optional.of(farm));
    }

    private void mockPlotLookup() {

        when(plotRepository.findById(plotId))
                .thenReturn(Optional.of(plot));
    }

    private void assertStatus(
            HttpStatus status,
            String reason,
            Executable action) {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        action
                );

        assertEquals(status, exception.getStatusCode());
        assertEquals(reason, exception.getReason());
    }

    // Test 1: Authorize the farm owner

    @Test
    void shouldAllowFarmOwner() {

        mockFarmLookup();

        FarmAccessResponse response =
                internalAccessService.checkFarmAccess(
                        farmId,
                        OWNER
                );

        assertTrue(response.allowed());
        assertEquals(farmId, response.farmId());
        assertEquals(OWNER, response.ownerSub());
    }

    // Test 2: Authorize the plot owner

    @Test
    void shouldAllowPlotOwner() {

        mockPlotLookup();

        PlotAccessResponse response =
                internalAccessService.checkPlotAccess(
                        plotId,
                        OWNER
                );

        assertTrue(response.allowed());
        assertEquals(plotId, response.plotId());
        assertEquals(farmId, response.farmId());
        assertEquals(OWNER, response.ownerSub());

        assertEquals(
                new BigDecimal("5000"),
                response.areaM2()
        );

        assertEquals("FARM", response.locationSource());
        assertEquals(farm.getLatitude(), response.latitude());
        assertEquals(farm.getLongitude(), response.longitude());
    }

    // Test 3: Prefer plot coordinates

    @Test
    void shouldPreferPlotCoordinates() {

        plot.setLatitude(new BigDecimal("35.8"));
        plot.setLongitude(new BigDecimal("10.6"));

        mockPlotLookup();

        PlotAccessResponse response =
                internalAccessService.checkPlotAccess(
                        plotId,
                        OWNER
                );

        assertEquals("PLOT", response.locationSource());

        assertEquals(
                new BigDecimal("35.8"),
                response.latitude()
        );

        assertEquals(
                new BigDecimal("10.6"),
                response.longitude()
        );
    }

    // Test 4: Handle missing geographic information

    @Test
    void shouldHandleMissingCoordinates() {

        farm.setLatitude(null);
        farm.setLongitude(null);

        mockPlotLookup();

        PlotAccessResponse response =
                internalAccessService.checkPlotAccess(
                        plotId,
                        OWNER
                );

        assertTrue(response.allowed());
        assertNull(response.latitude());
        assertNull(response.longitude());
        assertNull(response.locationSource());
    }

    // Test 5: Reject unauthorized farm access

    @Test
    void shouldRejectOtherFarmerAccessToFarm() {

        mockFarmLookup();

        assertStatus(
                HttpStatus.FORBIDDEN,
                "FARM_NOT_OWNED",
                () -> internalAccessService.checkFarmAccess(
                        farmId,
                        OTHER_OWNER
                )
        );
    }

    // Test 6: Reject unauthorized plot access

    @Test
    void shouldRejectOtherFarmerAccessToPlot() {

        mockPlotLookup();

        assertStatus(
                HttpStatus.FORBIDDEN,
                "PLOT_NOT_OWNED",
                () -> internalAccessService.checkPlotAccess(
                        plotId,
                        OTHER_OWNER
                )
        );
    }

    // Test 7: Handle unknown farm

    @Test
    void shouldReturnNotFoundForUnknownFarm() {

        when(farmRepository.findByPublicId(farmId))
                .thenReturn(Optional.empty());

        assertStatus(
                HttpStatus.NOT_FOUND,
                "Farm not found",
                () -> internalAccessService.checkFarmAccess(
                        farmId,
                        OWNER
                )
        );
    }

    // Test 8: Handle unknown plot

    @Test
    void shouldReturnNotFoundForUnknownPlot() {

        when(plotRepository.findById(plotId))
                .thenReturn(Optional.empty());

        assertStatus(
                HttpStatus.NOT_FOUND,
                "Plot not found",
                () -> internalAccessService.checkPlotAccess(
                        plotId,
                        OWNER
                )
        );
    }

    // Test 9: Reject missing authenticated identity

    @Test
    void shouldRejectMissingAuthenticatedOwner() {

        assertStatus(
                HttpStatus.UNAUTHORIZED,
                "Valid authenticated user required",
                () -> internalAccessService.checkFarmAccess(
                        farmId,
                        null
                )
        );

        assertStatus(
                HttpStatus.UNAUTHORIZED,
                "Valid authenticated user required",
                () -> internalAccessService.checkPlotAccess(
                        plotId,
                        null
                )
        );

        verifyNoInteractions(
                farmRepository,
                plotRepository
        );
    }

    // Test 10: Protect legacy data without assigned owner

    @Test
    void shouldRejectAccessToUnassignedFarmAndPlot() {

        farm.setOwnerSub(null);

        mockFarmLookup();
        mockPlotLookup();

        assertStatus(
                HttpStatus.FORBIDDEN,
                "FARM_NOT_OWNED",
                () -> internalAccessService.checkFarmAccess(
                        farmId,
                        OWNER
                )
        );

        assertStatus(
                HttpStatus.FORBIDDEN,
                "PLOT_NOT_OWNED",
                () -> internalAccessService.checkPlotAccess(
                        plotId,
                        OWNER
                )
        );
    }
}