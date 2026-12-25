package com.coderoyale.battle.service;

import java.util.List;

/**
 * A random match was cancelled because somebody was not there.
 *
 * @param stillInterested the players who can be matched again
 */
public record ReadyCheckFailedEvent(List<Long> stillInterested) {

}
