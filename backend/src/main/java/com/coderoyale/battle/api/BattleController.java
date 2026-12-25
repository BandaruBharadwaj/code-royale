package com.coderoyale.battle.api;

import java.util.UUID;

import com.coderoyale.battle.service.BattleService;
import com.coderoyale.battle.service.BattleView;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/battles")
@Tag(name = "Battles")
class BattleController {

	private final BattleService battles;

	BattleController(BattleService battles) {
		this.battles = battles;
	}

	@GetMapping("/current")
	@Operation(summary = "The lobby or battle you are in. 204 if there is none")
	ResponseEntity<BattleView> showCurrent(@AuthenticationPrincipal Jwt token) {
		return this.battles.findCurrent(userId(token))
			.map(ResponseEntity::ok)
			.orElseGet(() -> ResponseEntity.noContent().build());
	}

	@GetMapping("/{id}")
	@Operation(summary = "One of your battles")
	BattleView show(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
		return this.battles.get(userId(token), id);
	}

	@PostMapping("/{id}/ready")
	@Operation(summary = "Say that you are ready. When both players are, the countdown starts")
	BattleView ready(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
		return this.battles.ready(userId(token), id);
	}

	@PostMapping("/{id}/leave")
	@Operation(summary = "Leave a lobby or decline a match. It is closed for both players")
	BattleView leave(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
		return this.battles.leave(userId(token), id);
	}

	private static Long userId(Jwt token) {
		return Long.valueOf(token.getSubject());
	}

}
