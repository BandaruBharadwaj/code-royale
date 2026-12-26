package com.coderoyale.user.service;

import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.coderoyale.common.web.ApiException;
import com.coderoyale.user.domain.Avatar;
import com.coderoyale.user.domain.BoughtAvatar;
import com.coderoyale.user.domain.UserStatistics;
import com.coderoyale.user.repository.BoughtAvatarRepository;
import com.coderoyale.user.repository.UserStatisticsRepository;
import com.coderoyale.user.service.AvatarShop.Offer;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Buying avatars with coins. */
@Service
public class AvatarService {

	private final BoughtAvatarRepository bought;

	private final UserStatisticsRepository statistics;

	private final Clock clock;

	AvatarService(BoughtAvatarRepository bought, UserStatisticsRepository statistics, Clock clock) {
		this.bought = bought;
		this.statistics = statistics;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public AvatarShop getShop(Long userId) {
		return show(userId, find(this.statistics.findById(userId).stream().toList()));
	}

	/** Buying the same avatar again costs nothing and changes nothing. */
	@Transactional
	public AvatarShop buy(Long userId, String avatarKey) {
		Avatar avatar = Avatar.find(avatarKey)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "There is no such avatar."));
		// Two clicks at the same moment have to wait for each other here
		UserStatistics numbers = find(this.statistics.findAllForChange(List.of(userId)));
		if (!owns(userId, avatar)) {
			int missing = avatar.getPrice() - numbers.getCoins();
			if (missing > 0) {
				throw new ApiException(HttpStatus.CONFLICT,
						"You need " + missing + " more " + ((missing == 1) ? "coin" : "coins") + " for this avatar.");
			}
			numbers.spend(avatar.getPrice());
			this.bought.save(new BoughtAvatar(userId, avatar, this.clock.instant()));
		}
		return show(userId, numbers);
	}

	boolean owns(Long userId, Avatar avatar) {
		return avatar.getPrice() == 0 || this.bought.existsByUserIdAndAvatarKey(userId, avatar.getKey());
	}

	private AvatarShop show(Long userId, UserStatistics numbers) {
		Set<String> paid = this.bought.findByUserId(userId)
			.stream()
			.map(BoughtAvatar::getAvatarKey)
			.collect(Collectors.toSet());
		return new AvatarShop(numbers.getCoins(), Arrays.stream(Avatar.values())
			.map((avatar) -> new Offer(avatar.getKey(), avatar.getPrice(),
					avatar.getPrice() == 0 || paid.contains(avatar.getKey())))
			.toList());
	}

	private static UserStatistics find(List<UserStatistics> found) {
		return found.stream()
			.findFirst()
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "This account no longer exists."));
	}

}
