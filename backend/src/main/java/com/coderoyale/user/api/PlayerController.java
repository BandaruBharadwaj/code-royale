package com.coderoyale.user.api;

import com.coderoyale.user.service.PublicProfile;
import com.coderoyale.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/players")
@Tag(name = "Profile")
class PlayerController {

	private final UserService users;

	PlayerController(UserService users) {
		this.users = users;
	}

	@GetMapping("/{username}")
	@Operation(summary = "What everyone who is signed in may see about a player")
	PublicProfile show(@PathVariable String username) {
		return this.users.getPublicProfile(username);
	}

}
