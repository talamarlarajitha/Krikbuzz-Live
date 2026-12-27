package com.Krikbuzz.main.cricket;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cricket")
public class CricketDataController {

    private final CricketDataService cricketDataService;

    public CricketDataController(
            CricketDataService cricketDataService) {
        this.cricketDataService = cricketDataService;
    }

    @GetMapping("/real-matches")
    public JsonNode getRealMatches() {
        return cricketDataService.getCurrentMatches();
    }
}