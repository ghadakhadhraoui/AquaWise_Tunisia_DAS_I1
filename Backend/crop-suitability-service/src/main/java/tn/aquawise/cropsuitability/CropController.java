package tn.aquawise.cropsuitability;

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

@FeignClient(name="ms1-farm-plot") interface CropFarmClient { @GetMapping("/internal/plots/{id}/access") Map<String,Object> ownedPlot(@PathVariable("id") UUID id); }
@org.springframework.context.annotation.Configuration class CropFeignAuth {
    @org.springframework.context.annotation.Bean RequestInterceptor forwardAuthorization(){return template->{var a=RequestContextHolder.getRequestAttributes();if(a instanceof ServletRequestAttributes s){String value=s.getRequest().getHeader("Authorization");if(value!=null)template.header("Authorization",value);}};}
}
@Entity @Table(name="crop_profiles")
class CropProfile {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false,unique=true) String name;
    @Column(nullable=false) String source;
    /** Season data. Null for a crop added by hand: its daily Kc is then unknown, never guessed. */
    @Column(unique=true) String code;
    String plantingMonths;
    Integer stageIniDays;
    Integer stageDevDays;
    Integer stageMidDays;
    Integer stageLateDays;
    @Column(precision=6,scale=3) BigDecimal kcIni;
    @Column(precision=6,scale=3) BigDecimal kcMid;
    @Column(precision=6,scale=3) BigDecimal kcEnd;
    BigDecimal tempOptMinC;
    BigDecimal tempOptMaxC;
    BigDecimal tempAbsMinC;
    BigDecimal tempAbsMaxC;
    BigDecimal phMin;
    BigDecimal phMax;
    String sourceStages;
    String sourceKc;
    String sourceEcology;
    @Column(length=500) String localNote;
    Integer version;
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
    @Column(nullable=false) UUID plotId;
    @Column(nullable=false) String ownerSub;
    @Column(nullable=false) String status;
    @Column(nullable=false,length=1000) String reason;
    LocalDate plantingDate;
    Integer profileVersion;
    @ElementCollection(fetch=FetchType.EAGER) @CollectionTable(name="crop_assessment_checks") @OrderColumn
    List<SuitabilityCheck> checks=new ArrayList<>();
    protected CropAssessment(){}
    CropAssessment(Long cropId,UUID plotId,String ownerSub,String status,String reason){this.cropId=cropId;this.plotId=plotId;this.ownerSub=ownerSub;this.status=status;this.reason=reason;}
}
@Entity @Table(name="plantings")
@com.fasterxml.jackson.annotation.JsonAutoDetect(fieldVisibility = com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility.ANY)
class Planting {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) UUID plotId;
    @Column(nullable=false) Long cropId;
    @Column(nullable=false) String ownerSub;
    @Column(nullable=false) LocalDate plantedOn;
    /** The identifier that MS4 and MS5 use. */
    @Column(unique=true) UUID publicId;
    UUID farmId;
    /** ACTIVE, then HARVESTED or ABANDONED. */
    String status;
    Integer profileVersion;
    /** Same as plotId while ACTIVE, then null: the database refuses two active plantings on one plot. */
    @com.fasterxml.jackson.annotation.JsonIgnore @Column(unique=true) UUID activePlotId;
    protected Planting(){}
    Planting(UUID plotId,UUID farmId,CropProfile crop,String ownerSub,LocalDate plantedOn){this.plotId=plotId;this.farmId=farmId;this.cropId=crop.id;this.profileVersion=crop.version;this.ownerSub=ownerSub;this.plantedOn=plantedOn;this.publicId=UUID.randomUUID();this.status="ACTIVE";this.activePlotId=plotId;}
}
interface CropRepository extends JpaRepository<CropProfile,Long>{org.springframework.data.domain.Page<CropProfile> findByNameContainingIgnoreCaseOrderById(String query, org.springframework.data.domain.Pageable pageable);Optional<CropProfile> findByCode(String code);Optional<CropProfile> findByNameIgnoreCase(String name);}
interface KcRepository extends JpaRepository<KcStage,Long>{List<KcStage> findAllByCropIdOrderById(Long cropId);Optional<KcStage> findByCropIdAndStageIgnoreCase(Long cropId,String stage);}
interface AssessmentRepository extends JpaRepository<CropAssessment,Long>{List<CropAssessment> findAllByPlotIdAndOwnerSubOrderByIdDesc(UUID plotId,String ownerSub);}
interface PlantingRepository extends JpaRepository<Planting,Long>{List<Planting> findAllByPlotIdAndOwnerSubOrderByPlantedOnDesc(UUID plotId,String ownerSub);Optional<Planting> findByActivePlotIdAndOwnerSub(UUID plotId,String ownerSub);Optional<Planting> findFirstByPlotIdAndOwnerSubOrderByPlantedOnDesc(UUID plotId,String ownerSub);Optional<Planting> findByPublicId(UUID publicId);List<Planting> findByPublicIdIsNull();boolean existsByActivePlotId(UUID plotId);}
@io.swagger.v3.oas.annotations.tags.Tag(name="Crop Suitability",description="Catalogue, Kc stages, owner-scoped plantings, and assessments")
@io.swagger.v3.oas.annotations.responses.ApiResponses(value={@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="403",description="Not a farmer, or the plot or planting of another farmer"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="409",description="Already planted, already closed, or an archived plot"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="400",description="Required fields or validation rules were not satisfied"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="401",description="A valid Keycloak bearer token is required"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="404",description="Crop, stage, or owner plot was not found"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="503",description="MS1 ownership lookup is unavailable"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="500",description="Unexpected service or persistence failure")})
@RestController @RequestMapping("/api/v1")
class CropController {
    private final CropRepository crops;private final KcRepository kc;private final AssessmentRepository assessments;private final PlantingRepository plantings;private final CropFarmClient farm;private final SuitabilityChecks checks;
    CropController(CropRepository crops,KcRepository kc,AssessmentRepository assessments,PlantingRepository plantings,CropFarmClient farm,SuitabilityChecks checks){this.checks=checks;this.crops=crops;this.kc=kc;this.assessments=assessments;this.plantings=plantings;this.farm=farm;}
    @ExceptionHandler(feign.FeignException.class)
    org.springframework.http.ResponseEntity<Void> ownershipFailure(feign.FeignException e) {
        return org.springframework.http.ResponseEntity.status(switch(e.status()) {
            case 401, 403, 404 -> e.status();
            default -> 503;
        }).build();
    }
    record CropInput(@NotBlank String name,@NotNull String source){}
    record KcInput(@NotBlank String stage,@NotNull @DecimalMin("0") BigDecimal kc){}
    record AssessInput(@NotNull UUID plotId,@NotNull Long cropId,LocalDate plantingDate){}
    record StatusInput(@NotNull @Pattern(regexp="HARVESTED|ABANDONED") String status){}
    record PlantInput(@NotNull UUID plotId,@NotNull Long cropId,@NotNull LocalDate plantedOn){}
    record KcView(Long id,Long cropId,String stage,BigDecimal kc){}
    record CropView(Long id,String name,String source,List<KcView> kcStages,String code,String plantingMonths,Integer seasonDays,String localNote){}
    record AssessmentView(Long id,Long cropId,UUID plotId,String status,String reason,LocalDate plantingDate,Integer profileVersion,List<SuitabilityCheck> checks,String note){}
    static final java.time.ZoneId TUNIS=java.time.ZoneId.of("Africa/Tunis");
    static org.springframework.web.server.ResponseStatusException error(HttpStatus status,String message){return new org.springframework.web.server.ResponseStatusException(status,message);}
    static Planting owned(PlantingRepository plantings,UUID id,Jwt jwt){
        var p=plantings.findByPublicId(id).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Planting not found"));
        if(!p.ownerSub.equals(jwt.getSubject()))throw error(HttpStatus.FORBIDDEN,"This planting belongs to another user.");
        return p;
    }
    private CropProfile crop(Long id){return crops.findById(id).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Crop not found"));}
    private static BigDecimal decimal(Object value){return value==null?null:new BigDecimal(value.toString());}
    private CropView cropView(CropProfile c){return new CropView(c.id,c.name,c.source,kc.findAllByCropIdOrderById(c.id).stream().map(CropController::kcView).toList(),c.code,c.plantingMonths,CropSeason.hasSeason(c)?CropSeason.length(c):null,c.localNote);}
    private static AssessmentView assessmentView(CropAssessment a){return new AssessmentView(a.id,a.cropId,a.plotId,a.status,a.reason,a.plantingDate,a.profileVersion,a.checks,"These checks are a first screen. They are not advice from an agronomist.");}
    private static KcView kcView(KcStage row){return new KcView(row.id,row.cropId,row.stage,row.kc);}
    @io.swagger.v3.oas.annotations.Operation(summary="Crop catalogue with its FAO-56 values") @GetMapping("/crops") List<CropView> catalogue(){return crops.findAll().stream().map(c->cropView(c)).toList();}
    @io.swagger.v3.oas.annotations.Operation(summary="Add a crop of your own, without a season") @PostMapping("/crops") @ResponseStatus(HttpStatus.CREATED) CropView createCrop(@Valid @RequestBody CropInput in){var c=crops.save(new CropProfile(in.name(),in.source()));return cropView(c);}
    @io.swagger.v3.oas.annotations.Operation(summary="Add a Kc stage to a crop that a farmer added") @PostMapping("/crops/{id}/kc-stages") @ResponseStatus(HttpStatus.CREATED) KcView addStage(@PathVariable Long id,@Valid @RequestBody KcInput in){if(crop(id).code!=null)throw error(HttpStatus.FORBIDDEN,"The reference crops are shared by every farmer and cannot be changed.");return kcView(kc.save(new KcStage(id,in.stage(),in.kc())));}
    @io.swagger.v3.oas.annotations.Operation(summary="Read one Kc stage") @GetMapping("/crops/{id}/kc-stages/{stage}") KcView getStage(@PathVariable Long id,@PathVariable String stage){return kcView(kc.findByCropIdAndStageIgnoreCase(id,stage).orElseThrow(()->new org.springframework.web.server.ResponseStatusException(HttpStatus.NOT_FOUND,"Kc stage not found")));}
    /** Three explained checks. A warning is not a ban, and there is no score or "best crop". */
    @io.swagger.v3.oas.annotations.Operation(summary="Check a crop for a plot: planting month, season temperature, soil pH") @PostMapping("/crop-assessments") @ResponseStatus(HttpStatus.CREATED) AssessmentView assess(@Valid @RequestBody AssessInput in,@AuthenticationPrincipal Jwt jwt){
        var plot=farm.ownedPlot(in.plotId());
        var crop=crop(in.cropId());
        LocalDate date=in.plantingDate()==null?LocalDate.now(TUNIS):in.plantingDate();
        List<SuitabilityCheck> results=checks.run(crop,date,in.plotId(),decimal(plot.get("latitude")),decimal(plot.get("longitude")));
        String reason=results.stream().map(c->c.name+" "+c.result+": "+c.reason).collect(java.util.stream.Collectors.joining(" | "));
        var a=new CropAssessment(in.cropId(),in.plotId(),jwt.getSubject(),SuitabilityChecks.summary(results),reason.length()>1000?reason.substring(0,1000):reason);
        a.plantingDate=date;a.profileVersion=crop.version;a.checks.addAll(results);
        return assessmentView(assessments.save(a));
    }
    @io.swagger.v3.oas.annotations.Operation(summary="Earlier checks of a plot") @GetMapping("/crop-assessments/plots/{plotId}") List<AssessmentView> assessments(@PathVariable UUID plotId,@AuthenticationPrincipal Jwt jwt){return assessments.findAllByPlotIdAndOwnerSubOrderByIdDesc(plotId,jwt.getSubject()).stream().map(CropController::assessmentView).toList();}
    @io.swagger.v3.oas.annotations.Operation(summary="Plant a crop. One active planting per plot") @PostMapping("/plantings") @ResponseStatus(HttpStatus.CREATED) Planting planting(@Valid @RequestBody PlantInput in,@AuthenticationPrincipal Jwt jwt){
        var plot=farm.ownedPlot(in.plotId());
        var crop=crop(in.cropId());
        if(Boolean.TRUE.equals(plot.get("archived")))throw error(HttpStatus.CONFLICT,"This plot is archived.");
        if(plantings.existsByActivePlotId(in.plotId()))throw error(HttpStatus.CONFLICT,"This plot already has an active planting. Close it first.");
        UUID farmId=plot.get("farmId")==null?null:UUID.fromString(plot.get("farmId").toString());
        try{return plantings.saveAndFlush(new Planting(in.plotId(),farmId,crop,jwt.getSubject(),in.plantedOn()));}
        catch(org.springframework.dao.DataIntegrityViolationException e){throw error(HttpStatus.CONFLICT,"This plot already has an active planting.");}
    }
    @io.swagger.v3.oas.annotations.Operation(summary="Plantings of a plot, newest first") @GetMapping("/plantings") List<Planting> plantingsOf(@RequestParam UUID plotId,@AuthenticationPrincipal Jwt jwt){return plantingHistory(plotId,jwt);}
    /** Only forward: a closed planting stays closed. */
    @io.swagger.v3.oas.annotations.Operation(summary="Close a planting: HARVESTED or ABANDONED") @PatchMapping("/plantings/{id}/status") Planting close(@PathVariable UUID id,@Valid @RequestBody StatusInput in,@AuthenticationPrincipal Jwt jwt){
        var p=owned(plantings,id,jwt);
        if(!"ACTIVE".equals(p.status))throw error(HttpStatus.CONFLICT,"This planting is already closed.");
        p.status=in.status();p.activePlotId=null;
        return plantings.save(p);
    }
    @io.swagger.v3.oas.annotations.Operation(summary="Plantings of a plot, newest first") @GetMapping("/plantings/plots/{plotId}") List<Planting> plantingHistory(@PathVariable UUID plotId,@AuthenticationPrincipal Jwt jwt){
        var verified=farm.ownedPlot(plotId);
        var found=plantings.findAllByPlotIdAndOwnerSubOrderByPlantedOnDesc(plotId,jwt.getSubject());
        var old=found.stream().filter(p->p.farmId==null).toList(); // Saved before the farm was kept: ask MS1 once
        if(!old.isEmpty()){
            Object farmId=verified.get("farmId");
            if(farmId!=null){old.forEach(p->p.farmId=UUID.fromString(farmId.toString()));plantings.saveAll(old);}
        }
        return found;
    }
    @io.swagger.v3.oas.annotations.Operation(summary="Search the catalogue by name") @GetMapping("/crops/search")
    org.springframework.data.domain.Page<CropView> search(@RequestParam(defaultValue="") String query,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        if (page < 0 || size < 1 || size > 100) throw error(HttpStatus.BAD_REQUEST,"Invalid page or size");
        return crops.findByNameContainingIgnoreCaseOrderById(query.trim(),
                org.springframework.data.domain.PageRequest.of(page,size)).map(this::cropView);
    }

    @io.swagger.v3.oas.annotations.Operation(summary="Read one crop") @GetMapping("/crops/{id}")
    CropView detail(@PathVariable Long id) { return cropView(crop(id)); }

    @io.swagger.v3.oas.annotations.Operation(summary="Kc stages of a crop") @GetMapping("/crops/{id}/kc-stages")
    List<KcView> stages(@PathVariable Long id) { return detail(id).kcStages(); }

    private Planting activePlanting(UUID plotId, Jwt jwt) {
        farm.ownedPlot(plotId);
        return plantings.findByActivePlotIdAndOwnerSub(plotId,jwt.getSubject())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND,"No active planting"));
    }

    record DailyKcView(UUID plotId, Long cropId, String cropName, LocalDate plantedOn,
                       int daysSincePlanting, String stage, BigDecimal kc) {}

    @io.swagger.v3.oas.annotations.Operation(summary="Kc of a day for the active planting") @GetMapping("/crops/plots/{plotId}/daily-kc")
    DailyKcView dailyKc(@PathVariable UUID plotId, @AuthenticationPrincipal Jwt jwt) {
        var planting = activePlanting(plotId,jwt);
        var crop = crop(planting.cropId);
        var today = LocalDate.now(java.time.ZoneId.of("Africa/Tunis"));
        var day = CropSeason.hasSeason(crop) ? CropSeason.day(crop,planting.plantedOn,today) : null;
        if (day == null) throw error(HttpStatus.UNPROCESSABLE_CONTENT,"No coefficient for this day");
        return new DailyKcView(plotId,crop.id,crop.name,planting.plantedOn,day.dayIndex()-1,day.stage(),day.kc());
    }

    @io.swagger.v3.oas.annotations.Operation(summary="Active planting of a plot") @GetMapping(value="/crops/plots/{plotId}/active",params="!stage")
    Map<String,Object> current(@PathVariable UUID plotId, @RequestParam(defaultValue="6") BigDecimal et0,
                               @AuthenticationPrincipal Jwt jwt) {
        if (et0.signum()<0) throw error(HttpStatus.BAD_REQUEST,"ET0 must be nonnegative");
        var day = dailyKc(plotId,jwt);
        return Map.of("plotId",plotId,"cropId",day.cropId(),"cropName",day.cropName(),"plantedOn",day.plantedOn(),
                "daysSincePlanting",day.daysSincePlanting(),"currentStage",day.stage(),"kc",day.kc(),
                "et0",et0,"et",day.kc().multiply(et0),"source",crop(day.cropId()).source);
    }

    @io.swagger.v3.oas.annotations.Operation(summary="Active planting of a plot with the Kc of one stage") @GetMapping(value="/crops/plots/{plotId}/active",params="stage")
    Map<String,Object> active(@PathVariable UUID plotId,@RequestParam String stage,@AuthenticationPrincipal Jwt jwt) {
        var p=activePlanting(plotId,jwt);
        var c=crop(p.cropId);
        var k=kc.findByCropIdAndStageIgnoreCase(c.id,stage).orElseThrow(()->error(HttpStatus.NOT_FOUND,"Kc stage not found"));
        return Map.of("plotId",plotId,"cropId",c.id,"cropName",c.name,"plantedOn",p.plantedOn,"stage",k.stage,"kc",k.kc,"source",c.source);
    }
}

@org.springframework.context.annotation.Configuration
class ApiSecurityConfiguration {
    @org.springframework.context.annotation.Bean
    org.springframework.security.web.SecurityFilterChain apiSecurity(org.springframework.security.config.annotation.web.builders.HttpSecurity http) throws Exception {
        return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a
                .requestMatchers("/hello", "/actuator/health", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(org.springframework.security.config.Customizer.withDefaults())).build();
    }
}
