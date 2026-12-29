package tn.aquawise.farmplot.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.aquawise.farmplot.dto.PlotRequest;
import tn.aquawise.farmplot.dto.PlotResponse;
import tn.aquawise.farmplot.dto.IrrigationSetupRequest;
import tn.aquawise.farmplot.entity.Farm;
import tn.aquawise.farmplot.entity.Plot;
import tn.aquawise.farmplot.entity.Plot.IrrigationMethod;
import tn.aquawise.farmplot.entity.Plot.EfficiencyKind;
import tn.aquawise.farmplot.repository.FarmRepository;
import tn.aquawise.farmplot.repository.PlotRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlotServiceTest {

    @Mock
    private PlotRepository plotRepository;

    @Mock
    private FarmRepository farmRepository;

    private PlotService service;
    private Farm farm;
    private UUID farmId;
    private UUID plotId;

    private static final String OWNER = "farmer-123";

    @BeforeEach
    void setUp() {
        service = new PlotService(plotRepository, farmRepository);

        farm = new Farm();
        farm.setName("Test Farm");
        farm.setOwnerSub(OWNER);
        farm.setAreaM2(bd("10000"));
        farm.setLatitude(bd("34.7"));
        farm.setLongitude(bd("10.7"));
        farm.prePersist();

        farmId = farm.getPublicId();
        lenient().when(farmRepository.currentArea(farmId)).thenAnswer(call -> farm.getAreaM2());
        plotId = UUID.randomUUID();
    }

    private BigDecimal bd(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    private PlotRequest request(
            String name, String area,
            String lat, String lon,
            String efficiency, String flow) {

        return new PlotRequest(
                name, bd(area), bd(lat), bd(lon),
                IrrigationMethod.DRIP,
                bd(efficiency), bd(flow)
        );
    }

    private void mockOwnedFarm() {
        when(farmRepository.findByPublicId(farmId))
                .thenReturn(Optional.of(farm));
    }

    private void mockSave() {
        when(plotRepository.save(any(Plot.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private Plot existingPlot() {
        Plot plot = new Plot();
        plot.setFarm(farm);
        plot.setName("Existing Plot");
        plot.setAreaM2(bd("3000"));
        plot.setIrrigationMethod(IrrigationMethod.DRIP);
        plot.setEfficiencyFraction(bd("0.90"));
        plot.setFlowLps(bd("2.5"));
        return plot;
    }

    private void assertInvalid(PlotRequest request) {
        mockOwnedFarm();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createPlot(farmId, request, OWNER)
        );

        assertEquals(HttpStatus.BAD_REQUEST,
                exception.getStatusCode());

        verify(plotRepository, never()).save(any(Plot.class));
    }

    @Test
    void createValidPlot() {
        mockOwnedFarm();
        mockSave();

        PlotResponse result = service.createPlot(
                farmId,
                request("Olive Plot", "5000",
                        "35.1", "10.2", "0.90", "2.5"),
                OWNER
        );

        assertEquals("Olive Plot", result.name());
        assertEquals(farmId, result.farmId());
        assertEquals(bd("5000"), result.areaM2());
        assertEquals("PLOT", result.locationSource());
        assertEquals(EfficiencyKind.DECLARED,
                result.efficiencyKind());

        verify(plotRepository).save(any(Plot.class));
    }

    @Test
    void rejectMissingName() {
        assertInvalid(request(null, "5000",
                null, null, "0.90", "2.5"));
    }

    @Test
    void rejectZeroArea() {
        assertInvalid(request("Plot", "0",
                null, null, "0.90", "2.5"));
    }

    @Test
    void rejectNegativeArea() {
        assertInvalid(request("Plot", "-100",
                null, null, "0.90", "2.5"));
    }

    @Test
    void rejectInvalidEfficiency() {
        assertInvalid(request("Plot", "5000",
                null, null, "1.5", "2.5"));
    }

    @Test
    void rejectInvalidFlow() {
        assertInvalid(request("Plot", "5000",
                null, null, "0.90", "0"));
    }

    @Test
    void rejectIncompleteCoordinates() {
        assertInvalid(request("Plot", "5000",
                "34.7", null, "0.90", "2.5"));
    }

    @Test
    void rejectInvalidLatitude() {
        assertInvalid(request("Plot", "5000",
                "91", "10.7", "0.90", "2.5"));
    }

    @Test
    void rejectInvalidLongitude() {
        assertInvalid(request("Plot", "5000",
                "34.7", "181", "0.90", "2.5"));
    }

    @Test
    void rejectAreaExceedingFarm() {
        mockOwnedFarm();

        when(plotRepository.findAllByFarm_PublicId(farmId))
                .thenReturn(List.of(existingPlot()));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.createPlot(
                        farmId,
                        request("Large Plot", "8000",
                                null, null, "0.90", "2.5"),
                        OWNER)
        );

        assertEquals(HttpStatus.CONFLICT,
                exception.getStatusCode());

        assertEquals("PLOT_AREA_EXCEEDS_FARM",
                exception.getReason());

        verify(plotRepository, never()).save(any(Plot.class));
    }

    @Test
    void useFarmLocationWhenPlotLocationMissing() {
        mockOwnedFarm();
        mockSave();

        PlotResponse result = service.createPlot(
                farmId,
                request("Plot", "5000",
                        null, null, "0.90", "2.5"),
                OWNER
        );

        assertEquals("FARM", result.locationSource());
        assertEquals(farm.getLatitude(), result.latitude());
        assertEquals(farm.getLongitude(), result.longitude());
    }

    @Test
    void unknownEfficiencyRemainsNull() {
        mockOwnedFarm();
        mockSave();

        PlotResponse result = service.createPlot(
                farmId,
                request("Plot", "5000",
                        null, null, null, "2.5"),
                OWNER
        );

        assertNull(result.efficiencyFraction());
        assertEquals(EfficiencyKind.UNKNOWN,
                result.efficiencyKind());
    }

    @Test
    void rejectAccessByAnotherFarmer() {
        when(plotRepository.findById(plotId))
                .thenReturn(Optional.of(existingPlot()));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getPlotById(plotId, "other-farmer")
        );

        assertEquals(HttpStatus.FORBIDDEN,
                exception.getStatusCode());
    }

    @Test
    void returnNotFoundForUnknownPlot() {
        when(plotRepository.findById(plotId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getPlotById(plotId, OWNER)
        );

        assertEquals(HttpStatus.NOT_FOUND,
                exception.getStatusCode());
    }

    @Test
    void updateIrrigationSetup() {
        Plot plot = existingPlot();

        when(plotRepository.findById(plotId))
                .thenReturn(Optional.of(plot));

        mockSave();

        IrrigationSetupRequest request =
                new IrrigationSetupRequest(
                        IrrigationMethod.SPRINKLER,
                        bd("0.85"),
                        bd("3.0")
                );

        PlotResponse result = service.updateIrrigationSetup(
                plotId, request, OWNER
        );

        assertEquals(IrrigationMethod.SPRINKLER,
                result.irrigationMethod());

        assertEquals(bd("0.85"), result.efficiencyFraction());
        assertEquals(bd("3.0"), result.flowLps());
        assertEquals(EfficiencyKind.DECLARED,
                result.efficiencyKind());

        verify(plotRepository).save(plot);
    }

    // =====================================
    // ARCHIVE
    // =====================================

    @Test
    void archivedPlotFreesItsLandAndIsNeverDeleted() {
        Plot plot = existingPlot();
        plot.setAreaM2(bd("8000"));
        when(plotRepository.findById(plotId)).thenReturn(Optional.of(plot));
        when(plotRepository.findAllByFarm_PublicId(farmId)).thenReturn(List.of(plot));
        when(farmRepository.findByPublicId(farmId)).thenReturn(Optional.of(farm));
        mockSave();

        assertThrows(ResponseStatusException.class, () -> service.createPlot(
                farmId, request("Plot B", "3000", null, null, null, null), OWNER));

        assertTrue(service.setArchived(plotId, true, OWNER).archived());

        assertEquals("Plot B", service.createPlot(
                farmId, request("Plot B", "3000", null, null, null, null), OWNER).name());
        verify(plotRepository, never()).delete(any());
    }

    @Test
    void archivedPlotCannotReturnWhenItsLandIsUsedAgain() {
        Plot plot = existingPlot();
        plot.setAreaM2(bd("8000"));
        plot.setArchived(true);
        Plot other = existingPlot();
        other.setAreaM2(bd("3000"));
        when(plotRepository.findById(plotId)).thenReturn(Optional.of(plot));
        when(plotRepository.findAllByFarm_PublicId(farmId)).thenReturn(List.of(plot, other));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.setArchived(plotId, false, OWNER));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertTrue(plot.isArchived());
    }

    @Test
    void onlyTheOwnerCanArchive() {
        when(plotRepository.findById(plotId)).thenReturn(Optional.of(existingPlot()));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.setArchived(plotId, true, "someone-else"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(plotRepository, never()).save(any());
    }
}
