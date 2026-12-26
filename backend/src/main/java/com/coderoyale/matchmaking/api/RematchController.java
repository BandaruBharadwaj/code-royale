package com.coderoyale.matchmaking.api;

import java.util.UUID;

import com.coderoyale.battle.service.BattleView;
import com.coderoyale.matchmaking.service.ChallengeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/battles/{id}/rematch")
@Tag(name = "Friend challenges")
class RematchController {

	private final ChallengeService challenges;

	RematchController(ChallengeService challenges) {
		this.challenges = challenges;
	}

	@PostMapping
	@Operation(summary = "Meet the opponent of a finished battle again. The first one opens a lobby, the second one joins")
	BattleView rematch(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
		return this.challenges.rematch(Long.valueOf(token.getSubject()), id);
	}

}
