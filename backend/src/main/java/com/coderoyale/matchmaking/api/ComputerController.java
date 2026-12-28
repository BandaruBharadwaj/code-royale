package com.coderoyale.matchmaking.api;

import com.coderoyale.battle.service.BattleView;
import com.coderoyale.matchmaking.service.ChallengeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/battles/computer")
@Tag(name = "Computer opponent")
class ComputerController {

	private final ChallengeService challenges;

	ComputerController(ChallengeService challenges) {
		this.challenges = challenges;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Start a battle against the computer. The countdown begins at once")
	BattleView start(@Valid @RequestBody DifficultyRequest request, @AuthenticationPrincipal Jwt token) {
		return this.challenges.startAgainstComputer(Long.valueOf(token.getSubject()), request.difficulty());
	}

}
