package com.coderoyale.submission;

import org.springframework.jdbc.core.simple.JdbcClient;

/** A tiny question for tests, with two public and two hidden tests. */
public final class EchoQuestion {

	public static final String SLUG = "test-echo";

	public static final String RIGHT = "class Solution { String echo(String word) { return word; } }";

	/** Passes the public tests only. */
	public static final String WRONG = "class Solution { String echo(String word) { return word.length() > 3 ? \"\" : word; } }";

	/** Tries to tell the player what the hidden tests are, in every way that a program has. */
	public static final String TELLTALE = """
			class Solution {
				String echo(String word) {
					System.out.println(word);
					if (word.endsWith("1")) throw new IllegalStateException(word);
					return word + word;
				}
			}""";

	private EchoQuestion() {
	}

	/**
	 * Everything that players must never see contains the word SECRET. The time limit is generous,
	 * so that a busy computer does not fail a test.
	 */
	public static void create(JdbcClient jdbc) {
		jdbc.sql("""
				with question as (
					insert into coding_questions (slug, title, statement, difficulty, topic, method_signature, starter_code,
						reference_solution, battle_seconds, time_limit_ms, reference_time_ms, status)
					values ('test-echo', 'Echo', 'Say it again', 'EASY', 'STRINGS',
						'{"name": "echo", "returnType": "String", "parameters": [{"name": "word", "type": "String"}]}',
						'code', 'class Solution { String echo(String word) { return word; } } // SECRET', 600, 5000, 100,
						'PUBLISHED') returning id)
				insert into test_cases (question_id, position, is_hidden, input, expected_output)
				select question.id, test.position, test.hidden, test.input::jsonb, test.answer::jsonb from question, (values
					(1, false, '["one"]', '"one"'), (2, false, '["two"]', '"two"'),
					(3, true, '["SECRET1"]', '"SECRET1"'), (4, true, '["SECRET2"]', '"SECRET2"'))
					as test (position, hidden, input, answer)""").update();
	}

	public static void remove(JdbcClient jdbc) {
		jdbc.sql("delete from coding_questions where slug = 'test-echo'").update();
	}

}
