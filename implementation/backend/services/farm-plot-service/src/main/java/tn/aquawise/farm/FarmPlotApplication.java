package tn.aquawise.farm;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.*;

@SpringBootApplication
@io.swagger.v3.oas.annotations.OpenAPIDefinition(info=@io.swagger.v3.oas.annotations.info.Info(title="AquaWise MS1 - Farm & Plot API",version="1.0.0",description="Owner-scoped management of farms, plots, and irrigation setup. All business operations require a Keycloak JWT."),security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"))
@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearerAuth",type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP,scheme="bearer",bearerFormat="JWT",description="Keycloak access token for the signed-in farmer")
public class FarmPlotApplication {
    public static void main(String[] args) { SpringApplication.run(FarmPlotApplication.class, args); }
}

@Entity @Table(name="farms")
class Farm {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @NotBlank @Column(nullable=false) String name;
    @NotBlank @Column(nullable=false) String governorate;
    @NotBlank @Column(nullable=false) String ownerSub;
    protected Farm() {}
    Farm(String name,String governorate,String ownerSub){this.name=name;this.governorate=governorate;this.ownerSub=ownerSub;}
    boolean ownedBy(String subject){return subject!=null&&subject.equals(ownerSub);}
}
@Entity @Table(name="plots")
class Plot {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) Long farmId;
    @Column(name="area_m2",nullable=false,precision=14,scale=2) BigDecimal areaM2;
    @Column(length=160) String coordinates;
    @Column(nullable=false) String ownerSub;
    protected Plot() {}
    Plot(Long farmId,BigDecimal areaM2,String coordinates,String ownerSub){this.farmId=farmId;this.areaM2=areaM2;this.coordinates=coordinates;this.ownerSub=ownerSub;}
    boolean ownedBy(String subject){return subject!=null&&subject.equals(ownerSub);}
}
@Entity @Table(name="irrigation_setups")
class IrrigationSetup {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false,unique=true) Long plotId;
    @NotBlank @Column(nullable=false) String type;
    @DecimalMin("0.01") @DecimalMax("1.00") @Column(nullable=false,precision=5,scale=4) BigDecimal efficiency;
    @Column(nullable=false) String ownerSub;
    protected IrrigationSetup() {}
    IrrigationSetup(Long plotId,String type,BigDecimal efficiency,String ownerSub){this.plotId=plotId;this.type=type;this.efficiency=efficiency;this.ownerSub=ownerSub;}
}
interface FarmRepository extends JpaRepository<Farm,Long> { List<Farm> findAllByOwnerSubOrderById(String ownerSub); Optional<Farm> findByIdAndOwnerSub(Long id,String ownerSub); }
interface PlotRepository extends JpaRepository<Plot,Long> { List<Plot> findAllByFarmIdAndOwnerSub(Long farmId,String ownerSub); Optional<Plot> findByIdAndOwnerSub(Long id,String ownerSub); }
interface IrrigationSetupRepository extends JpaRepository<IrrigationSetup,Long> { Optional<IrrigationSetup> findByPlotIdAndOwnerSub(Long plotId,String ownerSub); }

@io.swagger.v3.oas.annotations.tags.Tag(name="Farm & Plot",description="Farmer-owned farm, plot, and irrigation setup operations")
@io.swagger.v3.oas.annotations.responses.ApiResponses(value={@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="400",description="Required fields or validation rules were not satisfied"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="401",description="A valid Keycloak bearer token is required"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="404",description="The requested farm or plot was not found for this owner"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="500",description="Unexpected service or persistence failure")})
@RestController @RequestMapping("/api/v1")
class FarmPlotController {
    private final FarmRepository farms; private final PlotRepository plots; private final IrrigationSetupRepository setups;
    FarmPlotController(FarmRepository farms,PlotRepository plots,IrrigationSetupRepository setups){this.farms=farms;this.plots=plots;this.setups=setups;}
    record FarmInput(@NotBlank String name,@NotBlank String governorate){}
    record PlotInput(@NotNull @DecimalMin("1") BigDecimal areaM2,String coordinates){}
    record SetupInput(@NotBlank String type,@NotNull @DecimalMin("0.01") @DecimalMax("1.00") BigDecimal efficiency){}
    record SetupView(String type,BigDecimal efficiency){}
    record PlotView(Long id,Long farmId,BigDecimal areaM2,String coordinates,SetupView irrigationSetup){}
    record FarmView(Long id,String name,String governorate,List<PlotView> plots){}
    private Farm ownFarm(Long id,String sub){Farm f=farms.findByIdAndOwnerSub(id,sub).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Farm not found"));if(!f.ownedBy(sub))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Farm not found");return f;}
    private Plot ownPlot(Long id,String sub){Plot p=plots.findByIdAndOwnerSub(id,sub).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Plot not found"));if(!p.ownedBy(sub))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Plot not found");return p;}
    private PlotView view(Plot p,String sub){var s=setups.findByPlotIdAndOwnerSub(p.id,sub).orElse(null);return new PlotView(p.id,p.farmId,p.areaM2,p.coordinates,s==null?null:new SetupView(s.type,s.efficiency));}
    private FarmView view(Farm f,String sub){return new FarmView(f.id,f.name,f.governorate,plots.findAllByFarmIdAndOwnerSub(f.id,sub).stream().map(p->view(p,sub)).toList());}
    @PostMapping("/farms") @ResponseStatus(HttpStatus.CREATED) FarmView create(@Valid @RequestBody FarmInput in,@AuthenticationPrincipal Jwt jwt){return view(farms.save(new Farm(in.name(),in.governorate(),jwt.getSubject())),jwt.getSubject());}
    @GetMapping("/farms") List<FarmView> list(@AuthenticationPrincipal Jwt jwt){return farms.findAllByOwnerSubOrderById(jwt.getSubject()).stream().map(f->view(f,jwt.getSubject())).toList();}
    @GetMapping("/farms/{id}") FarmView get(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt){return view(ownFarm(id,jwt.getSubject()),jwt.getSubject());}
    @PutMapping("/farms/{id}") FarmView update(@PathVariable Long id,@Valid @RequestBody FarmInput in,@AuthenticationPrincipal Jwt jwt){var f=ownFarm(id,jwt.getSubject());f.name=in.name();f.governorate=in.governorate();return view(farms.save(f),jwt.getSubject());}
    @DeleteMapping("/farms/{id}") @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="409",description="A farm with existing plots cannot be deleted because other services retain plot history") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional void delete(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt){var f=ownFarm(id,jwt.getSubject());if(!plots.findAllByFarmIdAndOwnerSub(id,jwt.getSubject()).isEmpty())throw new ResponseStatusException(HttpStatus.CONFLICT,"Farm still contains plots; deletion is blocked to preserve cross-service plot history");farms.delete(f);}
    @PostMapping("/farms/{farmId}/plots") @ResponseStatus(HttpStatus.CREATED) PlotView createPlot(@PathVariable Long farmId,@Valid @RequestBody PlotInput in,@AuthenticationPrincipal Jwt jwt){var sub=jwt.getSubject();ownFarm(farmId,sub);return view(plots.save(new Plot(farmId,in.areaM2(),in.coordinates(),sub)),sub);}
    @GetMapping("/farms/{farmId}/plots") List<PlotView> listPlots(@PathVariable Long farmId,@AuthenticationPrincipal Jwt jwt){var sub=jwt.getSubject();ownFarm(farmId,sub);return plots.findAllByFarmIdAndOwnerSub(farmId,sub).stream().map(p->view(p,sub)).toList();}
    @GetMapping("/plots/{id}") PlotView getPlot(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt){var sub=jwt.getSubject();return view(ownPlot(id,sub),sub);}
    @PutMapping("/plots/{id}") PlotView updatePlot(@PathVariable Long id,@Valid @RequestBody PlotInput in,@AuthenticationPrincipal Jwt jwt){var sub=jwt.getSubject();var plot=ownPlot(id,sub);plot.areaM2=in.areaM2();plot.coordinates=in.coordinates();return view(plots.save(plot),sub);}
    @PutMapping("/plots/{id}/irrigation-setup") PlotView setup(@PathVariable Long id,@Valid @RequestBody SetupInput in,@AuthenticationPrincipal Jwt jwt){var sub=jwt.getSubject();var p=ownPlot(id,sub);var s=setups.findByPlotIdAndOwnerSub(id,sub).orElseGet(()->new IrrigationSetup(id,in.type(),in.efficiency(),sub));s.type=in.type();s.efficiency=in.efficiency();setups.save(s);return view(p,sub);}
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
