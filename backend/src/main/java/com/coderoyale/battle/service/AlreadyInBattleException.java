package com.coderoyale.battle.service;

import com.coderoyale.common.web.ApiException;

import org.springframework.http.HttpStatus;

/** A player can be in one lobby or battle at a time. */
public class AlreadyInBattleException extends ApiException {

	public AlreadyInBattleException() {
		super(HttpStatus.CONFLICT, "You are already in a lobby or a battle. Leave it first.");
	}

}
