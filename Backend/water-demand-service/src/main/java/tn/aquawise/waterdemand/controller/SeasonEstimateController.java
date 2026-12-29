package tn.aquawise.waterdemand.controller;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tn.aquawise.waterdemand.dto.request.SeasonEstimateRequest;
import tn.aquawise.waterdemand.dto.response.SeasonEstimateResponse;
import tn.aquawise.waterdemand.service.SeasonEstimateService;

/** For MS5 only (OpenFeign through Eureka): the Gateway refuses every /internal path. */
@Hidden
@RestController
public class SeasonEstimateController {
    private final SeasonEstimateService seasons;

    public SeasonEstimateController(SeasonEstimateService seasons) {
        this.seasons = seasons;
    }

    @PostMapping("/internal/water-estimates/season")
    public SeasonEstimateResponse estimate(@RequestBody SeasonEstimateRequest request,
                                           @RequestHeader("Authorization") String token) {
        return seasons.estimate(request, token);
    }
}
