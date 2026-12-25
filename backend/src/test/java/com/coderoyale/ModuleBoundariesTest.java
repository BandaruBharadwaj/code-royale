package com.coderoyale;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** A module may use another module's service, but never its repository or controllers. */
class ModuleBoundariesTest {

	private static final Path SOURCES = Path.of("src/main/java/com/coderoyale");

	private static final Pattern INTERNAL = Pattern.compile("com\\.coderoyale\\.(\\w+)\\.(repository|api)\\b");

	@Test
	void modulesDoNotReachIntoEachOther() throws IOException {
		List<Path> files;
		try (Stream<Path> tree = Files.walk(SOURCES)) {
			files = tree.filter((file) -> file.toString().endsWith(".java")).toList();
		}
		assertThat(files).hasSizeGreaterThan(30);
		assertThat(files).allSatisfy((file) -> {
			String ownModule = SOURCES.relativize(file).getName(0).toString();
			Matcher use = INTERNAL.matcher(Files.readString(file));
			while (use.find()) {
				assertThat(use.group(1)).as(use.group()).isEqualTo(ownModule);
			}
		});
	}

}
