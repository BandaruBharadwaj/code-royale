package com.coderoyale.battle.service;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import com.coderoyale.battle.repository.BattleParticipantRepository;
import com.coderoyale.battle.repository.BattleParticipantRepository.PlayedQuestion;
import com.coderoyale.submission.service.SubmissionHistory;

import org.springframework.stereotype.Component;

/**
 * Chooses a question that neither player knows. A question counts as known after a player has
 * sent code for it or had it in a battle.
 */
@Component
class QuestionChooser {

	private final SubmissionHistory submissions;

	private final BattleParticipantRepository participants;

	QuestionChooser(SubmissionHistory submissions, BattleParticipantRepository participants) {
		this.submissions = submissions;
		this.participants = participants;
	}

	/** @param questionIds must not be empty */
	Long choose(List<Long> questionIds, Collection<Long> userIds) {
		Map<Long, Instant> known = new HashMap<>(this.submissions.findLastSubmissions(userIds, questionIds));
		for (PlayedQuestion played : this.participants.findPlayedQuestions(userIds, questionIds)) {
			known.merge(played.getQuestionId(), played.getLastTime(), (a, b) -> a.isAfter(b) ? a : b);
		}
		List<Long> unknown = questionIds.stream().filter((id) -> !known.containsKey(id)).toList();
		if (!unknown.isEmpty()) {
			return unknown.get(ThreadLocalRandom.current().nextInt(unknown.size()));
		}
		return questionIds.stream().min(Comparator.comparing(known::get)).orElseThrow();
	}

}
