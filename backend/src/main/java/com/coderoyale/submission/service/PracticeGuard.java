package com.coderoyale.submission.service;

/** Lets another module forbid practice, because a battle has stricter rules. */
public interface PracticeGuard {

	/** @throws com.coderoyale.common.web.ApiException if the player may not practise this question now */
	void requireAllowed(Long userId, Long questionId);

}
