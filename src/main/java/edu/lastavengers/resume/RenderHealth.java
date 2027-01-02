package edu.lastavengers.resume;

import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("render")
record RenderHealth(ApplicationAvailability availability) {
    // Avoid a session or database query on each platform health check.
    @GetMapping("/ready")
    ResponseEntity<Void> ready() {
        boolean accepting = availability.getReadinessState() == ReadinessState.ACCEPTING_TRAFFIC;
        return ResponseEntity.status(accepting ? 200 : 503).build();
    }
}
