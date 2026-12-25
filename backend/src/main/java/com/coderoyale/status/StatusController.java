package com.coderoyale.status;

import java.time.Clock;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/status")
@Tag(name = "Status")
class StatusController {

	private final Clock clock;

	StatusController(Clock clock) {
		this.clock = clock;
	}

	@GetMapping
	@Operation(summary = "Tells the website that the server is running, and the server's time")
	StatusResponse status() {
		return new StatusResponse("code-royale", "UP", clock.instant());
	}

}
