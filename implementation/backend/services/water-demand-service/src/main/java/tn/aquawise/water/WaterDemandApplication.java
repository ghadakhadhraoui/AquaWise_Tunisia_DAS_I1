package tn.aquawise.water;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.cloud.openfeign.support.SpringMvcContract;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import feign.FeignException;
import feign.RequestInterceptor;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.core.*;
import tn.aquawise.events.WaterPlanCreated;
import java.math.*;
import java.time.*;
import java.util.*;

@SpringBootApplication @EnableFeignClients
@io.swagger.v3.oas.annotations.OpenAPIDefinition(info=@io.swagger.v3.oas.annotations.info.Info(title="AquaWise MS4 - Water Demand API",version="1.0.0",description="Owner-scoped weekly and seasonal estimates using plot/setup, dated ET₀, and crop Kc retrieved through REST/OpenFeign."),security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"))
@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearerAuth",type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP,scheme="bearer",bearerFormat="JWT",description="Keycloak access token for the signed-in farmer")
public class WaterDemandApplication {
    public static void main(String[] args){SpringApplication.run(WaterDemandApplication.class,args);}
}
@Configuration class FeignAuthorization {
    @Bean RequestInterceptor forwardAuthorization(){return template->{var a=RequestContextHolder.getRequestAttributes();if(a instanceof ServletRequestAttributes s){String value=s.getRequest().getHeader("Authorization");if(value!=null)template.header("Authorization",value);}};}
}
@Configuration class WaterPlanMessaging {
    @Bean TopicExchange aquaEvents(){return new TopicExchange("aquawise.events",true,false);}
    @Bean Jackson2JsonMessageConverter jsonMessageConverter(ObjectMapper mapper){return new Jackson2JsonMessageConverter(mapper);}
}
@FeignClient(name="farm-plot-service") interface FarmClient { @GetMapping("/api/v1/plots/{id}") PlotInfo plot(@PathVariable("id") Long id); }
@FeignClient(name="agro-environment-service") interface EnvironmentClient { @GetMapping("/api/v1/environment/plots/{id}/weather") List<WeatherInfo> weather(@PathVariable("id") Long id,@RequestParam("from") LocalDate from,@RequestParam("to") LocalDate to); }
@FeignClient(name="crop-suitability-service") interface CropClient { @GetMapping("/api/v1/crops/plots/{plotId}/active") CropInfo active(@PathVariable("plotId") Long plotId,@RequestParam("stage") String stage); }
record PlotInfo(Long id,Long farmId,BigDecimal areaM2,String coordinates,IrrigationInfo irrigationSetup){}
record IrrigationInfo(String type,BigDecimal efficiency){}
record WeatherInfo(Instant fetchedAt,LocalDate forDate,BigDecimal et0Mm,String provider,boolean stale){}
record CropInfo(Long plotId,Long cropId,String cropName,LocalDate plantedOn,String stage,BigDecimal kc,String source){}
record WaterVolumes(BigDecimal etcMm,BigDecimal netM3,BigDecimal grossM3){}
final class DemandMath {
    private DemandMath(){}
    static WaterVolumes calculate(BigDecimal et0Mm,BigDecimal kc,BigDecimal areaM2,BigDecimal efficiency){
        if(et0Mm==null||kc==null||areaM2==null||efficiency==null||et0Mm.signum()<0||kc.signum()<0||areaM2.signum()<=0||efficiency.signum()<=0||efficiency.compareTo(BigDecimal.ONE)>0)throw new IllegalArgumentException("Invalid or unknown demand input");
        BigDecimal etc=et0Mm.multiply(kc);BigDecimal net=etc.multiply(areaM2).divide(BigDecimal.valueOf(1000),8,RoundingMode.HALF_UP);BigDecimal gross=net.divide(efficiency,8,RoundingMode.HALF_UP);return new WaterVolumes(etc,net,gross);
    }
}

@Entity @Table(name="week_estimates") class WeekEstimateEntity {
    @Id @GeneratedValue(strategy=GenerationType.UUID) @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.CHAR) UUID id;
    @Column(nullable=false) Long plotId; @Column(nullable=false) String ownerSub;
    @Column(name="from_date",nullable=false) LocalDate fromDate; @Column(name="to_date",nullable=false) LocalDate toDate;
    @Column(name="total_m3",nullable=false,precision=16,scale=4) BigDecimal totalM3;
    @Column(name="area_m2",nullable=false,precision=14,scale=2) BigDecimal areaM2;
    @Column(nullable=false) Long cropId; @Column(nullable=false) String cropName; @Column(nullable=false) String cropStage;
    @Column(nullable=false,precision=6,scale=3) BigDecimal kc;
    @Column(nullable=false,precision=6,scale=4) BigDecimal efficiency;
    @Column(nullable=false) Instant createdAt;
    protected WeekEstimateEntity(){}
    WeekEstimateEntity(Long plotId,String ownerSub,LocalDate from,LocalDate to,BigDecimal total,BigDecimal area,Long cropId,String cropName,String stage,BigDecimal kc,BigDecimal efficiency){this.plotId=plotId;this.ownerSub=ownerSub;this.fromDate=from;this.toDate=to;this.totalM3=total;this.areaM2=area;this.cropId=cropId;this.cropName=cropName;this.cropStage=stage;this.kc=kc;this.efficiency=efficiency;this.createdAt=Instant.now();}
}
@Entity @Table(name="daily_estimates") class DailyEstimateEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.CHAR) @Column(nullable=false) UUID weekEstimateId; @Column(nullable=false) Long plotId; @Column(nullable=false) String ownerSub;
    @Column(nullable=false) LocalDate date; @Column(name="et0_mm",precision=10,scale=3) BigDecimal et0Mm;
    @Column(nullable=false,precision=10,scale=3) BigDecimal etcMm;
    @Column(name="gross_m3",nullable=false,precision=16,scale=4) BigDecimal grossM3;
    @Column(name="net_m3",nullable=false,precision=16,scale=4) BigDecimal netM3;
    @Column(nullable=false) String weatherProvider;
    protected DailyEstimateEntity(){}
    DailyEstimateEntity(UUID weekId,Long plotId,String owner,LocalDate date,BigDecimal et0,BigDecimal etc,BigDecimal gross,BigDecimal net,String provider){this.weekEstimateId=weekId;this.plotId=plotId;this.ownerSub=owner;this.date=date;this.et0Mm=et0;this.etcMm=etc;this.grossM3=gross;this.netM3=net;this.weatherProvider=provider;}
}
interface WeekEstimateRepository extends JpaRepository<WeekEstimateEntity,UUID>{List<WeekEstimateEntity> findAllByOwnerSubAndPlotIdOrderByFromDateDesc(String ownerSub,Long plotId);Optional<WeekEstimateEntity> findByIdAndOwnerSub(UUID id,String ownerSub);}
interface DailyEstimateRepository extends JpaRepository<DailyEstimateEntity,Long>{List<DailyEstimateEntity> findAllByWeekEstimateIdOrderByDate(UUID weekEstimateId);}
@Entity @Table(name="seasonal_estimates") class SeasonalEstimateEntity {
    @Id @GeneratedValue(strategy=GenerationType.UUID) @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.CHAR) UUID id;
    @Column(nullable=false) Long plotId; @Column(nullable=false) String ownerSub;
    @Column(nullable=false) String scenario; @Column(nullable=false,length=500) String months;
    @Column(name="total_m3",nullable=false,precision=16,scale=4) BigDecimal totalM3; @Column(nullable=false,length=4000) String sourceEstimateIds;
    @Column(nullable=false) Instant createdAt;
    protected SeasonalEstimateEntity(){}
    SeasonalEstimateEntity(Long plotId,String owner,String scenario,String months,BigDecimal total,String ids){this.plotId=plotId;ownerSub=owner;this.scenario=scenario;this.months=months;totalM3=total;sourceEstimateIds=ids;createdAt=Instant.now();}
}
interface SeasonalEstimateRepository extends JpaRepository<SeasonalEstimateEntity,UUID>{List<SeasonalEstimateEntity> findAllByOwnerSubAndPlotIdOrderByCreatedAtDesc(String owner,Long plot);}

@io.swagger.v3.oas.annotations.tags.Tag(name="Water Demand",description="Validated weekly and seasonal planning estimates; persisted estimates are historical records")
@io.swagger.v3.oas.annotations.responses.ApiResponses(value={@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="400",description="Required fields or date range are invalid"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="401",description="A valid Keycloak bearer token is required"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="404",description="A referenced farmer-owned resource was not found"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="422",description="Required plot, efficiency, Kc, or daily ET₀ data is missing or invalid"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="503",description="An upstream MS1, MS2, or MS3 service is unavailable"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="500",description="Unexpected service or persistence failure")})
@RestController @RequestMapping("/api/v1/water-estimates")
class WaterDemandController {
    private final FarmClient farm;private final EnvironmentClient environment;private final CropClient crop;private final WeekEstimateRepository weeks;private final DailyEstimateRepository days;private final SeasonalEstimateRepository seasonal;private final RabbitTemplate rabbit;
    WaterDemandController(FarmClient farm,EnvironmentClient environment,CropClient crop,WeekEstimateRepository weeks,DailyEstimateRepository days,SeasonalEstimateRepository seasonal,RabbitTemplate rabbit){this.farm=farm;this.environment=environment;this.crop=crop;this.weeks=weeks;this.days=days;this.seasonal=seasonal;this.rabbit=rabbit;}
    record WeekRequest(@NotNull Long plotId,@NotBlank String stage,@NotNull LocalDate from){}
    record DailyView(LocalDate date,BigDecimal et0Mm,BigDecimal kc,BigDecimal etcMm,BigDecimal netM3,BigDecimal grossM3,String provider){}
    record EstimateInputs(BigDecimal areaM2,BigDecimal kc,BigDecimal efficiency,Long cropId,String cropName,String cropStage,String formula,String assumption){}
    record WeekView(UUID id,Long plotId,LocalDate from,LocalDate to,BigDecimal totalM3,List<DailyView> days,EstimateInputs inputs){}
    record SeasonalRequest(@NotNull Long plotId,@NotBlank String scenario,@NotEmpty List<YearMonth> months){}
    record SeasonalView(UUID id,Long plotId,String scenario,List<YearMonth> months,BigDecimal totalM3,LocalDate from,LocalDate to,List<DailyView> dailyBreakdown,String source){}
    record SeasonalSummary(UUID id,Long plotId,String scenario,List<YearMonth> months,BigDecimal totalM3,Instant createdAt){}
    @PostMapping("/week") @ResponseStatus(HttpStatus.CREATED) @Transactional WeekView week(@Valid @RequestBody WeekRequest request,@AuthenticationPrincipal Jwt jwt){
        String owner=jwt.getSubject(); LocalDate to=request.from().plusDays(6);
        PlotInfo p=farm.plot(request.plotId()); if(p.areaM2()==null||p.areaM2().signum()<=0)throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"Plot area is missing or invalid");
        if(p.irrigationSetup()==null||p.irrigationSetup().efficiency()==null)throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"Irrigation efficiency is unknown; cannot calculate gross demand");
        CropInfo c=crop.active(request.plotId(),request.stage());
        if(c.kc()==null)throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"Crop coefficient is missing");
        List<WeatherInfo> weather=environment.weather(request.plotId(),request.from(),to);
        Map<LocalDate,WeatherInfo> byDate=new HashMap<>(); for(var w:weather)if(w.forDate()!=null)byDate.putIfAbsent(w.forDate(),w);
        List<DailyView> calculated=new ArrayList<>();BigDecimal total=BigDecimal.ZERO;
        for(LocalDate date=request.from();!date.isAfter(to);date=date.plusDays(1)){
            WeatherInfo w=byDate.get(date);if(w==null||w.et0Mm()==null)throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"Missing ET0 snapshot for "+date+"; estimate was not created");
            if(w.stale())throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"ET0 snapshot for "+date+" is stale; estimate was not created");
            WaterVolumes volumes=DemandMath.calculate(w.et0Mm(),c.kc(),p.areaM2(),p.irrigationSetup().efficiency());
            total=total.add(volumes.grossM3());calculated.add(new DailyView(date,w.et0Mm(),c.kc(),volumes.etcMm(),volumes.netM3(),volumes.grossM3(),w.provider()));
        }
        var saved=weeks.save(new WeekEstimateEntity(request.plotId(),owner,request.from(),to,total,p.areaM2(),c.cropId(),c.cropName(),c.stage(),c.kc(),p.irrigationSetup().efficiency()));
        for(var d:calculated)days.save(new DailyEstimateEntity(saved.id,request.plotId(),owner,d.date(),d.et0Mm(),d.etcMm(),d.grossM3(),d.netM3(),d.provider()));
        List<WaterPlanCreated.DailyPlanItem> eventDays=calculated.stream().map(d->new WaterPlanCreated.DailyPlanItem(d.date(),d.grossM3(),d.etcMm())).toList();
        rabbit.convertAndSend("aquawise.events","water.plan.created",new WaterPlanCreated(1,UUID.randomUUID(),saved.id,saved.plotId,owner,saved.fromDate,saved.toDate,saved.totalM3,eventDays));
        return view(saved);
    }
    @GetMapping("/week/{id}") WeekView get(@PathVariable UUID id,@AuthenticationPrincipal Jwt jwt){var e=weeks.findByIdAndOwnerSub(id,jwt.getSubject()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Estimate not found"));return view(e);}
    @GetMapping("/week") List<WeekView> list(@RequestParam Long plotId,@AuthenticationPrincipal Jwt jwt){return weeks.findAllByOwnerSubAndPlotIdOrderByFromDateDesc(jwt.getSubject(),plotId).stream().map(this::view).toList();}
    @PostMapping("/seasonal") @ResponseStatus(HttpStatus.CREATED) @Transactional SeasonalView seasonal(@Valid @RequestBody SeasonalRequest in,@AuthenticationPrincipal Jwt jwt){
        List<YearMonth> months=in.months().stream().distinct().sorted().toList();
        if(months.isEmpty()||months.size()>12)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Select between one and twelve months");
        YearMonth first=months.getFirst(),last=months.getLast();LocalDate from=first.atDay(1),to=last.atEndOfMonth();
        List<WeekEstimateEntity> estimates=weeks.findAllByOwnerSubAndPlotIdOrderByFromDateDesc(jwt.getSubject(),in.plotId());
        Map<LocalDate,DailyEstimateEntity> dailyByDate=new TreeMap<>();
        for(var estimate:estimates)for(var day:days.findAllByWeekEstimateIdOrderByDate(estimate.id))if(!day.date.isBefore(from)&&!day.date.isAfter(to))dailyByDate.putIfAbsent(day.date,day);
        for(LocalDate date=from;!date.isAfter(to);date=date.plusDays(1))if(!dailyByDate.containsKey(date))throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"No stored estimate input covers "+date+"; seasonal total was not created");
        List<DailyView> detail=dailyByDate.values().stream().map(d->{BigDecimal usedKc=estimates.stream().filter(e->e.id.equals(d.weekEstimateId)).map(e->e.kc).findFirst().orElse(null);return new DailyView(d.date,d.et0Mm,usedKc,d.etcMm,d.netM3,d.grossM3,d.weatherProvider);}).toList();
        BigDecimal total=detail.stream().map(DailyView::grossM3).reduce(BigDecimal.ZERO,BigDecimal::add);
        String monthText=String.join(",",months.stream().map(YearMonth::toString).toList());
        String ids=String.join(",",dailyByDate.values().stream().map(d->d.weekEstimateId.toString()).distinct().toList());
        SeasonalEstimateEntity saved=seasonal.save(new SeasonalEstimateEntity(in.plotId(),jwt.getSubject(),in.scenario(),monthText,total,ids));
        return new SeasonalView(saved.id,saved.plotId,saved.scenario,months,total,from,to,detail,"Aggregated only from stored MS4 daily estimates; no days were interpolated.");
    }
    @GetMapping("/seasonal") List<SeasonalSummary> seasonalList(@RequestParam Long plotId,@AuthenticationPrincipal Jwt jwt){return seasonal.findAllByOwnerSubAndPlotIdOrderByCreatedAtDesc(jwt.getSubject(),plotId).stream().map(e->new SeasonalSummary(e.id,e.plotId,e.scenario,Arrays.stream(e.months.split(",")).map(YearMonth::parse).toList(),e.totalM3,e.createdAt)).toList();}
    private WeekView view(WeekEstimateEntity e){var dv=days.findAllByWeekEstimateIdOrderByDate(e.id).stream().map(d->new DailyView(d.date,d.et0Mm,e.kc,d.etcMm,d.netM3,d.grossM3,d.weatherProvider)).toList();return new WeekView(e.id,e.plotId,e.fromDate,e.toDate,e.totalM3,dv,new EstimateInputs(e.areaM2,e.kc,e.efficiency,e.cropId,e.cropName,e.cropStage,"ETc(mm)=ET0(mm)*Kc; net(m3)=ETc*area(m2)/1000; gross(m3)=net/efficiency","No effective rainfall deduction. Input weather and Kc sources are returned; calculation is a planning estimate."));}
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

@org.springframework.web.bind.annotation.RestControllerAdvice
class WaterDemandErrors {
    @org.springframework.web.bind.annotation.ExceptionHandler(FeignException.class)
    ResponseEntity<ProblemDetail> upstream(FeignException error){int status=error.status()==404?422:503;String detail=error.status()==404?"Required plot, environmental observation, planting, or crop coefficient was not found.":"A required AquaWise service is temporarily unavailable; no estimate was created.";ProblemDetail problem=ProblemDetail.forStatusAndDetail(org.springframework.http.HttpStatusCode.valueOf(status),detail);problem.setTitle("Water estimate input unavailable");return ResponseEntity.status(status).body(problem);}
}
