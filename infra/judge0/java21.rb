
# Added by Code Royale. On WSL 2 the sandbox limits the address space of a program instead of
# its real memory use, and Java reserves far more than it uses. These options keep the
# reservation small. -Xmx is the real memory limit for student code.
# "exec" makes Java take the place of the shell that starts it. The sandbox measures CPU time on
# the process it started, so without "exec" an endless loop would only meet the clock-time limit.
java_options = "-Xmx256m -Xss16m -XX:+UseSerialGC -XX:CompressedClassSpaceSize=64m -XX:ReservedCodeCacheSize=64m"
@languages += [
  {
    id: 1021,
    name: "Java (JDK 21)",
    is_archived: false,
    source_file: "Main.java",
    compile_cmd: "exec /usr/local/jdk21/bin/javac #{java_options.split.map { |option| "-J#{option}" }.join(" ")} %s Main.java",
    run_cmd: "exec /usr/local/jdk21/bin/java #{java_options} Main"
  }
]
