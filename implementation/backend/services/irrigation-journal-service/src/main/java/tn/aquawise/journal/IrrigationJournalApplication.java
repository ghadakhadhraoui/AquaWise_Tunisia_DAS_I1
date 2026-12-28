package tn.aquawise.journal;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignClient;
import feign.RequestInterceptor;
import org.springframework.context.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.MultiValueMap;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tn.aquawise.events.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.*;
import java.time.*;
import java.util.*;

@SpringBootApplication @EnableRabbit @EnableFeignClients
@io.swagger.v3.oas.annotations.OpenAPIDefinition(info=@io.swagger.v3.oas.annotations.info.Info(title="AquaWise MS6 - Irrigation Journal API",version="1.0.0",description="Owner-scoped actual irrigation records, consumed plan days, differences, and optional leaf-screening boundary."),security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"))
@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearerAuth",type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP,scheme="bearer",bearerFormat="JWT",description="Keycloak access token for the signed-in farmer")
public class IrrigationJournalApplication { public static void main(String[] args){SpringApplication.run(IrrigationJournalApplication.class,args);} }
@FeignClient(name="farm-plot-service") interface JournalFarmClient { @GetMapping("/api/v1/plots/{id}") Map<String,Object> ownedPlot(@PathVariable("id") Long id); }
@Configuration class JournalFeignAuth {
    @Bean RequestInterceptor forwardAuthorization(){return template->{var a=RequestContextHolder.getRequestAttributes();if(a instanceof ServletRequestAttributes s){String value=s.getRequest().getHeader("Authorization");if(value!=null)template.header("Authorization",value);}};}
}
@Configuration class JournalMessaging {
    @Bean TopicExchange aquaEvents(){return new TopicExchange("aquawise.events",true,false);}
    @Bean org.springframework.amqp.core.Queue journalWaterPlanQueue(){return QueueBuilder.durable("ms6.water-plan.v1").build();}
    @Bean Binding journalPlanBinding(org.springframework.amqp.core.Queue journalWaterPlanQueue,TopicExchange aquaEvents){return BindingBuilder.bind(journalWaterPlanQueue).to(aquaEvents).with("water.plan.created");}
    @Bean Jackson2JsonMessageConverter jsonMessageConverter(ObjectMapper mapper){return new Jackson2JsonMessageConverter(mapper);}
    @Bean RestClient leafScreeningClient(@Value("${leaf-screening.url:http://localhost:8000}") String url){return RestClient.builder().baseUrl(url).build();}
}
@Entity @Table(name="irrigation_records") class IrrigationRecordEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) Long plotId; @Column(nullable=false) String ownerSub; @Column(nullable=false) LocalDate date;
    @Column(name="volume_m3",nullable=false,precision=16,scale=3) BigDecimal volumeM3;
    protected IrrigationRecordEntity(){}
    IrrigationRecordEntity(Long plotId,String owner,LocalDate date,BigDecimal volume){this.plotId=plotId;ownerSub=owner;this.date=date;volumeM3=volume;}
}
@Entity @Table(name="plan_days",uniqueConstraints=@UniqueConstraint(columnNames={"plot_id","owner_sub","date"})) class PlanDayEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) Long plotId; @Column(nullable=false) String ownerSub; @Column(nullable=false) LocalDate date;
    @Column(name="planned_m3",nullable=false,precision=16,scale=3) BigDecimal plannedM3; @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.CHAR) @Column(nullable=false) UUID estimateId;
    protected PlanDayEntity(){}
    PlanDayEntity(Long plotId,String owner,LocalDate date,BigDecimal amount,UUID estimate){this.plotId=plotId;ownerSub=owner;this.date=date;plannedM3=amount;estimateId=estimate;}
}
@Entity @Table(name="differences",uniqueConstraints=@UniqueConstraint(columnNames={"irrigationRecordId"})) class DifferenceEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) Long irrigationRecordId; @Column(name="delta_m3",nullable=false,precision=16,scale=3) BigDecimal deltaM3;
    @Column(nullable=false) boolean flagged; @Column(nullable=false) String ownerSub; @Column(nullable=false) Long plotId; @Column(nullable=false) LocalDate date;
    protected DifferenceEntity(){}
    DifferenceEntity(Long recordId,BigDecimal delta,boolean flagged,String owner,Long plotId,LocalDate date){irrigationRecordId=recordId;deltaM3=delta;this.flagged=flagged;ownerSub=owner;this.plotId=plotId;this.date=date;}
}
@Entity @Table(name="leaf_checks") class LeafCheckEntity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) Long plotId; @Column(nullable=false) String ownerSub; @Column(nullable=false) String label; @Column(nullable=false) Instant takenAt;
    @Column(nullable=false) boolean preliminary;
    protected LeafCheckEntity(){}
    LeafCheckEntity(Long plotId,String owner,String label,Instant takenAt,boolean preliminary){this.plotId=plotId;ownerSub=owner;this.label=label;this.takenAt=takenAt;this.preliminary=preliminary;}
}
@Entity @Table(name="received_events",uniqueConstraints=@UniqueConstraint(columnNames={"event_type","business_key"})) class JournalEventReceipt {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.CHAR) @Column(name="event_id",nullable=false) UUID eventId;@Column(name="event_type",nullable=false)String eventType;@Column(name="business_key",nullable=false)String businessKey;
    protected JournalEventReceipt(){} JournalEventReceipt(UUID id,String type,String key){eventId=id;eventType=type;businessKey=key;}
}
interface IrrigationRepo extends JpaRepository<IrrigationRecordEntity,Long>{List<IrrigationRecordEntity> findAllByPlotIdAndOwnerSubOrderByDateDesc(Long plot,String owner);Optional<IrrigationRecordEntity> findByIdAndOwnerSub(Long id,String owner);}
interface PlanDayRepo extends JpaRepository<PlanDayEntity,Long>{Optional<PlanDayEntity> findByPlotIdAndOwnerSubAndDate(Long plot,String owner,LocalDate date);List<PlanDayEntity> findAllByPlotIdAndOwnerSubAndDateBetweenOrderByDate(Long plot,String owner,LocalDate from,LocalDate to);}
interface DifferenceRepo extends JpaRepository<DifferenceEntity,Long>{Optional<DifferenceEntity> findByIrrigationRecordIdAndOwnerSub(Long id,String owner);List<DifferenceEntity> findAllByPlotIdAndOwnerSubOrderByDateDesc(Long plot,String owner);}
interface LeafCheckRepo extends JpaRepository<LeafCheckEntity,Long>{List<LeafCheckEntity> findAllByPlotIdAndOwnerSubOrderByTakenAtDesc(Long plot,String owner);}
interface JournalReceiptRepo extends JpaRepository<JournalEventReceipt,Long>{boolean existsByEventTypeAndBusinessKey(String type,String key);}
record CalculatedDifference(BigDecimal deltaM3,boolean flagged){}
final class DifferenceRules {
    private DifferenceRules(){}
    static CalculatedDifference compare(BigDecimal planned,BigDecimal actual,BigDecimal threshold){
        if(planned==null||actual==null||threshold==null||threshold.signum()<0)throw new IllegalArgumentException("Planned amount, actual amount and threshold are required");
        BigDecimal delta=actual.subtract(planned);boolean flagged=planned.signum()==0?delta.abs().signum()>0:delta.abs().compareTo(planned.abs().multiply(threshold))>0;return new CalculatedDifference(delta,flagged);
    }
}

@Component class JournalPlanListener {
    private final JournalReceiptRepo receipts;private final PlanDayRepo plans;
    JournalPlanListener(JournalReceiptRepo receipts,PlanDayRepo plans){this.receipts=receipts;this.plans=plans;}
    @RabbitListener(queues="ms6.water-plan.v1") @Transactional public void planned(WaterPlanCreated event){String key=event.estimateId().toString();if(event.schemaVersion()!=1||receipts.existsByEventTypeAndBusinessKey("water.plan.created",key))return;receipts.save(new JournalEventReceipt(event.eventId(),"water.plan.created",key));for(var d:event.dailyPlan()){var p=plans.findByPlotIdAndOwnerSubAndDate(event.plotId(),event.ownerSub(),d.date()).orElseGet(()->new PlanDayEntity(event.plotId(),event.ownerSub(),d.date(),d.plannedM3(),event.estimateId()));p.plannedM3=d.plannedM3();p.estimateId=event.estimateId();plans.save(p);}}
}

@io.swagger.v3.oas.annotations.tags.Tag(name="Irrigation Journal",description="Actual irrigation history and comparisons to plans received from MS4")
@io.swagger.v3.oas.annotations.responses.ApiResponses(value={@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="400",description="Required fields or image upload are invalid"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="401",description="A valid Keycloak bearer token is required"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="404",description="Irrigation record or farmer-owned plot was not found"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="503",description="MS1 or optional leaf screening is unavailable"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="500",description="Unexpected service or persistence failure")})
@RestController @RequestMapping("/api/v1")
class IrrigationController {
    private final IrrigationRepo records;private final PlanDayRepo plans;private final DifferenceRepo differences;private final LeafCheckRepo leafChecks;private final JournalReceiptRepo receipts;private final RabbitTemplate rabbit;private final RestClient leafClient;private final BigDecimal deviation;private final JournalFarmClient farm;
    IrrigationController(IrrigationRepo records,PlanDayRepo plans,DifferenceRepo differences,LeafCheckRepo leafChecks,JournalReceiptRepo receipts,RabbitTemplate rabbit,RestClient leafClient,JournalFarmClient farm,@Value("${aquawise.irrigation.deviation-threshold:0.10}") BigDecimal deviation){this.records=records;this.plans=plans;this.differences=differences;this.leafChecks=leafChecks;this.receipts=receipts;this.rabbit=rabbit;this.leafClient=leafClient;this.farm=farm;this.deviation=deviation;}
    record RecordInput(@NotNull Long plotId,@NotNull LocalDate date,@NotNull @DecimalMin("0") BigDecimal volumeM3){}
    record DifferenceView(BigDecimal deltaM3,boolean flagged,BigDecimal plannedM3,BigDecimal actualM3){}
    record RecordView(Long id,Long plotId,LocalDate date,BigDecimal volumeM3,DifferenceView difference){}
    record ScreeningResponse(String label,Instant takenAt,boolean preliminary,boolean modelAvailable,String modelId){}
    @PostMapping("/irrigation-records") @ResponseStatus(HttpStatus.CREATED) @Transactional RecordView record(@Valid @RequestBody RecordInput in,@AuthenticationPrincipal Jwt jwt){farm.ownedPlot(in.plotId());String owner=jwt.getSubject();var saved=records.save(new IrrigationRecordEntity(in.plotId(),owner,in.date(),in.volumeM3()));var planned=plans.findByPlotIdAndOwnerSubAndDate(in.plotId(),owner,in.date()).orElse(null);DifferenceView diff=null;if(planned!=null){CalculatedDifference calc=DifferenceRules.compare(planned.plannedM3,in.volumeM3(),deviation);var d=differences.save(new DifferenceEntity(saved.id,calc.deltaM3(),calc.flagged(),owner,in.plotId(),in.date()));diff=new DifferenceView(d.deltaM3,d.flagged,planned.plannedM3,in.volumeM3());}rabbit.convertAndSend("aquawise.events","irrigation.recorded",new IrrigationRecorded(1,UUID.randomUUID(),UUID.nameUUIDFromBytes((saved.id+":"+owner).getBytes()),in.plotId(),owner,in.date(),in.volumeM3()));return new RecordView(saved.id,in.plotId(),in.date(),in.volumeM3(),diff);}
    @GetMapping("/irrigation-records") List<RecordView> records(@RequestParam Long plotId,@AuthenticationPrincipal Jwt jwt){String owner=jwt.getSubject();return records.findAllByPlotIdAndOwnerSubOrderByDateDesc(plotId,owner).stream().map(r->toView(r,owner)).toList();}
    @GetMapping("/irrigation-records/{id}") RecordView record(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt){return toView(records.findByIdAndOwnerSub(id,jwt.getSubject()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Irrigation record not found")),jwt.getSubject());}
    @GetMapping("/irrigation-records/{id}/difference") DifferenceView difference(@PathVariable Long id,@AuthenticationPrincipal Jwt jwt){var d=differences.findByIrrigationRecordIdAndOwnerSub(id,jwt.getSubject()).orElse(null);if(d==null)return null;return new DifferenceView(d.deltaM3,d.flagged,null,null);}
    @GetMapping("/plan-days") List<PlanDayEntity> planDays(@RequestParam Long plotId,@RequestParam LocalDate from,@RequestParam LocalDate to,@AuthenticationPrincipal Jwt jwt){return plans.findAllByPlotIdAndOwnerSubAndDateBetweenOrderByDate(plotId,jwt.getSubject(),from,to);}
    @GetMapping("/differences") List<DifferenceEntity> differences(@RequestParam Long plotId,@AuthenticationPrincipal Jwt jwt){return differences.findAllByPlotIdAndOwnerSubOrderByDateDesc(plotId,jwt.getSubject());}
    @PostMapping(value="/leaf-checks/screen",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @ResponseStatus(HttpStatus.CREATED) ScreeningResponse screen(@RequestParam Long plotId,@RequestPart("file") MultipartFile file,@AuthenticationPrincipal Jwt jwt){farm.ownedPlot(plotId);if(file.isEmpty()||file.getSize()>5*1024*1024)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Image must be non-empty and no larger than 5 MB");String type=file.getContentType();if(type==null||!Set.of("image/jpeg","image/png","image/webp").contains(type))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Only JPEG, PNG, and WebP images are accepted");try{var builder=new MultipartBodyBuilder();builder.part("file",file.getResource()).filename(Objects.requireNonNullElse(file.getOriginalFilename(),"leaf-image"));@SuppressWarnings("unchecked") Map<String,Object> result=leafClient.post().uri("/screen").contentType(MediaType.MULTIPART_FORM_DATA).body(builder.build()).retrieve().body(Map.class);String label=Objects.toString(result.get("label"),"unknown");Instant at=Instant.parse(Objects.toString(result.getOrDefault("takenAt",Instant.now().toString())));boolean preliminary=Boolean.TRUE.equals(result.get("preliminary"));var saved=leafChecks.save(new LeafCheckEntity(plotId,jwt.getSubject(),label,at,preliminary));return new ScreeningResponse(saved.label,saved.takenAt,saved.preliminary,Boolean.TRUE.equals(result.get("modelAvailable")),Objects.toString(result.get("modelId"),"unavailable"));}catch(org.springframework.web.client.RestClientResponseException e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Leaf screening is unavailable: "+e.getStatusText());}catch(Exception e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Leaf screening service is unavailable");}}
    @GetMapping("/leaf-checks") List<LeafCheckEntity> leafChecks(@RequestParam Long plotId,@AuthenticationPrincipal Jwt jwt){return leafChecks.findAllByPlotIdAndOwnerSubOrderByTakenAtDesc(plotId,jwt.getSubject());}
    private RecordView toView(IrrigationRecordEntity r,String owner){var d=differences.findByIrrigationRecordIdAndOwnerSub(r.id,owner).orElse(null);var p=plans.findByPlotIdAndOwnerSubAndDate(r.plotId,owner,r.date).orElse(null);return new RecordView(r.id,r.plotId,r.date,r.volumeM3,d==null?null:new DifferenceView(d.deltaM3,d.flagged,p==null?null:p.plannedM3,r.volumeM3));}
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
