package tn.aquawise.journal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Load the real Spring application components for these integration tests.
@SpringBootTest
// Send requests through Spring MVC without opening a network port.
@AutoConfigureMockMvc
// Use the temporary H2 database and disable Eureka via application-test.properties.
@ActiveProfiles("test")
class Ms6IrrigationJournalServiceApplicationTests {
    private static final UUID PLOT = UUID.fromString("c41d0000-0000-4000-8000-000000000007");
    private static final String RECORDS = "/api/v1/irrigation-records";
    private static final String ANALYTICS = "/api/v1/irrigation-analytics";
    // Spring supplies the test tools; ObjectMapper reads the response JSON.
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired IrrigationRecordRepository records;
    @Autowired PlanDayCopyRepository plans;

    // Clear only the H2 test database so tests do not depend on each other.
    @BeforeEach
    void clearTestDatabase() {
        records.deleteAll();
        plans.deleteAll();
    }

    @Test
    // Follow one record through CRUD. andExpect fails on an incorrect response.
    void createReadUpdateDelete() throws Exception {
        String created = mvc.perform(post(RECORDS).contentType("application/json")
                .content(body("\"volumeM3\":36")))
                .andExpect(status().isCreated()).andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.volumeKind").value("DECLARED"))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("id").asText();
        mvc.perform(get(RECORDS + "/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.volumeM3").value(36));
        mvc.perform(put(RECORDS + "/" + id).contentType("application/json")
                .content(body("\"volumeM3\":60")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.volumeM3").value(60));
        mvc.perform(get(RECORDS).param("plotId", PLOT.toString())
                .param("from", "2026-11-30").param("to", "2026-11-30"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(delete(RECORDS + "/" + id)).andExpect(status().isNoContent());
        mvc.perform(get(RECORDS + "/" + id)).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    // Bad JSON or invalid fields must produce 400 instead of being saved.
    void rejectsInvalidInputAndMissingParameters() throws Exception {
        for (String input : new String[] {"{}", body("\"volumeM3\":-1"),
                body("\"flowLps\":5"), body("\"volumeM3\":1,\"note\":\"" + "x".repeat(501) + "\""),
                body("\"volumeM3\":1").replace("2026-11-30", "2026-02-30"),
                body("\"volumeM3\":1").replace(PLOT.toString(), "bad-id"), "{bad"}) {
            mvc.perform(post(RECORDS).contentType("application/json").content(input))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                    .andExpect(jsonPath("$.instance").value(RECORDS))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.title").value("Bad Request"))
                    .andExpect(jsonPath("$.detail", not(emptyString())))
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        }
        mvc.perform(get(RECORDS)).andExpect(status().isBadRequest());
        mvc.perform(get(ANALYTICS).param("plotId", PLOT.toString())
                .param("from", "2026-12-02").param("to", "2026-11-30"))
                .andExpect(status().isBadRequest());
    }

    @Test
    // A record must exist before it can be changed or deleted.
    void unknownIdIs404ForUpdateAndDelete() throws Exception {
        String path = RECORDS + "/" + UUID.randomUUID();
        mvc.perform(put(path).contentType("application/json").content(body("\"volumeM3\":10")))
                .andExpect(status().isNotFound());
        mvc.perform(delete(path)).andExpect(status().isNotFound());
    }

    @Test
    // The client cannot choose the generated ID or pretend a volume was measured.
    void serverControlsIdAndVolumeKind() throws Exception {
        String id = UUID.randomUUID().toString();
        mvc.perform(post(RECORDS).contentType("application/json")
                .content(body("\"volumeM3\":10,\"id\":\"" + id + "\",\"volumeKind\":\"MEASURED\"")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id", not(id)))
                .andExpect(jsonPath("$.volumeKind").value("DECLARED"));
    }

    @Test
    // PUT must clear a previous known volume when the new DTO contains only minutes.
    void replacementCanChangeDeclaredVolumeToUnknown() throws Exception {
        String created = mvc.perform(post(RECORDS).contentType("application/json")
                .content(body("\"volumeM3\":36,\"note\":\"old note\"")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("id").asText();
        mvc.perform(put(RECORDS + "/" + id).contentType("application/json")
                .content(body("\"durationMin\":90")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.volumeM3").value(nullValue()))
                .andExpect(jsonPath("$.note").value(nullValue()))
                .andExpect(jsonPath("$.volumeKind").value("UNKNOWN"));
        mvc.perform(get(RECORDS + "/" + id))
                .andExpect(jsonPath("$.volumeM3").value(nullValue()));
    }

    @Test
    // A rejected DTO must neither overwrite an existing row nor create a new row.
    void invalidDtoDoesNotChangeStoredRecord() throws Exception {
        String created = mvc.perform(post(RECORDS).contentType("application/json")
                .content(body("\"volumeM3\":36")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("id").asText();
        mvc.perform(put(RECORDS + "/" + id).contentType("application/json")
                .content(body("\"volumeM3\":-1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("volumeM3")));
        mvc.perform(get(RECORDS + "/" + id)).andExpect(jsonPath("$.volumeM3").value(36));
        mvc.perform(get(RECORDS).param("plotId", PLOT.toString())
                .param("from", "2026-11-30").param("to", "2026-11-30"))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    // Handbook example: 120 minutes * 5 litres/second * 0.06 = 36 cubic metres.
    void minutesAndFlowProduce36CubicMetres() throws Exception {
        mvc.perform(post(RECORDS).contentType("application/json")
                .content(body("\"durationMin\":120,\"flowLps\":5")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.volumeM3").value(36))
                .andExpect(jsonPath("$.volumeKind").value("ESTIMATED"));
    }

    @Test
    // Known water contributes to the total, but an incomplete day is not compared.
    void unknownVolumePreventsComparisonEvenWithAnotherKnownRecord() throws Exception {
        addRecord("\"durationMin\":90");
        addRecord("\"volumeM3\":10");
        addPlan("38.33", "34.5", "2026-11-30");
        analytics().andExpect(jsonPath("$.totalRecordedM3").value(10))
                .andExpect(jsonPath("$.unknownRecordCount").value(1))
                .andExpect(jsonPath("$.days[0].recordedM3").value(nullValue()))
                .andExpect(jsonPath("$.days[0].differenceM3").value(nullValue()))
                .andExpect(jsonPath("$.days[0].flag").value("VOLUME_UNKNOWN"));
    }

    @Test
    // Check decimal addition, plot/date filtering and missing-plan behaviour.
    void totalsSameDayRecordsAndDoesNotInventPlan() throws Exception {
        addRecord("\"volumeM3\":10.1");
        addRecord("\"volumeM3\":20.2");
        mvc.perform(post(RECORDS).contentType("application/json")
                .content(body("\"volumeM3\":999").replace(PLOT.toString(), UUID.randomUUID().toString())))
                .andExpect(status().isCreated());
        analytics().andExpect(jsonPath("$.totalRecordedM3").value(30.3))
                .andExpect(jsonPath("$.days[0].recordedM3").value(30.3))
                .andExpect(jsonPath("$.days[0].plannedGrossM3").value(nullValue()))
                .andExpect(jsonPath("$.days[0].differenceM3").value(nullValue()))
                .andExpect(jsonPath("$.days[0].flag").value("RECORD_WITHOUT_PLAN"));
        mvc.perform(get(RECORDS).param("plotId", PLOT.toString())
                .param("from", "2026-12-01").param("to", "2026-12-02"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    // 36 - 38.33 = -2.33; this difference is too small to flag.
    void handbookSmallDifferenceIsNotFlagged() throws Exception {
        addRecord("\"volumeM3\":36");
        addPlan("38.33", "34.5", "2026-11-30");
        analytics().andExpect(jsonPath("$.days[0].differenceM3").value(-2.33))
                .andExpect(jsonPath("$.days[0].differencePercent").value(-6))
                .andExpect(jsonPath("$.days[0].flag").value(nullValue()));
    }

    @Test
    // 60 - 38.33 = 21.67; flag the difference without inventing its cause.
    void handbookLargeDifferenceIsFlaggedWithUnknownCause() throws Exception {
        addRecord("\"volumeM3\":60");
        addPlan("38.33", "34.5", "2026-11-30");
        analytics().andExpect(jsonPath("$.days[0].differenceM3").value(21.67))
                .andExpect(jsonPath("$.days[0].differencePercent").value(57))
                .andExpect(jsonPath("$.days[0].flag").value("MORE_THAN_PLAN"))
                .andExpect(jsonPath("$.days[0].cause").value("UNKNOWN"));
    }

    @Test
    // The response must say when crop use replaces a missing gross plan.
    void cropUseFallbackAndLowerVolume() throws Exception {
        addRecord("\"volumeM3\":10");
        addPlan(null, "40", "2026-11-30");
        analytics().andExpect(jsonPath("$.days[0].planBasis").value("CROP_USE_M3"))
                .andExpect(jsonPath("$.days[0].differenceM3").value(-30))
                .andExpect(jsonPath("$.days[0].flag").value("LESS_THAN_PLAN"));
    }

    @Test
    // A zero plan is valid, but its percentage difference is undefined.
    void zeroPlanDoesNotDivideByZero() throws Exception {
        addRecord("\"volumeM3\":10");
        addPlan("0", "0", "2026-11-30");
        analytics().andExpect(jsonPath("$.days[0].differenceM3").value(10))
                .andExpect(jsonPath("$.days[0].differencePercent").value(nullValue()));
    }

    @Test
    // A missing past record is unknown information, not zero irrigation.
    void missingRecordIsNotZero() throws Exception {
        addPlan("40", "36", "2020-01-01");
        mvc.perform(get(ANALYTICS).param("plotId", PLOT.toString())
                .param("from", "2020-01-01").param("to", "2020-01-01"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.days[0].recordedM3").value(nullValue()))
                .andExpect(jsonPath("$.days[0].flag").value("PLAN_WITHOUT_RECORD"));
    }

    @Test
    // Check health, application information, OpenAPI JSON and Swagger HTML.
    void actuatorAndOpenApiAreAvailable() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.db.status").value("UP"));
        mvc.perform(get("/actuator/info")).andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").exists());
        mvc.perform(get("/actuator/metrics/jvm.memory.used")).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("jvm.memory.used"))
                .andExpect(jsonPath("$.measurements", not(empty())));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.IrrigationRecordRequest.properties.id").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.IrrigationRecordRequest.properties.volumeKind").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.IrrigationRecordRequest.properties.volumeM3.example").value(36))
                .andExpect(jsonPath("$.components.schemas.IrrigationRecordRequest.required", hasItems("plotId", "date")))
                .andExpect(jsonPath("$.paths['/api/v1/irrigation-records'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/irrigation-records'].post.responses['400'].content['application/problem+json']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/irrigation-records/{id}'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/irrigation-records'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/irrigation-records/{id}'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/irrigation-records/{id}'].put.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/irrigation-analytics'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/irrigation-records'].post.responses['200']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/irrigation-records/{id}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/irrigation-records/{id}'].delete.responses['204'].content").doesNotExist());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    // Build request JSON with a shared example plot and date.
    private String body(String fields) {
        return "{\"plotId\":\"" + PLOT + "\",\"date\":\"2026-11-30\"," + fields + "}";
    }

    // Use the controller so validation and business rules still run in tests.
    private void addRecord(String fields) throws Exception {
        mvc.perform(post(RECORDS).contentType("application/json").content(body(fields)))
                .andExpect(status().isCreated());
    }

    // Return the request result so each test can check its own response fields.
    private org.springframework.test.web.servlet.ResultActions analytics() throws Exception {
        return mvc.perform(get(ANALYTICS).param("plotId", PLOT.toString())
                .param("from", "2026-11-30").param("to", "2026-11-30"))
                .andExpect(status().isOk());
    }

    // No plan-writing API exists; tests insert their own explicit local fixture.
    private void addPlan(String gross, String cropUse, String date) {
        // Explicit test fixture, not a response from MS4.
        PlanDayCopy plan = new PlanDayCopy();
        plan.setPlanId(UUID.randomUUID());
        plan.setRevision(1);
        plan.setPlotId(PLOT);
        plan.setDate(LocalDate.parse(date));
        plan.setGrossM3(gross == null ? null : new BigDecimal(gross));
        plan.setCropUseM3(new BigDecimal(cropUse));
        plans.save(plan);
    }
}
