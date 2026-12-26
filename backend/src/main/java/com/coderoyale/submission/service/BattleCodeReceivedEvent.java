package com.coderoyale.submission.service;

import java.util.UUID;

/** A player has sent code in a battle. */
record BattleCodeReceivedEvent(UUID submissionId) {

}
