package tn.aquawise.environment;
import java.util.*;
import java.math.BigDecimal;
import tn.aquawise.environment.FarmDirectory.FarmReference;
@org.springframework.context.annotation.Configuration
class TestPlaces {
    @org.springframework.context.annotation.Bean
    List<FarmReference> testPlots(){ return List.of(
            new FarmReference(UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa1"),
                    UUID.fromString("11111111-1111-4111-8111-111111111111"),
                    "Olive Grove — Demo", "Kairouan, Tunisia", new BigDecimal("35.6781"), new BigDecimal("10.0963"), true),
            new FarmReference(UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaa2"),
                    UUID.fromString("22222222-2222-4222-8222-222222222222"),
                    "Green Valley — Demo", "Béja, Tunisia", new BigDecimal("36.7333"), new BigDecimal("9.1833"), true)); }
}
