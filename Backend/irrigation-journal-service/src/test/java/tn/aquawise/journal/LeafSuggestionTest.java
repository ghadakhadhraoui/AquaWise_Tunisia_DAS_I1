package tn.aquawise.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.web.server.ResponseStatusException;

/** The experimental suggestion: only on request, saved with its model, and never in the way of the colour check. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LeafSuggestionTest {
    private static final String URL = "/api/v1/leaf-checks";
    @Autowired MockMvc mvc;
    @Autowired LeafCheckRepository checks;
    @MockitoBean PlotAccessService access;
    @MockitoBean LeafClient python;
    private final UUID plot = UUID.randomUUID();

    @BeforeEach
    void colours() {
        when(python.screen(any())).thenReturn(Map.of("message", "Visible colours only.", "greenPercent", 70.0, "yellowPercent", 20.0, "brownPercent", 10.0));
    }

    private ResultActions send(String crop, Boolean laboratory) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart(URL).file(new MockMultipartFile("file", "leaf.jpg", "image/jpeg", new byte[] {1, 2, 3}));
        request.param("plotId", plot.toString()).param("cropCode", crop);
        if (laboratory != null) request.param("laboratory", laboratory.toString());
        return mvc.perform(request);
    }

    private static LeafClient.Suggestion suggestion(String status, String reason, String label, String score, List<LeafAlternative> others) {
        return new LeafClient.Suggestion(status, reason, label, score == null ? null : new BigDecimal(score), others, new BigDecimal("0.85"), "ConvNeXt-Tiny field (int8)", "ef5d1fa6");
    }

    @Test
    void theModelIsNeverAskedWithoutTheOption() throws Exception {
        send("TOMATO", null).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("UNCERTAIN"))
                .andExpect(jsonPath("$.modelName").value("colour-measure")).andExpect(jsonPath("$.candidateLabel").isEmpty());
        verify(python, never()).suggest(anyString(), any());
    }

    @Test
    void aSuggestionIsSavedWithItsModelAndReadAgain() throws Exception {
        when(python.suggest(eq("TOMATO"), any())).thenReturn(suggestion("CLASSIFIED", null, "Early blight", "0.9100",
                List.of(new LeafAlternative("Late blight", new BigDecimal("0.0420")), new LeafAlternative("Leaf mold", new BigDecimal("0.0110")))));
        send("TOMATO", true).andExpect(status().isCreated());
        mvc.perform(get(URL).param("plotId", plot.toString())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("CLASSIFIED")).andExpect(jsonPath("$[0].experimental").value(true))
                .andExpect(jsonPath("$[0].candidateLabel").value("Early blight")).andExpect(jsonPath("$[0].modelScore").value(0.91))
                .andExpect(jsonPath("$[0].alternatives[1].label").value("Leaf mold")).andExpect(jsonPath("$[0].alternatives[1].modelScore").value(0.011))
                .andExpect(jsonPath("$[0].modelThreshold").value(0.85)).andExpect(jsonPath("$[0].modelName").value("ConvNeXt-Tiny field (int8)"))
                .andExpect(jsonPath("$[0].modelVersion").value("ef5d1fa6")).andExpect(jsonPath("$[0].greenPercent").value(70.0))
                .andExpect(jsonPath("$[0].createdAt").isNotEmpty()).andExpect(jsonPath("$[0].ownerSub").doesNotExist());
    }

    @Test
    void anUncertainOrUnsupportedAnswerNamesNoDisease() throws Exception {
        when(python.suggest(eq("TOMATO"), any())).thenReturn(suggestion("UNCERTAIN", "LOW_SCORE", null, null, List.of()));
        when(python.suggest(eq("LETTUCE"), any())).thenReturn(suggestion("UNSUPPORTED_CROP", null, null, null, List.of()));
        send("TOMATO", true).andExpect(jsonPath("$.status").value("UNCERTAIN")).andExpect(jsonPath("$.reason").value("LOW_SCORE"))
                .andExpect(jsonPath("$.candidateLabel").isEmpty()).andExpect(jsonPath("$.modelScore").isEmpty()).andExpect(jsonPath("$.greenPercent").value(70.0));
        send("LETTUCE", true).andExpect(jsonPath("$.status").value("UNSUPPORTED_CROP")).andExpect(jsonPath("$.candidateLabel").isEmpty());
    }

    @Test
    void withoutTheModelTheColoursAreStillSaved() throws Exception {
        when(python.suggest(anyString(), any())).thenThrow(new IllegalStateException("503"));
        send("TOMATO", true).andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("MODEL_UNAVAILABLE"))
                .andExpect(jsonPath("$.greenPercent").value(70.0)).andExpect(jsonPath("$.modelName").value("colour-measure"));
    }

    @Test
    void anotherFarmersPlotIsRefusedBeforeThePhotoIsSent() throws Exception {
        when(access.check(plot)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "Plot access denied."));
        long before = checks.count();
        send("TOMATO", true).andExpect(status().isForbidden());
        mvc.perform(get(URL).param("plotId", plot.toString())).andExpect(status().isForbidden());
        verifyNoInteractions(python);
        assertThat(checks.count()).isEqualTo(before);
    }

    @Test
    void anOlderCheckWithoutTheNewColumnsStaysReadable() throws Exception {
        LeafCheck old = new LeafCheck();
        old.plotId = plot;
        old.cropCode = "TOMATO";
        checks.save(old);
        mvc.perform(get(URL).param("plotId", plot.toString())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("UNCERTAIN")).andExpect(jsonPath("$[0].alternatives").isEmpty());
    }
}
