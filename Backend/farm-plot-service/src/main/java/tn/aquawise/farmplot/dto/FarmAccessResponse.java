package tn.aquawise.farmplot.dto;

import java.util.UUID;

public record FarmAccessResponse(

        UUID farmId,

        String ownerSub,

        boolean allowed

) {
}