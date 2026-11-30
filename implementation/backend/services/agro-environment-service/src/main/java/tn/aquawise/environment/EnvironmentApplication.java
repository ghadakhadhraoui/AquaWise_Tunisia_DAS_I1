package tn.aquawise.environment;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignClient;
import feign.RequestInterceptor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@SpringBootApplication @EnableFeignClients
@io.swagger.v3.oas.annotations.OpenAPIDefinition(info=@io.swagger.v3.oas.annotations.info.Info(title="AquaWise MS2 - Agro-Environment API",version="1.0.0",description="Owner-scoped dated weather/ET₀, rainfall, and soil observations with source and freshness information."),security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"))
@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearerAuth",type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP,scheme="bearer",bearerFormat="JWT",description="Keycloak access token for the signed-in farmer")
public class EnvironmentApplication {
    public static void main(String[] args) { SpringApplication.run(EnvironmentApplication.class,args); }
}
@FeignClient(name="farm-plot-service") interface EnvironmentFarmClient { @GetMapping("/api/v1/plots/{id}") Map<String,Object> ownedPlot(@PathVariable("id") Long id); }
@org.springframework.context.annotation.Configuration class EnvironmentFeignAuth {
    @org.springframework.context.annotation.Bean RequestInterceptor forwardAuthorization(){return template->{var a=RequestContextHolder.getRequestAttributes();if(a instanceof ServletRequestAttributes s){String value=s.getRequest().getHeader("Authorization");if(value!=null)template.header("Authorization",value);}};}
}
@Entity @Table(name="weather_snapshots")
class WeatherSnapshot {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) Long plotId;
    @Column(nullable=false) String ownerSub;
    @Column(nullable=false) Instant fetchedAt;
    @Column(nullable=false) LocalDate forDate;
    @Column(name="et0_mm",precision=10,scale=3) BigDecimal et0Mm;
    @Column(nullable=false) String provider;
    protected WeatherSnapshot() {}
    WeatherSnapshot(Long plotId,String ownerSub,Instant fetchedAt,LocalDate forDate,BigDecimal et0Mm,String provider){this.plotId=plotId;this.ownerSub=ownerSub;this.fetchedAt=fetchedAt;this.forDate=forDate;this.et0Mm=et0Mm;this.provider=provider;}
}
@Entity @Table(name="climate_summaries")
class ClimateSummary {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) Long plotId;
    @Column(nullable=false) String ownerSub;
    @Column(nullable=false) Integer month;
    @Column(precision=10,scale=2) BigDecimal rainMm;
    @Column(nullable=false) String source;
    @Column(nullable=false) Instant recordedAt;
    protected ClimateSummary() {}
    ClimateSummary(Long plotId,String ownerSub,Integer month,BigDecimal rainMm,String source){this.plotId=plotId;this.ownerSub=ownerSub;this.month=month;this.rainMm=rainMm;this.source=source;this.recordedAt=Instant.now();}
}
@Entity @Table(name="soil_observations")
class SoilObservation {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) Long plotId;
    @Column(nullable=false) String ownerSub;
    @Column(nullable=false) String texture;
    @Column(precision=5,scale=2) BigDecimal ph;
    @Column(nullable=false) String source;
    @Column(nullable=false) Instant observedAt;
    protected SoilObservation() {}
    SoilObservation(Long plotId,String ownerSub,String texture,BigDecimal ph,String source,Instant observedAt){this.plotId=plotId;this.ownerSub=ownerSub;this.texture=texture;this.ph=ph;this.source=source;this.observedAt=observedAt;}
}
interface WeatherRepository extends JpaRepository<WeatherSnapshot,Long>{List<WeatherSnapshot> findTop10ByPlotIdAndOwnerSubOrderByFetchedAtDesc(Long plotId,String ownerSub);Optional<WeatherSnapshot> findFirstByPlotIdAndOwnerSubOrderByFetchedAtDesc(Long plotId,String ownerSub);List<WeatherSnapshot> findAllByPlotIdAndOwnerSubAndForDateBetweenOrderByForDate(Long plotId,String ownerSub,LocalDate from,LocalDate to);}
interface ClimateRepository extends JpaRepository<ClimateSummary,Long>{List<ClimateSummary> findAllByPlotIdAndOwnerSubOrderByMonth(Long plotId,String ownerSub);}
interface SoilRepository extends JpaRepository<SoilObservation,Long>{List<SoilObservation> findAllByPlotIdAndOwnerSubOrderByObservedAtDesc(Long plotId,String ownerSub);}
final class EnvironmentFreshness {
    private EnvironmentFreshness(){}
    static boolean stale(Instant fetchedAt,Instant now,Duration maximumAge){return fetchedAt==null||fetchedAt.isBefore(now.minus(maximumAge));}
}

@io.swagger.v3.oas.annotations.tags.Tag(name="Agro-Environment",description="Dated, sourced environmental observations for an owned plot")
@io.swagger.v3.oas.annotations.responses.ApiResponses(value={@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="400",description="Invalid date range or observation fields"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="401",description="A valid Keycloak bearer token is required"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="404",description="Plot not found for this farmer"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="503",description="MS1 ownership lookup is unavailable"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="500",description="Unexpected service or persistence failure")})
@RestController @RequestMapping("/api/v1/environment/plots/{plotId}")
class EnvironmentController {
    private final WeatherRepository weather; private final ClimateRepository climate; private final SoilRepository soil; private final EnvironmentFarmClient farm;
    EnvironmentController(WeatherRepository weather,ClimateRepository climate,SoilRepository soil,EnvironmentFarmClient farm){this.weather=weather;this.climate=climate;this.soil=soil;this.farm=farm;}
    record WeatherInput(Instant fetchedAt,LocalDate forDate,@DecimalMin("0") BigDecimal et0Mm,@NotBlank String provider){}
    record ClimateInput(@NotNull @Min(1) @Max(12) Integer month,@DecimalMin("0") BigDecimal rainMm,@NotBlank String source){}
    record SoilInput(@NotBlank String texture,@DecimalMin("0") @DecimalMax("14") BigDecimal ph,@NotBlank String source,Instant observedAt){}
    record WeatherView(Instant fetchedAt,LocalDate forDate,BigDecimal et0Mm,String provider,boolean stale){}
    record EnvironmentView(Long plotId,List<WeatherView> weather,List<ClimateSummary> climate,List<SoilObservation> soil,boolean dataMissing){}
    @GetMapping EnvironmentView get(@PathVariable Long plotId,@AuthenticationPrincipal Jwt jwt){String sub=jwt.getSubject();var snapshots=weather.findTop10ByPlotIdAndOwnerSubOrderByFetchedAtDesc(plotId,sub);var soilRows=soil.findAllByPlotIdAndOwnerSubOrderByObservedAtDesc(plotId,sub);Instant now=Instant.now();return new EnvironmentView(plotId,snapshots.stream().map(w->new WeatherView(w.fetchedAt,w.forDate,w.et0Mm,w.provider,EnvironmentFreshness.stale(w.fetchedAt,now,Duration.ofHours(48)))).toList(),climate.findAllByPlotIdAndOwnerSubOrderByMonth(plotId,sub),soilRows,snapshots.isEmpty()&&soilRows.isEmpty());}
    @GetMapping("/weather") List<WeatherView> weatherForDates(@PathVariable Long plotId,@RequestParam LocalDate from,@RequestParam LocalDate to,@AuthenticationPrincipal Jwt jwt){if(to.isBefore(from)||to.isAfter(from.plusMonths(18)))throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid weather date range");Instant now=Instant.now();return weather.findAllByPlotIdAndOwnerSubAndForDateBetweenOrderByForDate(plotId,jwt.getSubject(),from,to).stream().map(w->new WeatherView(w.fetchedAt,w.forDate,w.et0Mm,w.provider,EnvironmentFreshness.stale(w.fetchedAt,now,Duration.ofHours(48)))).toList();}
    @PostMapping("/weather") @ResponseStatus(HttpStatus.CREATED) WeatherView addWeather(@PathVariable Long plotId,@Valid @RequestBody WeatherInput in,@AuthenticationPrincipal Jwt jwt){farm.ownedPlot(plotId);Instant fetched=in.fetchedAt()==null?Instant.now():in.fetchedAt();LocalDate forDate=in.forDate()==null?fetched.atZone(ZoneOffset.UTC).toLocalDate():in.forDate();var w=weather.save(new WeatherSnapshot(plotId,jwt.getSubject(),fetched,forDate,in.et0Mm(),in.provider()));return new WeatherView(w.fetchedAt,w.forDate,w.et0Mm,w.provider,false);}
    @PostMapping("/climate") @ResponseStatus(HttpStatus.CREATED) ClimateSummary addClimate(@PathVariable Long plotId,@Valid @RequestBody ClimateInput in,@AuthenticationPrincipal Jwt jwt){farm.ownedPlot(plotId);return climate.save(new ClimateSummary(plotId,jwt.getSubject(),in.month(),in.rainMm(),in.source()));}
    @PostMapping("/soil") @ResponseStatus(HttpStatus.CREATED) SoilObservation addSoil(@PathVariable Long plotId,@Valid @RequestBody SoilInput in,@AuthenticationPrincipal Jwt jwt){farm.ownedPlot(plotId);return soil.save(new SoilObservation(plotId,jwt.getSubject(),in.texture(),in.ph(),in.source(),in.observedAt()==null?Instant.now():in.observedAt()));}
}

@org.springframework.context.annotation.Configuration
class ApiSecurityConfiguration {
    @org.springframework.context.annotation.Bean
    org.springframework.security.web.SecurityFilterChain apiSecurity(org.springframework.security.config.annotation.web.builders.HttpSecurity http) throws Exception {
        return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a
                .requestMatchers("/actuator/health", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(org.springframework.security.config.Customizer.withDefaults())).build();
    }
}
