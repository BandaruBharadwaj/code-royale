package com.coderoyale.notification.api;

import com.coderoyale.notification.service.NotificationService;
import com.coderoyale.notification.service.NotificationsView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications")
class NotificationController {

	private final NotificationService notifications;

	NotificationController(NotificationService notifications) {
		this.notifications = notifications;
	}

	@GetMapping
	@Operation(summary = "Your 30 newest notifications")
	NotificationsView show(@AuthenticationPrincipal Jwt token) {
		return this.notifications.get(Long.valueOf(token.getSubject()));
	}

	@PostMapping("/read")
	@Operation(summary = "Mark your notifications as read, up to the newest one that you have seen")
	NotificationsView read(@AuthenticationPrincipal Jwt token, @Valid @RequestBody ReadRequest request) {
		return this.notifications.markAsRead(Long.valueOf(token.getSubject()), request.upTo());
	}

}
