# Lab 13 Notes

## Milestone 1: triage the scan

(Scan note: SpotBugs 4.9.3 crashes on Java 25/26 with "Unsupported class file major version". It has to run on an older JDK, so I compile with Java 25 and run the scan with Java 17:
`JAVA_HOME=<jdk25> mvn compile && JAVA_HOME=<jdk17> mvn spotbugs:check`.)

1. `PATH_TRAVERSAL_IN` at Receipts.java:46 (via ServiceMain.java:171, 174): **Real.** The file name is whatever comes after `/api/receipts/` in the URL, so anyone who can reach the service controls it, and `read` passes it straight to `Paths.get(dir, fileName)` with no check, so `..%2F` can read files outside `receipts/`.
2. `PATH_TRAVERSAL_IN` at Receipts.java:40: **False positive.** The file name is the request id plus `.txt`, and the service makes the request id itself (`"wr-" + UUID` in WalkupService.java:87), so a user never controls it. The folder comes from the `RECEIPT_DIR` environment variable, which only whoever runs the server can set.
3. `PREDICTABLE_RANDOM` at TrafficRunner.java:53: **False positive.** `Random` there only picks fake names, rooms and minutes for a test tool that sends sample walk-ups. It isn't part of the service and nothing secret depends on it (real request ids come from `UUID.randomUUID()`, which is secure).

## Milestone 2: exploit, fix, and verify

Only finding 1 (reading receipts) was real, so that's the one I exploited and fixed.

**Request** (service started with `java -jar target/campusreserve-walkup.jar`, receipts in `receipts/`):

```
curl -si 'localhost:8080/api/receipts/..%2F..%2F..%2F..%2F..%2F..%2F..%2Fetc%2Fpasswd'
```

**Before the fix** it returns the machine's `/etc/passwd` (output cut after 9 lines of the file; `..%2Fpom.xml` also returned the project's `pom.xml`):

```
HTTP/1.1 200 OK
Date: Fri, 04 Dec 2026 19:16:00 GMT
Content-type: text/plain; charset=utf-8
Content-length: 9196

##
# User Database
# 
# Note that this file is consulted directly only when the system is running
# in single-user mode.  At other times this information is provided by
# Open Directory.
#
# See the opendirectoryd(8) man page for additional information about
# Open Directory.
```

**The fix** (`Receipts.read`): turn the receipt folder into a full, cleaned-up path, resolve the requested name against it, and clean that up too (`normalize()` collapses the `..` parts). If the result isn't directly inside the receipt folder, throw `NoSuchFileException`, which the handler already turns into a 404. I added a test (`ReceiptsTest.refusesFilesOutsideItsDirectory`) that tries both `../secret.txt` and an absolute path. All 27 tests pass.

**After the fix** (rebuilt with `mvn package`, restarted, same request):

```
HTTP/1.1 404 Not Found
Date: Fri, 04 Dec 2026 19:16:24 GMT
Content-type: application/json
Content-length: 27

{"error":"no such receipt"}
```

A normal receipt (`/api/receipts/wr-....txt` from a fresh booking) still comes back `200 OK` with the receipt text.

Side note: the scan still lists finding 1 after the fix. SpotBugs flags any file path built from input and doesn't recognise the check, so the attack is the real test, not the scan.

## Milestone 3: check the agent's record
