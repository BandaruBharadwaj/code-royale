package com.coderoyale.gamification.service;

import java.util.UUID;

/**
 * What a notification about a reward contains.
 *
 * @param battleId empty for practice
 */
record RewardNews(UUID battleId, Reward reward) {
}
