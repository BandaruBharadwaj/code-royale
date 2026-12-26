package com.coderoyale.leaderboard.api;

import java.time.YearMonth;

import com.coderoyale.leaderboard.service.Board;
import com.coderoyale.leaderboard.service.LeaderboardService;
import com.coderoyale.leaderboard.service.LeaderboardView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/leaderboards")
@Tag(name = "Leaderboards")
class LeaderboardController {

	private final LeaderboardService leaderboards;

	LeaderboardController(LeaderboardService leaderboards) {
		this.leaderboards = leaderboards;
	}

	@GetMapping
	@Operation(summary = "The 50 best players of a month, by rating or by all XP, and your own place")
	LeaderboardView show(@RequestParam(defaultValue = "MONTH") Board board,
			@RequestParam(required = false) YearMonth month, @AuthenticationPrincipal Jwt token) {
		return this.leaderboards.get(Long.valueOf(token.getSubject()), board, month);
	}

}
