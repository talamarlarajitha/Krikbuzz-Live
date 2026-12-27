package com.Krikbuzz.main.admin;

import com.Krikbuzz.main.match.match.MatchSimulatorService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/simulator")
public class AdminSimulatorController {

    private final MatchSimulatorService simulatorService;

    public AdminSimulatorController(
            MatchSimulatorService simulatorService) {
        this.simulatorService = simulatorService;
    }

    @PostMapping("/{matchId}/start")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> start(
            @PathVariable Long matchId) {

        simulatorService.startSimulation(matchId);

        return ResponseEntity.ok(Map.of(
                "message", "Simulator started successfully",
                "matchId", matchId
        ));
    }

    @PostMapping("/{matchId}/stop")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> stop(
            @PathVariable Long matchId) {

        simulatorService.stopSimulation(matchId);

        return ResponseEntity.ok(Map.of(
                "message", "Simulator stopped successfully",
                "matchId", matchId
        ));
    }

    @GetMapping("/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> status() {

        Long activeMatchId = simulatorService.getActiveMatchId();

        return ResponseEntity.ok(Map.of(
                "running", activeMatchId != null,
                "matchId", activeMatchId == null ? 0 : activeMatchId
        ));
    }
}