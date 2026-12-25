# Judge0 with Java 21 and our own runner. The official image contains only Java 13.
# After changing anything in this folder, raise the number of the image in compose.yaml.
FROM eclipse-temurin:21-jdk AS jdk
COPY runner/Runner.java /runner/
RUN javac -d /runner/classes /runner/Runner.java

FROM judge0/judge0:1.13.1
COPY --from=jdk /opt/java/openjdk /usr/local/jdk21
COPY --from=jdk /runner/classes /usr/local/runner
COPY java21.rb /tmp/java21.rb
USER root
RUN cat /tmp/java21.rb >> /api/db/languages/active.rb && rm /tmp/java21.rb
# Remembers how Java loads its compiler. That nearly halves the time to compile a solution.
# The options must be the same as in java21.rb.
RUN cd /tmp && printf 'import java.util.*;\nclass Solution { List<String> a(int[] b) { Map<Integer, String> c = new HashMap<>(); for (int d : b) c.put(d, "" + d); return c.values().stream().map(e -> e + 1).toList(); } }\n' > Solution.java \
  && /usr/local/jdk21/bin/javac -J-Xmx256m -J-Xss16m -J-XX:+UseSerialGC -J-XX:CompressedClassSpaceSize=64m \
    -J-XX:ReservedCodeCacheSize=64m -J-XX:TieredStopAtLevel=1 -J-XX:ArchiveClassesAtExit=/usr/local/javac.jsa \
    -proc:none Solution.java \
  && rm /tmp/Solution*
USER judge0
