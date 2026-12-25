package com.coderoyale.question.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.coderoyale.ApplicationTest;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@ApplicationTest
@Transactional
class QuestionFilesTest {

	@Autowired
	private QuestionFiles files;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private EntityManager entities;

	@Test
	void laterStartsKeepWhatAdminsChanged() throws Exception {
		this.jdbc.sql("update coding_questions set slug = 'new-name', status = 'ARCHIVED' where slug = 'power-pair'")
			.update();
		this.jdbc.sql("delete from coding_questions where slug = 'maze-exit'").update();

		this.files.run(null);

		assertThat(this.jdbc.sql("select slug from coding_questions").query(String.class).list()).hasSize(11)
			.contains("new-name")
			.doesNotContain("power-pair", "maze-exit");
	}

	@Test
	void emptyDatabaseGetsAllQuestions() throws Exception {
		this.jdbc.sql("delete from coding_questions").update();

		this.files.run(null);
		this.entities.flush();

		assertThat(this.jdbc.sql("select status from coding_questions").query(String.class).list()).hasSize(12)
			.containsOnly("PUBLISHED");
	}

}
