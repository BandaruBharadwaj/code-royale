package com.coderoyale.question.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import tools.jackson.databind.json.JsonMapper;

/**
 * Brings the first questions into an empty database. After that only the database counts:
 * change a question on the admin page, not in its file.
 */
@Component
class QuestionFiles implements ApplicationRunner {

	private static final Logger logger = LoggerFactory.getLogger(QuestionFiles.class);

	private final QuestionAdminService questions;

	private final JsonMapper json;

	QuestionFiles(QuestionAdminService questions, JsonMapper json) {
		this.questions = questions;
		this.json = json;
	}

	@Override
	public void run(ApplicationArguments args) throws IOException {
		int added = this.questions.publishFirstQuestions(readAll());
		if (added > 0) {
			logger.info("Added the first {} questions", added);
		}
	}

	List<QuestionDraft> readAll() throws IOException {
		Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
		List<QuestionDraft> drafts = new ArrayList<>();
		for (Resource file : new PathMatchingResourcePatternResolver().getResources("classpath:questions/*.yaml")) {
			try (InputStream content = file.getInputStream()) {
				drafts.add(this.json.convertValue(yaml.load(content), QuestionDraft.class));
			}
		}
		return drafts;
	}

}
