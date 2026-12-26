package com.coderoyale.battle.service;

import java.util.UUID;

/** Something happened that the players should see at once. */
record BattleChangedEvent(UUID battleId) {

}
