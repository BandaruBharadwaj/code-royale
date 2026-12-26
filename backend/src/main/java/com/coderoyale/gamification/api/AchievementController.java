package com.coderoyale.gamification.api;

import java.util.List;

import com.coderoyale.gamification.service.AchievementService;
import com.coderoyale.gamification.service.AchievementView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Progress")
class AchievementController {

	private final AchievementService achievements;

	AchievementController(AchievementService achievements) {
		this.achievements = achievements;
	}

	@GetMapping("/achievements")
	@Operation(summary = "All achievements and your own progress")
	List<AchievementView> all(@AuthenticationPrincipal Jwt token) {
		return this.achievements.getAll(Long.valueOf(token.getSubject()));
	}

	@GetMapping("/players/{username}/achievements")
	@Operation(summary = "The achievements that a player has unlocked, the newest first")
	List<AchievementView> of(@PathVariable String username) {
		return this.achievements.getUnlocked(username);
	}

}
