package com.coderoyale.user.api;

import com.coderoyale.user.service.AvatarService;
import com.coderoyale.user.service.AvatarShop;
import com.coderoyale.user.service.MyProgress;
import com.coderoyale.user.service.StatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
@Tag(name = "Progress")
class MyProgressController {

	private final StatisticsService statistics;

	private final AvatarService avatars;

	MyProgressController(StatisticsService statistics, AvatarService avatars) {
		this.statistics = statistics;
		this.avatars = avatars;
	}

	@GetMapping("/progress")
	@Operation(summary = "Your level, rank, coins and daily streak")
	MyProgress progress(@AuthenticationPrincipal Jwt token) {
		return this.statistics.getProgress(userId(token));
	}

	@GetMapping("/avatars")
	@Operation(summary = "All avatars, what they cost and which ones you have")
	AvatarShop avatars(@AuthenticationPrincipal Jwt token) {
		return this.avatars.getShop(userId(token));
	}

	@PostMapping("/avatars/{key}")
	@Operation(summary = "Buy an avatar with your coins")
	AvatarShop buy(@PathVariable String key, @AuthenticationPrincipal Jwt token) {
		return this.avatars.buy(userId(token), key);
	}

	private static Long userId(Jwt token) {
		return Long.valueOf(token.getSubject());
	}

}
