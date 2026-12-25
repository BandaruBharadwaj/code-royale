package com.coderoyale.matchmaking.api;

import com.coderoyale.battle.service.BattleView;
import com.coderoyale.battle.service.Challenge;
import com.coderoyale.matchmaking.service.ChallengeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/battles/challenges")
@Tag(name = "Friend challenges")
class ChallengeController {

	private final ChallengeService challenges;

	ChallengeController(ChallengeService challenges) {
		this.challenges = challenges;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Open a lobby. Send your friend the invite code")
	BattleView create(@Valid @RequestBody DifficultyRequest request, @AuthenticationPrincipal Jwt token) {
		return this.challenges.create(userId(token), request.difficulty());
	}

	@GetMapping("/{inviteCode}")
	@Operation(summary = "Who invites you, and to what")
	Challenge show(@PathVariable String inviteCode, @AuthenticationPrincipal Jwt token) {
		return this.challenges.get(userId(token), inviteCode);
	}

	@PostMapping("/{inviteCode}/join")
	@Operation(summary = "Accept a challenge")
	BattleView join(@PathVariable String inviteCode, @AuthenticationPrincipal Jwt token) {
		return this.challenges.join(userId(token), inviteCode);
	}

	private static Long userId(Jwt token) {
		return Long.valueOf(token.getSubject());
	}

}
