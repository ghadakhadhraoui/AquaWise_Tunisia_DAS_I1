package tn.aquawise.journal;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** The Python service. It gets the photo only: no name, no plot. */
@FeignClient(name = "leaf-screening")
public interface LeafClient {
    @PostMapping(value = "/screen", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    Map<String, Object> screen(@RequestPart("file") MultipartFile file);

    /** Experimental: compares the photo with the known classes of one crop. */
    @PostMapping(value = "/predict-leaf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    Suggestion suggest(@RequestParam("cropCode") String cropCode, @RequestPart("file") MultipartFile file);

    record Suggestion(String status, String reason, String label, BigDecimal modelScore, List<LeafAlternative> alternatives,
                      BigDecimal threshold, String modelName, String modelVersion) {}
}
