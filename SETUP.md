# Setup

Java and Maven, both of which carry over from earlier labs. Nothing new to install.

## 1. Java and Maven

- A JDK, version 21 or newer. Check with `java --version`.
- Maven 3.8 or newer. Check with `mvn --version`.

## 2. Build and run the tests

From this directory:

```
mvn package
```

Everything should compile and pass. If the build fails (nothing compiles, or Maven cannot
download dependencies), that is an environment problem to sort out before you start the
lab.

## 3. Start the service and hit it once

```
java -jar target/campusreserve-walkup.jar
```

It prints the port it is listening on. Leave it running, open a second terminal, and ask
for a room:

```
curl -X POST localhost:8080/api/walkup \
  -H 'Content-Type: application/json' \
  -d '{"room":"WEH-5202","name":"Ana","minutes":45}'
```

You get back a JSON object with a request id and a receipt file name (since the room was
free). `curl localhost:8080/api/rooms` lists the room ids you can ask for. Ctrl-C stops the
service. It keeps nothing between runs except the receipt files.

Port 8080 busy? Start it with `PORT=8081 java -jar target/campusreserve-walkup.jar` (in
PowerShell, run `$env:PORT=8081` first). Use that port in the curl commands.

## 4. The security scan

```
mvn compile spotbugs:check
```

This runs SpotBugs with the FindSecBugs rules and reports security findings only. When it
finds something, the build ends in `BUILD FAILURE`. Each finding is on a line starting
`[ERROR] Medium:` with the file and line it points at. The line ends in the finding's
pattern name (for example `PATH_TRAVERSAL_IN`). The
[FindSecBugs pattern list](https://find-sec-bugs.github.io/bugs.htm) explains each pattern
and gives its CWE. Add `#` and the pattern name to the URL to jump to one.

## 5. Editor

Any editor or IDE. VS Code, IntelliJ IDEA, and Eclipse all import a Maven project
directly.
