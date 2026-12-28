package tn.aquawise.budget;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignClient;
import feign.RequestInterceptor;
import org.springframework.context.annotation.*;
import org.springframework.stereotype.Component;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.*;
import org.springframework.web.server.ResponseStatusException;
import tn.aquawise.events.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@SpringBootApplication @EnableFeignClients @EnableRabbit
@io.swagger.v3.oas.annotations.OpenAPIDefinition(info=@io.swagger.v3.oas.annotations.info.Info(title="AquaWise MS5 - Water Budget API",version="1.0.0",description="Owner-scoped declared water sources, expected deliveries, storage readings, received integration events, and demand/supply comparisons."),security=@io.swagger.v3.oas.annotations.security.SecurityRequirement(name="bearerAuth"))
@io.swagger.v3.oas.annotations.security.SecurityScheme(name="bearerAuth",type=io.swagger.v3.oas.annotations.enums.SecuritySchemeType.HTTP,scheme="bearer",bearerFormat="JWT",description="Keycloak access token for the signed-in farmer")
public class WaterBudgetApplication { public static void main(String[] args){SpringApplication.run(WaterBudgetApplication.class,args);} }
@Configuration class BudgetMessaging {
    @Bean TopicExchange aquaEvents(){return new TopicExchange("aquawise.events",true,false);}
    @Bean org.springframework.amqp.core.Queue waterPlanQueue(){return QueueBuilder.durable("ms5.water-plan.v1").build();}
    @Bean org.springframework.amqp.core.Queue irrigationQueue(){return QueueBuilder.durable("ms5.irrigation-recorded.v1").build();}
    @Bean Binding planBinding(org.springframework.amqp.core.Queue waterPlanQueue,TopicExchange aquaEvents){return BindingBuilder.bind(waterPlanQueue).to(aquaEvents).with("water.plan.created");}
    @Bean Binding irrigationBinding(org.springframework.amqp.core.Queue irrigationQueue,TopicExchange aquaEvents){return BindingBuilder.bind(irrigationQueue).to(aquaEvents).with("irrigation.recorded");}
    @Bean Jackson2JsonMessageConverter jsonMessageConverter(ObjectMapper mapper){return new Jackson2JsonMessageConverter(mapper);}
}
@Configuration class BudgetFeignAuth { @Bean RequestInterceptor budgetAuth(){return t->{var a=RequestContextHolder.getRequestAttributes();if(a instanceof ServletRequestAttributes s){var value=s.getRequest().getHeader("Authorization");if(value!=null)t.header("Authorization",value);}};} }
@FeignClient(name="water-demand-service") interface DemandClient { @GetMapping("/api/v1/water-estimates/week") List<WeekData> weeks(@RequestParam("plotId") Long plotId); }
record WeekData(UUID id,Long plotId,LocalDate from,LocalDate to,BigDecimal totalM3,List<DayData> days){}
record DayData(LocalDate date,BigDecimal et0Mm,BigDecimal kc,BigDecimal etcMm,BigDecimal netM3,BigDecimal grossM3,String provider){}

@Entity @Table(name="water_sources") class WaterSource {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false) String ownerSub; @Column(nullable=false) String type;
    @Column(name="declared_m3",precision=16,scale=3) BigDecimal declaredM3;
    protected WaterSource(){}
    WaterSource(String owner,String type,BigDecimal declared){ownerSub=owner;this.type=type;declaredM3=declared;}
}
@Entity @Table(name="deliveries") class Delivery {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @Column(nullable=false) Long sourceId;
    @Column(nullable=false) String ownerSub; @Column(nullable=false) LocalDate expectedOn; @Column(name="volume_m3",precision=16,scale=3) BigDecimal volumeM3;
    protected Delivery(){}
    Delivery(Long source,String owner,LocalDate date,BigDecimal volume){sourceId=source;ownerSub=owner;expectedOn=date;volumeM3=volume;}
}
@Entity @Table(name="storage_readings") class StorageReading {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @Column(nullable=false) Long sourceId;
    @Column(nullable=false) String ownerSub; @Column(nullable=false) Instant asOf; @Column(name="volume_m3",precision=16,scale=3) BigDecimal volumeM3;
    protected StorageReading(){}
    StorageReading(Long source,String owner,Instant asOf,BigDecimal volume){sourceId=source;ownerSub=owner;this.asOf=asOf;volumeM3=volume;}
}
@Entity @Table(name="received_events",uniqueConstraints=@UniqueConstraint(columnNames={"event_type","business_key"})) class ReceivedEvent {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.CHAR) @Column(name="event_id",nullable=false) UUID eventId; @Column(name="event_type",nullable=false) String eventType; @Column(name="business_key",nullable=false) String businessKey;
    @Column(nullable=false) Long plotId; @Column(nullable=false) String ownerSub; @Column(nullable=false) LocalDate eventDate;
    @Column(name="volume_m3",nullable=false,precision=16,scale=3) BigDecimal volumeM3;
    protected ReceivedEvent(){}
    ReceivedEvent(UUID eventId,String type,String businessKey,Long plotId,String owner,LocalDate date,BigDecimal volume){this.eventId=eventId;eventType=type;this.businessKey=businessKey;this.plotId=plotId;ownerSub=owner;eventDate=date;volumeM3=volume;}
}
interface SourceRepo extends JpaRepository<WaterSource,Long>{List<WaterSource> findAllByOwnerSub(String owner);Optional<WaterSource> findByIdAndOwnerSub(Long id,String owner);}
interface DeliveryRepo extends JpaRepository<Delivery,Long>{List<Delivery> findAllBySourceIdAndOwnerSub(Long source,String owner);List<Delivery> findAllByOwnerSub(String owner);}
interface StorageRepo extends JpaRepository<StorageReading,Long>{List<StorageReading> findAllBySourceIdAndOwnerSubOrderByAsOfDesc(Long source,String owner);List<StorageReading> findAllByOwnerSubOrderByAsOfDesc(String owner);}
interface ReceivedRepo extends JpaRepository<ReceivedEvent,Long>{boolean existsByEventTypeAndBusinessKey(String type,String businessKey);List<ReceivedEvent> findAllByOwnerSubAndPlotIdAndEventTypeAndEventDateBetween(String owner,Long plotId,String type,LocalDate from,LocalDate to);}
record BudgetResult(BigDecimal gapM3,String status){}
final class BudgetRules {
    private BudgetRules(){}
    static BudgetResult compare(BigDecimal demand,BigDecimal supply){if(demand==null||supply==null)return new BudgetResult(null,"UNKNOWN");BigDecimal gap=supply.subtract(demand);return new BudgetResult(gap,gap.signum()>=0?"SUFFICIENT":"INSUFFICIENT");}
}

@Component class BudgetEventListener {
    private final ReceivedRepo received;
    BudgetEventListener(ReceivedRepo received){this.received=received;}
    @RabbitListener(queues="ms5.water-plan.v1") @Transactional public void plan(WaterPlanCreated event){String key=event.estimateId().toString();if(event.schemaVersion()!=1||received.existsByEventTypeAndBusinessKey("water.plan.created",key))return;received.save(new ReceivedEvent(event.eventId(),"water.plan.created",key,event.plotId(),event.ownerSub(),event.from(),event.totalM3()));}
    @RabbitListener(queues="ms5.irrigation-recorded.v1") @Transactional public void irrigation(IrrigationRecorded event){String key=event.recordId().toString();if(event.schemaVersion()!=1||received.existsByEventTypeAndBusinessKey("irrigation.recorded",key))return;received.save(new ReceivedEvent(event.eventId(),"irrigation.recorded",key,event.plotId(),event.ownerSub(),event.date(),event.volumeM3()));}
}

@io.swagger.v3.oas.annotations.tags.Tag(name="Water Budget",description="Water supply records and seasonal comparison with MS4 demand")
@io.swagger.v3.oas.annotations.responses.ApiResponses(value={@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="400",description="Required fields or date range are invalid"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="401",description="A valid Keycloak bearer token is required"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="404",description="Water source was not found for this farmer"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="503",description="MS4 demand service is unavailable"),@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode="500",description="Unexpected service or persistence failure")})
@RestController @RequestMapping("/api/v1")
class BudgetController {
    private final SourceRepo sources;private final DeliveryRepo deliveries;private final StorageRepo storage;private final DemandClient demand;private final ReceivedRepo received;
    BudgetController(SourceRepo sources,DeliveryRepo deliveries,StorageRepo storage,DemandClient demand,ReceivedRepo received){this.sources=sources;this.deliveries=deliveries;this.storage=storage;this.demand=demand;this.received=received;}
    record SourceInput(@NotBlank String type,@DecimalMin("0") BigDecimal declaredM3){}
    record DeliveryInput(@NotNull LocalDate expectedOn,@DecimalMin("0") BigDecimal volumeM3){}
    record StorageInput(Instant asOf,@DecimalMin("0") BigDecimal volumeM3){}
    record SourceView(Long id,String type,BigDecimal declaredM3){}
    record DeliveryView(Long id,Long sourceId,LocalDate expectedOn,BigDecimal volumeM3){}
    record StorageView(Long id,Long sourceId,Instant asOf,BigDecimal volumeM3){}
    record BudgetView(String scenario,Long plotId,LocalDate from,LocalDate to,BigDecimal demandM3,BigDecimal supplyM3,BigDecimal actualIrrigationM3,BigDecimal gapM3,String status,String supplyExplanation,String demandExplanation){}
    @PostMapping("/water-sources") @ResponseStatus(HttpStatus.CREATED) SourceView source(@Valid @RequestBody SourceInput in,@AuthenticationPrincipal Jwt jwt){var s=sources.save(new WaterSource(jwt.getSubject(),in.type(),in.declaredM3()));return new SourceView(s.id,s.type,s.declaredM3);}
    @GetMapping("/water-sources") List<SourceView> sources(@AuthenticationPrincipal Jwt jwt){return sources.findAllByOwnerSub(jwt.getSubject()).stream().map(s->new SourceView(s.id,s.type,s.declaredM3)).toList();}
    @PostMapping("/water-sources/{id}/deliveries") @ResponseStatus(HttpStatus.CREATED) DeliveryView delivery(@PathVariable Long id,@Valid @RequestBody DeliveryInput in,@AuthenticationPrincipal Jwt jwt){var owner=jwt.getSubject();sources.findByIdAndOwnerSub(id,owner).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Water source not found"));var d=deliveries.save(new Delivery(id,owner,in.expectedOn(),in.volumeM3()));return new DeliveryView(d.id,d.sourceId,d.expectedOn,d.volumeM3);}
    @GetMapping("/water-deliveries") List<DeliveryView> allDeliveries(@AuthenticationPrincipal Jwt jwt){return deliveries.findAllByOwnerSub(jwt.getSubject()).stream().map(d->new DeliveryView(d.id,d.sourceId,d.expectedOn,d.volumeM3)).toList();}
    @PostMapping("/water-sources/{id}/storage-readings") @ResponseStatus(HttpStatus.CREATED) StorageView reading(@PathVariable Long id,@Valid @RequestBody StorageInput in,@AuthenticationPrincipal Jwt jwt){var owner=jwt.getSubject();sources.findByIdAndOwnerSub(id,owner).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Water source not found"));var r=storage.save(new StorageReading(id,owner,in.asOf()==null?Instant.now():in.asOf(),in.volumeM3()));return new StorageView(r.id,r.sourceId,r.asOf,r.volumeM3);}
    @GetMapping("/storage-readings") List<StorageView> allStorageReadings(@AuthenticationPrincipal Jwt jwt){return storage.findAllByOwnerSubOrderByAsOfDesc(jwt.getSubject()).stream().map(r->new StorageView(r.id,r.sourceId,r.asOf,r.volumeM3)).toList();}
    @GetMapping("/seasonal-water-budget") BudgetView budget(@RequestParam Long plotId,@RequestParam String scenario,@RequestParam LocalDate from,@RequestParam LocalDate to,@AuthenticationPrincipal Jwt jwt){
        if(to.isBefore(from))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"to must be on or after from");String owner=jwt.getSubject();
        List<WeekData> plans=demand.weeks(plotId);BigDecimal demandM3=plans.stream().flatMap(w->w.days().stream()).filter(d->!d.date().isBefore(from)&&!d.date().isAfter(to)).map(DayData::grossM3).reduce(BigDecimal.ZERO,BigDecimal::add);boolean hasDemand=plans.stream().flatMap(w->w.days().stream()).anyMatch(d->!d.date().isBefore(from)&&!d.date().isAfter(to));if(!hasDemand)demandM3=null;
        List<WaterSource> mine=sources.findAllByOwnerSub(owner);BigDecimal supplyM3=BigDecimal.ZERO;boolean supplyKnown=!mine.isEmpty();StringBuilder supplyNote=new StringBuilder();
        for(var s:mine){var readings=storage.findAllBySourceIdAndOwnerSubOrderByAsOfDesc(s.id,owner);BigDecimal value=readings.isEmpty()?s.declaredM3:readings.getFirst().volumeM3;if(value==null){supplyKnown=false;continue;}supplyM3=supplyM3.add(value);}
        for(var d:deliveries.findAllByOwnerSub(owner))if(!d.expectedOn.isBefore(from)&&!d.expectedOn.isAfter(to)){if(d.volumeM3==null)supplyKnown=false;else supplyM3=supplyM3.add(d.volumeM3);}
        if(supplyKnown)supplyNote.append("Latest recorded storage per source, or declared volume if no storage reading exists, plus expected deliveries in range.");
        BigDecimal actual=received.findAllByOwnerSubAndPlotIdAndEventTypeAndEventDateBetween(owner,plotId,"irrigation.recorded",from,to).stream().map(e->e.volumeM3).reduce(BigDecimal.ZERO,BigDecimal::add);
        BudgetResult result=BudgetRules.compare(demandM3,supplyKnown?supplyM3:null);
        return new BudgetView(scenario,plotId,from,to,demandM3,supplyKnown?supplyM3:null,actual,result.gapM3(),result.status(),supplyKnown?supplyNote.toString():"Unknown source, storage, or delivery volume; unavailable values were not treated as zero.",hasDemand?"Weekly MS4 daily gross estimates retrieved through OpenFeign and summed for the requested dates.":"No MS4 daily estimates are available for the requested range.");
    }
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
