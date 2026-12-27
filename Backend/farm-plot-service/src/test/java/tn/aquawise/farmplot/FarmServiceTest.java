package tn.aquawise.farmplot.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import tn.aquawise.farmplot.dto.FarmRequest;
import tn.aquawise.farmplot.dto.FarmResponse;
import tn.aquawise.farmplot.entity.Farm;
import tn.aquawise.farmplot.repository.FarmRepository;
import tn.aquawise.farmplot.repository.PlotRepository;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FarmServiceTest {

    @Mock
    private FarmRepository farmRepository;

    @Mock
    private PlotRepository plotRepository;

    private FarmService farmService;

    private static final String OWNER = "farmer-test-001";

    @BeforeEach
    void setUp() {

        farmService = new FarmService(
                farmRepository,
                plotRepository
        );
    }

    // Test 1: Create a valid farm and assign its owner

    @Test
    void shouldCreateFarmWithAuthenticatedOwner() {

        FarmRequest request = new FarmRequest(
                "  Test Farm  ",
                new BigDecimal("34.700000"),
                new BigDecimal("10.700000"),
                new BigDecimal("50000.00")
        );

        when(farmRepository.save(any(Farm.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0));

        FarmResponse response =
                farmService.createFarmV1(request, OWNER);

        ArgumentCaptor<Farm> captor =
                ArgumentCaptor.forClass(Farm.class);

        verify(farmRepository).save(captor.capture());

        Farm savedFarm = captor.getValue();

        assertEquals(OWNER, savedFarm.getOwnerSub());
        assertEquals("Test Farm", savedFarm.getName());
        assertEquals(
                new BigDecimal("50000.00"),
                savedFarm.getAreaM2()
        );
        assertEquals("Test Farm", response.name());
    }

    // Test 2: Farm area is optional

    @Test
    void shouldAllowFarmWithoutArea() {

        FarmRequest request = new FarmRequest(
                "Farm Without Area",
                new BigDecimal("34.7"),
                new BigDecimal("10.7"),
                null
        );

        when(farmRepository.save(any(Farm.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0));

        FarmResponse response =
                farmService.createFarmV1(request, OWNER);

        assertNull(response.areaM2());

        verify(farmRepository).save(any(Farm.class));
    }

    // Test 3: Reject an empty farm name

    @Test
    void shouldRejectBlankFarmName() {

        FarmRequest request = new FarmRequest(
                " ",
                new BigDecimal("34.7"),
                new BigDecimal("10.7"),
                new BigDecimal("5000")
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> farmService.createFarmV1(
                                request, OWNER)
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(farmRepository);
    }

    // Test 4: Reject negative farm area

    @Test
    void shouldRejectNegativeFarmArea() {

        FarmRequest request = new FarmRequest(
                "Invalid Farm",
                new BigDecimal("34.7"),
                new BigDecimal("10.7"),
                new BigDecimal("-100")
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> farmService.createFarmV1(
                                request, OWNER)
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(farmRepository);
    }

    // Test 5: Reject invalid latitude

    @Test
    void shouldRejectInvalidLatitude() {

        FarmRequest request = new FarmRequest(
                "Invalid Location",
                new BigDecimal("95"),
                new BigDecimal("10.7"),
                new BigDecimal("5000")
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> farmService.createFarmV1(
                                request, OWNER)
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(farmRepository);
    }

    // Test 6: Reject missing coordinates

    @Test
    void shouldRejectMissingCoordinates() {

        FarmRequest request = new FarmRequest(
                "Missing Coordinates",
                null,
                null,
                new BigDecimal("5000")
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> farmService.createFarmV1(
                                request, OWNER)
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(farmRepository);
    }

    // Test 7: Reject a missing authenticated owner

    @Test
    void shouldRejectMissingOwner() {

        FarmRequest request = new FarmRequest(
                "Test Farm",
                new BigDecimal("34.7"),
                new BigDecimal("10.7"),
                new BigDecimal("5000")
        );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> farmService.createFarmV1(
                                request, null)
                );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(farmRepository);
    }

    // Test 8: Retrieve only farms belonging to the owner

    @Test
    void shouldRetrieveOnlyOwnedFarms() {

        Farm farm = new Farm();

        farm.setName("Owned Farm");
        farm.setOwnerSub(OWNER);
        farm.setAreaM2(new BigDecimal("5000"));

        when(farmRepository.findAllByOwnerSub(OWNER))
                .thenReturn(List.of(farm));

        List<FarmResponse> farms =
                farmService.getAllFarmsV1(OWNER);

        assertEquals(1, farms.size());
        assertEquals("Owned Farm", farms.get(0).name());

        verify(farmRepository).findAllByOwnerSub(OWNER);
        verify(farmRepository, never()).findAll();
    }
}