package com.Krikbuzz.main.prediction;

import com.Krikbuzz.main.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/fan")
public class FanDashboardController {

    private final FanDashboardService dashboardService;

    public FanDashboardController(FanDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<FanDashboardService.DashboardResponse> getDashboard(
            @AuthenticationPrincipal User user) {

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Login required.");
        }

        return ResponseEntity.ok(
                dashboardService.getDashboard(user)
        );
    }
}