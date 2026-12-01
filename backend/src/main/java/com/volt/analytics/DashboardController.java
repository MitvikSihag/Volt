package com.volt.analytics;

import com.volt.analytics.dto.DashboardResponse;
import com.volt.common.exception.ApiException;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.time.ZoneOffset;

@RestController
@RequestMapping("/api/dashboard")
@SecurityRequirement(name = "bearerAuth")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /** {@code tz} is the phone's IANA zone, so days and weeks follow the athlete's calendar; UTC when absent. */
    @GetMapping
    public DashboardResponse get(@AuthenticationPrincipal UserDetails principal,
                                 @RequestParam(required = false) String tz) {
        return dashboardService.get(principal.getUsername(), zone(tz));
    }

    private static ZoneId zone(String tz) {
        if (tz == null) return ZoneOffset.UTC;
        try {
            return ZoneId.of(tz);
        } catch (DateTimeException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown time zone: " + tz);
        }
    }
}
