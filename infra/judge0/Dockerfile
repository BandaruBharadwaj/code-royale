# Judge0 with Java 21 added. The official image contains only Java 13.
FROM eclipse-temurin:21-jdk AS jdk

FROM judge0/judge0:1.13.1
COPY --from=jdk /opt/java/openjdk /usr/local/jdk21
COPY java21.rb /tmp/java21.rb
USER root
RUN cat /tmp/java21.rb >> /api/db/languages/active.rb && rm /tmp/java21.rb
USER judge0
