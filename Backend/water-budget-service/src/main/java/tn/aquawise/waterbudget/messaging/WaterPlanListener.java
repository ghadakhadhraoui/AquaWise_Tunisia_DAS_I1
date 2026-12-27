package tn.aquawise.waterbudget.messaging;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.List;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Communication asynchrone : MS5 ecoute les plans d'eau publies par MS4. */
@Service
public class WaterPlanListener {

    private final PlanDayRepository days;
    private final ProcessedEventRepository processed;
    private final JsonMapper json = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public WaterPlanListener(PlanDayRepository days, ProcessedEventRepository processed) {
        this.days = days;
        this.processed = processed;
    }

    public record Day(String date, Double cropUseM3, Double grossM3) {}

    public record PlanEvent(String eventId, String planId, int revision, List<Day> days) {}

    @RabbitListener(queues = "ms5.water-plan")
    @Transactional
    public void receive(Message message) {
        PlanEvent event;
        try {
            event = json.readValue(message.getBody(), PlanEvent.class);
        } catch (RuntimeException e) {
            throw new AmqpRejectAndDontRequeueException("JSON invalide", e);
        }
        if (event.eventId() == null || event.planId() == null || event.days() == null) {
            throw new AmqpRejectAndDontRequeueException("Champs obligatoires manquants");
        }
        // Meme message recu deux fois : on ne fait rien
        if (processed.existsById(event.eventId())) {
            return;
        }
        // Une revision plus recente existe deja : on ignore l'ancienne
        if (!days.existsByPlanIdAndRevisionGreaterThan(event.planId(), event.revision())) {
            days.deleteByPlanId(event.planId());
            for (Day day : event.days()) {
                PlanDayCopy copy = new PlanDayCopy();
                copy.setPlanId(event.planId());
                copy.setRevision(event.revision());
                copy.setPlanDate(LocalDate.parse(day.date()));
                copy.setCropUseM3(day.cropUseM3());
                copy.setGrossM3(day.grossM3());
                days.save(copy);
            }
        }
        processed.save(new ProcessedEvent(event.eventId()));
    }
}

@Configuration
class RabbitConfig {
    @Bean
    Declarables waterPlanBindings() {
        TopicExchange exchange = new TopicExchange("aquawise.events");
        Queue queue = new Queue("ms5.water-plan", true);
        return new Declarables(exchange, queue,
                BindingBuilder.bind(queue).to(exchange).with("water.plan.created"),
                BindingBuilder.bind(queue).to(exchange).with("water.plan.revised"));
    }
}

@Entity
@Table(name = "plan_day_copy")
class PlanDayCopy {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String planId;
    private int revision;
    private LocalDate planDate;
    private Double cropUseM3;
    private Double grossM3;

    public Long getId() { return id; }
    public String getPlanId() { return planId; }
    public void setPlanId(String planId) { this.planId = planId; }
    public int getRevision() { return revision; }
    public void setRevision(int revision) { this.revision = revision; }
    public LocalDate getPlanDate() { return planDate; }
    public void setPlanDate(LocalDate planDate) { this.planDate = planDate; }
    public Double getCropUseM3() { return cropUseM3; }
    public void setCropUseM3(Double cropUseM3) { this.cropUseM3 = cropUseM3; }
    public Double getGrossM3() { return grossM3; }
    public void setGrossM3(Double grossM3) { this.grossM3 = grossM3; }
}

@Entity
@Table(name = "processed_event")
class ProcessedEvent {
    @Id
    private String eventId;

    protected ProcessedEvent() {}

    ProcessedEvent(String eventId) { this.eventId = eventId; }
}

interface PlanDayRepository extends JpaRepository<PlanDayCopy, Long> {
    boolean existsByPlanIdAndRevisionGreaterThan(String planId, int revision);
    void deleteByPlanId(String planId);
}

interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {}

@RestController
@RequestMapping("/api/water-plans")
@Tag(name = "Water Plans", description = "Plans recus de MS4 par RabbitMQ")
class WaterPlanController {
    private final PlanDayRepository days;

    WaterPlanController(PlanDayRepository days) { this.days = days; }

    @Operation(summary = "Voir les jours de plan recus")
    @GetMapping
    public List<PlanDayCopy> all() {
        return days.findAll();
    }
}
