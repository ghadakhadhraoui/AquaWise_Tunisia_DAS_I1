package tn.aquawise.environment;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Temporary references only, not MS1 Farm entities. Replace this lookup with MS1 later. */
@Service
public class DemoFarmService {
    private final List<FarmReference> farms = List.of(
            new FarmReference(UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1"),
                    UUID.fromString("11111111-1111-4111-8111-111111111111"),
                    "Olive Grove — Demo", "Kairouan, Tunisia", new BigDecimal("35.6781"), new BigDecimal("10.0963"), true),
            new FarmReference(UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2"),
                    UUID.fromString("22222222-2222-4222-8222-222222222222"),
                    "Green Valley — Demo", "Béja, Tunisia", new BigDecimal("36.7333"), new BigDecimal("9.1833"), true));

    public List<FarmReference> findAll() { return farms; }
    public FarmReference findById(UUID id) {
        return farms.stream().filter(farm -> farm.id().equals(id)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown demonstration farm"));
    }
    public record FarmReference(UUID id, UUID plotId, String name, String location,
                                BigDecimal latitude, BigDecimal longitude, boolean demoData) { }
}
