package com.coderoyale.user;

import static com.coderoyale.Player.json;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.coderoyale.ApplicationTest;
import com.coderoyale.Browser;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@ApplicationTest
class AvatarShopTest {

	private static final String SHOP = "/api/v1/users/me/avatars";

	@Autowired
	private MockMvcTester mvc;

	@Autowired
	private JdbcClient jdbc;

	private Browser asha;

	@BeforeEach
	void signIn() {
		this.asha = new Browser(this.mvc);
		this.asha.register("Asha");
	}

	@AfterEach
	void cleanUp() {
		this.jdbc.sql("delete from users").update();
	}

	@Test
	void newPlayersHaveTheFreeAvatars() {
		Map<String, Object> shop = json(this.asha.get(SHOP));

		assertThat(shop).containsEntry("coins", 0);
		assertThat(JsonPath.<List<String>>read(shop, "$.avatars[?(@.owned == true)].key")).containsExactly("bolt",
				"crown", "shield", "flame", "star", "gem");
		assertThat(JsonPath.<List<Integer>>read(shop, "$.avatars[?(@.owned == false)].price")).containsExactly(25, 50,
				75, 100, 150, 250);
	}

	@Test
	void boughtAvatarCanBeWorn() {
		earnXp(259);
		assertThat(wear("ghost")).hasStatus(HttpStatus.BAD_REQUEST)
			.bodyJson()
			.extractingPath("$.errors.avatarKey")
			.isEqualTo("Buy this avatar first");

		Map<String, Object> shop = json(buy("ghost"));

		assertThat(shop).as("259 XP are 25 coins").containsEntry("coins", 0);
		assertThat(JsonPath.<List<String>>read(shop, "$.avatars[?(@.owned == true)].key")).contains("ghost");
		assertThat(wear("ghost")).hasStatusOk().bodyJson().extractingPath("$.avatarKey").isEqualTo("ghost");
		assertThat(Browser.text(this.asha.get("/api/v1/players/Asha"))).contains("\"avatarKey\":\"ghost\"",
				"\"xp\":259");
	}

	@Test
	void nobodyBuysWithoutEnoughCoins() {
		earnXp(240);

		assertThat(buy("ghost")).hasStatus(HttpStatus.CONFLICT)
			.bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("You need 1 more coin for this avatar.");
		assertThat(buy("dragon")).bodyJson()
			.extractingPath("$.detail")
			.isEqualTo("You need 226 more coins for this avatar.");
		assertThat(wear("ghost")).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(json(this.asha.get(SHOP))).containsEntry("coins", 24);
	}

	@Test
	void sameAvatarCostsOnlyOnce() {
		earnXp(1000);
		buy("ghost");

		assertThat(json(buy("ghost"))).containsEntry("coins", 75);
		assertThat(json(buy("bolt"))).as("free for everybody").containsEntry("coins", 75);
		assertThat(this.jdbc.sql("select count(*) from bought_avatars").query(Long.class).single()).isOne();
	}

	@Test
	void unknownAvatarsAndOtherSpellingsAreRefused() {
		earnXp(5000);

		assertThat(buy("unicorn")).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(buy("GHOST")).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void everyPlayerPaysAlone() {
		earnXp(250);
		buy("ghost");
		Browser ben = new Browser(this.mvc);
		ben.register("Ben");

		assertThat(json(ben.get(SHOP))).as("the XP were only for Asha").containsEntry("coins", 0);
		assertThat(ben.send(HttpMethod.PATCH, "/api/v1/users/me", Map.of("avatarKey", "ghost")))
			.hasStatus(HttpStatus.BAD_REQUEST);
	}

	/** 100 coins are enough for one of them, but not for two. */
	@RepeatedTest(5)
	void coinsCannotBeSpentTwice() throws Exception {
		earnXp(1000);
		List<Callable<MvcTestResult>> clicks = new ArrayList<>();
		for (String key : List.of("planet", "robot", "planet", "robot", "rocket", "rocket")) {
			clicks.add(() -> buy(key));
		}

		CyclicBarrier sameMoment = new CyclicBarrier(clicks.size());
		try (ExecutorService threads = Executors.newFixedThreadPool(clicks.size())) {
			List<Future<MvcTestResult>> answers = clicks.stream().map((click) -> threads.submit(() -> {
				sameMoment.await();
				return click.call();
			})).toList();
			for (Future<MvcTestResult> answer : answers) {
				assertThat(answer.get().getResponse().getStatus()).isIn(200, 409);
			}
		}

		int spent = this.jdbc.sql("select coins_spent from user_statistics").query(Integer.class).single();
		assertThat(spent).isBetween(50, 100)
			.isEqualTo(this.jdbc.sql("select sum(price) from bought_avatars").query(Integer.class).single());
	}

	private void earnXp(int xp) {
		this.jdbc.sql("update user_statistics set xp_total = ? where user_id = (select id from users where username = 'Asha')")
			.param(xp)
			.update();
	}

	private MvcTestResult buy(String key) {
		return this.asha.post(SHOP + "/" + key, null);
	}

	private MvcTestResult wear(String key) {
		return this.asha.send(HttpMethod.PATCH, "/api/v1/users/me", Map.of("avatarKey", key));
	}

}
