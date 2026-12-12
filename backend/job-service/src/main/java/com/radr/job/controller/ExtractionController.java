package com.radr.job.controller;
import com.radr.job.dto.Requests.*;


import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import java.util.regex.Pattern;

/** Conservative draft extraction. Never fetches untrusted URLs or invents eligibility. */
@RestController
@RequestMapping("/api/jobs")
public class ExtractionController {

    @PostMapping("/extract") Map<String,Object> extract(@Valid @RequestBody Input input) {
        var fields=new LinkedHashMap<String,String>();
        for(var name:List.of("company","role","location","requiredSkills","eligibleDegrees","eligibleBatch","deadline")) {
            var matcher=Pattern.compile("(?im)^"+name+"\\s*:\\s*(.+)$").matcher(input.text());
            if(matcher.find()) fields.put(name,matcher.group(1).trim());
        }
        var url=Pattern.compile("https://[^\\s<>]+",Pattern.CASE_INSENSITIVE).matcher(input.text());
        if(url.find()) fields.put("applyUrl",url.group());
        return Map.of("fields",fields,"requiresReview",true,"method","LABELED_TEXT_PARSER",
            "warnings",List.of("AI provider is not configured. This parser reads labeled lines only.",
            "URLs are not fetched. Verify the official career URL and all extracted fields before saving.",
            "Use an ISO-8601 UTC timestamp for deadline, for example 2027-01-01T18:30:00Z."));
    }
}
