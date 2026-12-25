package com.coderoyale.matchmaking.api;

import com.coderoyale.matchmaking.service.MatchmakingService;
import com.coderoyale.matchmaking.service.SearchView;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/matchmaking/queue")
@Tag(name = "Random matches")
class MatchmakingController {

	private final MatchmakingService matchmaking;

	MatchmakingController(MatchmakingService matchmaking) {
		this.matchmaking = matchmaking;
	}

	@PostMapping
	@Operation(summary = "Look for a random opponent")
	SearchView start(@Valid @RequestBody DifficultyRequest request, @AuthenticationPrincipal Jwt token) {
		return this.matchmaking.start(userId(token), request.difficulty());
	}

	@GetMapping
	@Operation(summary = "How the search is going. Whoever does not ask for 10 seconds leaves the line")
	SearchView show(@AuthenticationPrincipal Jwt token) {
		return this.matchmaking.search(userId(token));
	}

	@DeleteMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Stop looking")
	void stop(@AuthenticationPrincipal Jwt token) {
		this.matchmaking.stop(userId(token));
	}

	private static Long userId(Jwt token) {
		return Long.valueOf(token.getSubject());
	}

}
