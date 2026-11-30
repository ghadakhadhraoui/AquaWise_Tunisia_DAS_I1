package tn.aquawise.crop;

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
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@SpringBootApplication @EnableFeignClients
@io.swagger.v3.oas.annotations.OpenAPIDefinition(info=@io.swagger.v3.oas.annotations.info.Info(title="AquaWise MS3 - Crop Suitability API",version="1.0.0",description="Crop catalogue, sourced Kc stages, farmer plantings, and transparent crop assessments. Suitability remains UNKNOWN without verified agronomic rules."),security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"))
@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearerAuth",type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP,scheme="bearer",bearerFormat="JWT",description="Keycloak access token for the signed-in farmer")
public class CropSuitabilityApplication {
    public static void main(String[] args){SpringApplication.run(CropSuitabilityApplication.class,args);}
}
@FeignClient(name="farm-plot-service") interface CropFarmClient { @GetMapping("/api/v1/plots/{id}") Map<String,Object> ownedPlot(@PathVariable("id") Long id); }
@org.springframework.context.annotation.Configuration class CropFeignAuth {
    @org.springframework.context.annotation.Bean RequestInterceptor forwardAuthorization(){return template->{var a=RequestContextHolder.getRequestAttributes();if(a instanceof ServletRequestAttributes s){String value=s.getRequest().getHeader("Authorization");if(value!=null)template.header("Authorization",value);}};}
}
@Entity @Table(name="crop_profiles")
class CropProfile {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false,unique=true) String name;
    @Column(nullable=false) String source;
    protected CropProfile(){}
    CropProfile(String name,String source){this.name=name;this.source=source;}
}
@Entity @Table(name="kc_stages",uniqueConstraints=@UniqueConstraint(columnNames={"crop_id","stage"}))
class KcStage {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) Long cropId;
    @Column(nullable=false) String stage;
    @Column(nullable=false,precision=6,scale=3) BigDecimal kc;
    protected KcStage(){}
    KcStage(Long cropId,String stage,BigDecimal kc){this.cropId=cropId;this.stage=stage;this.kc=kc;}
}
@Entity @Table(name="crop_assessments")
class CropAssessment {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) Long cropId;
    @Column(nullable=false) Long plotId;
    @Column(nullable=false) String ownerSub;
    @Column(nullable=false) String status;
    @Column(nullable=false,length=1000) String reason;
    protected CropAssessment(){}
    CropAssessment(Long cropId,Long plotId,String ownerSub,String status,String reason){this.cropId=cropId;this.plotId=plotId;this.ownerSub=ownerSub;this.status=status;this.reason=reason;}
}
@Entity @Table(name="plantings")
class Planting {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) Long plotId;
    @Column(nullable=false) Long cropId;
    @Column(nullable=false) String ownerSub;
    @Column(nullable=false) LocalDate plantedOn;
    protected Planting(){}
    Planting(Long plotId,Long cropId,String ownerSub,LocalDate plantedOn){this.plotId=plotId;this.cropId=cropId;this.ownerSub=ownerSub;this.plantedOn=plantedOn;}
}
interface CropRepository extends JpaRepository<CropProfile,Long>{}
interface KcRepository extends JpaRepository<KcStage,Long>{List<KcStage> findAllByCropIdOrderById(Long cropId);Optional<KcStage> findByCropIdAndStageIgnoreCase(Long cropId,String stage);}
interface AssessmentRepository extends JpaRepository<CropAssessment,Long>{List<CropAssessment> findAllByPlotIdAndOwnerSubOrderByIdDesc(Long plotId,String ownerSub);}
interface PlantingRepository extends JpaRepository<Planting,Long>{List<Planting> findAllByPlotIdAndOwnerSubOrderByPlantedOnDesc(Long plotId,String ownerSub);Optional<Planting> findFirstByPlotIdAndOwnerSubOrderByPlantedOnDesc(Long plotId,String ownerSub);}
record SuitabilityResult(String status,String reason){}
final class SuitabilityRules {
    private SuitabilityRules(){}
    static SuitabilityResult assess(boolean verifiedRuleset,boolean completeEvidence){
        if(!verifiedRuleset)return new SuitabilityResult("UNKNOWN","A verified crop-suitability rule set is not configured; no scientific suitability claim is made.");
        if(!completeEvidence)return new SuitabilityResult("UNKNOWN","Required environmental and planting evidence is incomplete.");
        return new SuitabilityResult("WARNING","Rules are marked verified, but no crop-specific assessment result was supplied.");
    }
}

@io.swagger.v3.oas.annotations.tags.Tag(name="Crop Suitability",description="Catalogue, Kc stages, owner-scoped plantings, and assessments")
@io.swagger.v3.oas.annotations.responses.ApiResponses(value={@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="400",description="Required fields or validation rules were not satisfied"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="401",description="A valid Keycloak bearer token is required"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="404",description="Crop, stage, or owner plot was not found"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="503",description="MS1 ownership lookup is unavailable"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="500",description="Unexpected service or persistence failure")})
@RestController @RequestMapping("/api/v1")
class CropController {
    private final CropRepository crops;private final KcRepository kc;private final AssessmentRepository assessments;private final PlantingRepository plantings;private final CropFarmClient farm;
    CropController(CropRepository crops,KcRepository kc,AssessmentRepository assessments,PlantingRepository plantings,CropFarmClient farm){this.crops=crops;this.kc=kc;this.assessments=assessments;this.plantings=plantings;this.farm=farm;}
    record CropInput(@NotBlank String name,@NotBlank String source){}
    record KcInput(@NotBlank String stage,@NotNull @DecimalMin("0") BigDecimal kc){}
    record AssessInput(@NotNull Long plotId,@NotNull Long cropId){}
    record PlantInput(@NotNull Long plotId,@NotNull Long cropId,@NotNull LocalDate plantedOn){}
    record KcView(Long id,Long cropId,String stage,BigDecimal kc){}
    record CropView(Long id,String name,String source,List<KcView> kcStages){}
    record AssessmentView(Long id,Long cropId,Long plotId,String status,String reason){}
    private static KcView kcView(KcStage row){return new KcView(row.id,row.cropId,row.stage,row.kc);}
    @GetMapping("/crops") List<CropView> catalogue(){return crops.findAll().stream().map(c->new CropView(c.id,c.name,c.source,kc.findAllByCropIdOrderById(c.id).stream().map(CropController::kcView).toList())).toList();}
    @PostMapping("/crops") @ResponseStatus(HttpStatus.CREATED) CropView createCrop(@Valid @RequestBody CropInput in){var c=crops.save(new CropProfile(in.name(),in.source()));return new CropView(c.id,c.name,c.source,List.of());}
    @PostMapping("/crops/{id}/kc-stages") @ResponseStatus(HttpStatus.CREATED) KcView addStage(@PathVariable Long id,@Valid @RequestBody KcInput in){if(!crops.existsById(id))throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,"Crop not found");return kcView(kc.save(new KcStage(id,in.stage(),in.kc())));}
    @GetMapping("/crops/{id}/kc-stages/{stage}") KcView getStage(@PathVariable Long id,@PathVariable String stage){return kcView(kc.findByCropIdAndStageIgnoreCase(id,stage).orElseThrow(()->new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,"Kc stage not found")));}
    @PostMapping("/crop-assessments") @ResponseStatus(HttpStatus.CREATED) AssessmentView assess(@Valid @RequestBody AssessInput in,@AuthenticationPrincipal Jwt jwt){farm.ownedPlot(in.plotId());if(!crops.existsById(in.cropId()))throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,"Crop not found");SuitabilityResult result=SuitabilityRules.assess(false,false);var a=assessments.save(new CropAssessment(in.cropId(),in.plotId(),jwt.getSubject(),result.status(),result.reason()));return new AssessmentView(a.id,a.cropId,a.plotId,a.status,a.reason);}
    @GetMapping("/crop-assessments/plots/{plotId}") List<AssessmentView> assessments(@PathVariable Long plotId,@AuthenticationPrincipal Jwt jwt){return assessments.findAllByPlotIdAndOwnerSubOrderByIdDesc(plotId,jwt.getSubject()).stream().map(a->new AssessmentView(a.id,a.cropId,a.plotId,a.status,a.reason)).toList();}
    @PostMapping("/plantings") @ResponseStatus(HttpStatus.CREATED) Planting planting(@Valid @RequestBody PlantInput in,@AuthenticationPrincipal Jwt jwt){farm.ownedPlot(in.plotId());if(!crops.existsById(in.cropId()))throw new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,"Crop not found");return plantings.save(new Planting(in.plotId(),in.cropId(),jwt.getSubject(),in.plantedOn()));}
    @GetMapping("/plantings/plots/{plotId}") List<Planting> plantingHistory(@PathVariable Long plotId,@AuthenticationPrincipal Jwt jwt){return plantings.findAllByPlotIdAndOwnerSubOrderByPlantedOnDesc(plotId,jwt.getSubject());}
    @GetMapping("/crops/plots/{plotId}/active") Map<String,Object> active(@PathVariable Long plotId,@RequestParam String stage,@AuthenticationPrincipal Jwt jwt){var p=plantings.findFirstByPlotIdAndOwnerSubOrderByPlantedOnDesc(plotId,jwt.getSubject()).orElseThrow(()->new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,"No planting recorded for this plot"));var c=crops.findById(p.cropId).orElseThrow();var k=kc.findByCropIdAndStageIgnoreCase(c.id,stage).orElseThrow(()->new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,"Kc stage not found"));return Map.of("plotId",plotId,"cropId",c.id,"cropName",c.name,"plantedOn",p.plantedOn,"stage",k.stage,"kc",k.kc,"source",c.source);}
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
