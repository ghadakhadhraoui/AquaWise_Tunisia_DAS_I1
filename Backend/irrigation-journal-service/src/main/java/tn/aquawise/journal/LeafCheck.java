package tn.aquawise.journal;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.jpa.repository.JpaRepository;

/** The answer for one leaf photo. The photo itself is not stored. */
@Entity
@Table(name = "leaf_check")
class LeafCheck {
    @Id public UUID id = UUID.randomUUID();
    @Column(nullable = false) public UUID plotId;
    @com.fasterxml.jackson.annotation.JsonIgnore public String ownerSub;
    @Column(nullable = false, length = 40) public String cropCode;
    /** UNCERTAIN for a colour check. With the experimental suggestion: CLASSIFIED, UNCERTAIN, UNSUPPORTED_CROP or MODEL_UNAVAILABLE. */
    @Column(nullable = false, length = 20) public String status = "UNCERTAIN";
    public BigDecimal greenPercent;
    public BigDecimal yellowPercent;
    public BigDecimal brownPercent;
    @Column(length = 500) public String message;
    @Column(length = 40) public String modelName = "colour-measure";
    @Column(length = 20) public String modelVersion = "2.0";
    @Column(nullable = false) public Instant createdAt = Instant.now();

    // Only for the experimental suggestion. Older checks and colour checks keep these columns empty.
    public Boolean experimental;
    /** Why there is no suggestion: LOW_SCORE, OTHER_CROP, TOO_LITTLE_PLANT or UNUSABLE_PHOTO. */
    @Column(length = 40) public String reason;
    /** The class that looks closest, never a diagnosis. */
    @Column(length = 100) public String candidateLabel;
    /** The raw score of the model, from 0 to 1. It is not the probability of a disease. */
    @Column(precision = 5, scale = 4) public BigDecimal modelScore;
    @Column(precision = 5, scale = 4) public BigDecimal modelThreshold;
    @Column(length = 300) @Convert(converter = LeafAlternatives.class) public List<LeafAlternative> alternatives;
}

record LeafAlternative(String label, BigDecimal modelScore) {}

/** Keeps the alternatives in one text column, for example "Late blight=0.0420;Leaf mold=0.0110". */
@Converter
class LeafAlternatives implements AttributeConverter<List<LeafAlternative>, String> {
    @Override
    public String convertToDatabaseColumn(List<LeafAlternative> list) {
        if (list == null) return null;
        return list.stream().map(a -> a.label() + "=" + a.modelScore().toPlainString()).collect(Collectors.joining(";"));
    }

    @Override
    public List<LeafAlternative> convertToEntityAttribute(String text) {
        if (text == null) return null;
        return Arrays.stream(text.split(";")).filter(part -> !part.isEmpty()).map(part -> part.split("="))
                .map(part -> new LeafAlternative(part[0], new BigDecimal(part[1]))).toList();
    }
}

interface LeafCheckRepository extends JpaRepository<LeafCheck, UUID> {
    List<LeafCheck> findTop20ByPlotIdOrderByCreatedAtDesc(UUID plotId);
}
