package com.coderoyale.battle.domain;

/** The allowed steps between these are in docs/03-battle-lifecycle.md. */
public enum BattleStatus {

	LOBBY, READY_CHECK, COUNTDOWN, IN_PROGRESS, EVALUATING, COMPLETED, CANCELLED, VOID

}
