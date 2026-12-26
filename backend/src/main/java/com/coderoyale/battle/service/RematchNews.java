package com.coderoyale.battle.service;

import java.util.UUID;

/**
 * What a notification about a rematch contains.
 *
 * @param battleId the earlier battle. The offer can be accepted on its page
 * @param name of the opponent
 */
record RematchNews(UUID battleId, String name) {
}
