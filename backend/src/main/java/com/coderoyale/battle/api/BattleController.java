package com.coderoyale.battle.api;

import java.util.List;
import java.util.UUID;

import com.coderoyale.battle.service.BattleArchive;
import com.coderoyale.battle.service.BattleReplay;
import com.coderoyale.battle.service.BattleRoom;
import com.coderoyale.battle.service.BattleService;
import com.coderoyale.battle.service.BattleView;
import com.coderoyale.battle.service.FinishedBattle;
import com.coderoyale.submission.service.RunView;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/battles")
@Tag(name = "Battles")
class BattleController {

	private final BattleService battles;

	private final BattleRoom room;

	private final BattleArchive archive;

	BattleController(BattleService battles, BattleRoom room, BattleArchive archive) {
		this.battles = battles;
		this.room = room;
		this.archive = archive;
	}

	@GetMapping
	@Operation(summary = "Your last 20 battles that have a result, the newest first")
	List<FinishedBattle> showLast(@AuthenticationPrincipal Jwt token) {
		return this.archive.findLast(userId(token));
	}

	@GetMapping("/current")
	@Operation(summary = "The lobby or battle you are in. 204 if there is none")
	ResponseEntity<BattleView> showCurrent(@AuthenticationPrincipal Jwt token) {
		return this.battles.findCurrent(userId(token))
			.map(ResponseEntity::ok)
			.orElseGet(() -> ResponseEntity.noContent().build());
	}

	@GetMapping("/{id}")
	@Operation(summary = "Everything you may know about one of your battles, at any time")
	BattleView show(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
		return this.room.get(userId(token), id);
	}

	@GetMapping("/{id}/replay")
	@Operation(summary = "Everything that happened in one of your battles, with the code of both players")
	BattleReplay showReplay(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
		return this.archive.getReplay(userId(token), id);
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

	@PostMapping("/{id}/run")
	@Operation(summary = "Try code on the public tests. Your opponent does not notice")
	RunView run(@PathVariable UUID id, @Valid @RequestBody CodeRequest request, @AuthenticationPrincipal Jwt token) {
		return this.room.run(userId(token), id, request.sourceCode());
	}

	@PostMapping("/{id}/submissions")
	@ResponseStatus(HttpStatus.ACCEPTED)
	@Operation(summary = "Send code for judging with all tests. The verdict is in the battle as soon as it is known")
	BattleView submit(@PathVariable UUID id, @RequestHeader("Idempotency-Key") UUID idempotencyKey,
			@Valid @RequestBody CodeRequest request, @AuthenticationPrincipal Jwt token) {
		return this.room.submit(userId(token), id, idempotencyKey.toString(), request.sourceCode());
	}

	@PostMapping("/{id}/surrender")
	@Operation(summary = "Give up. The battle ends for both players")
	BattleView surrender(@PathVariable UUID id, @AuthenticationPrincipal Jwt token) {
		return this.room.surrender(userId(token), id);
	}

	private static Long userId(Jwt token) {
		return Long.valueOf(token.getSubject());
	}

}
