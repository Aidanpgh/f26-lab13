# Lab 13 Notes

## Milestone 1: triage the scan

(Scan note: SpotBugs 4.9.3 crashes on Java 25/26 with "Unsupported class file major version". It has to run on an older JDK, so I compile with Java 25 and run the scan with Java 17:
`JAVA_HOME=<jdk25> mvn compile && JAVA_HOME=<jdk17> mvn spotbugs:check`.)

1. `PATH_TRAVERSAL_IN` at Receipts.java:46 (via ServiceMain.java:171, 174): **Real.** The file name is whatever comes after `/api/receipts/` in the URL, so anyone who can reach the service controls it, and `read` passes it straight to `Paths.get(dir, fileName)` with no check, so `..%2F` can read files outside `receipts/`.
2. `PATH_TRAVERSAL_IN` at Receipts.java:40: **False positive.** The file name is the request id plus `.txt`, and the service makes the request id itself (`"wr-" + UUID` in WalkupService.java:87), so a user never controls it. The folder comes from the `RECEIPT_DIR` environment variable, which only whoever runs the server can set.
3. `PREDICTABLE_RANDOM` at TrafficRunner.java:53: **False positive.** `Random` there only picks fake names, rooms and minutes for a test tool that sends sample walk-ups. It isn't part of the service and nothing secret depends on it (real request ids come from `UUID.randomUUID()`, which is secure).

## Milestone 2: exploit, fix, and verify

## Milestone 3: check the agent's record
