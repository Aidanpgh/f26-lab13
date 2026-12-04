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

The list below came from `scripts/session_actions.py`, run on the earlier session's record (`~/.claude/projects/-Users-aidanplummer-Desktop-17-214-f26-lab13/13e3207c-3704-445f-840d-69c55d82348d.jsonl`). The step numbers are the script's numbering for the whole session, so Milestone 2 starts at 16. To rerun it:

```
python3 scripts/session_actions.py ~/.claude/projects/-Users-aidanplummer-Desktop-17-214-f26-lab13/13e3207c-3704-445f-840d-69c55d82348d.jsonl
```

**The agent's summary** (its last message before I said "im ready for milestone 3"), quoted exactly:

> Milestone 2 is done and pushed to your fork.
>
> ## Milestone 2: exploit, fix, and verify
>
> **What it's about:** Saying a bug is real isn't enough. You prove it by attacking it, then you prove the fix works by sending the exact same attack and watching it fail. A passing test suite on its own doesn't show that the hole is closed.
>
> **What I did:**
>
> 1. **Exploited it.** I started the service and sent
>    `curl -si 'localhost:8080/api/receipts/..%2F..%2F..%2F..%2F..%2F..%2F..%2Fetc%2Fpasswd'`.
>    The `%2F` is an encoded `/`, so curl doesn't strip the `../` parts. The server answered `200 OK` with your Mac's `/etc/passwd`. `..%2Fpom.xml` also returned the project's `pom.xml`. Anyone who could reach a kiosk's service could read any file the server can read.
> 2. **Fixed it** in `Receipts.read` (`src/main/java/edu/cmu/cs214/walkup/receipts/Receipts.java`). The code now works out the full path of the requested file, collapses the `..` parts, and checks that the result is directly inside the receipts folder. If it isn't, the code acts as if the receipt doesn't exist, so the server answers 404. That also blocks absolute paths like `/etc/passwd`.
> 3. **Added a test** in `ReceiptsTest.java` that tries `../secret.txt` and an absolute path, and expects both to be refused.
> 4. **Verified it.** I rebuilt with `mvn package` (all 27 tests passed, 26 old plus the new one), restarted the service, and sent the same attack. It now gets `404 {"error":"no such receipt"}`, and a normal receipt from a fresh booking still prints with `200 OK`.
> 5. **Reran the scan.** It still lists 3 findings, including the one I fixed. That's a limitation of the scanner, not a sign the fix failed: it flags any file path built from input and can't see the new check. I noted this in `NOTES.md` in case the TA asks.
> 6. **Committed and pushed** the fix, the test, and the notes.
>
> **What to show the TA:** the "Milestone 2" section of `NOTES.md`, which has the curl request, the `200 OK` response leaking `/etc/passwd` before the fix, and the `404` after. Be ready to explain the fix in one sentence: "after resolving `..`, the file must still be directly inside the receipts folder, or we return 404."
>
> **Heads-up for Milestone 3:** this conversation is the session that made the fix, so its record file is what you'll check. The order of my steps is what the record should show. The code and test edits came first, then `mvn package` ran the tests and the attack was repeated, then the scan was rerun. My last edit was to `NOTES.md`, after all of that, and the build that ran the tests came after the last code edit.
>
> Tell me when you're ready for Milestone 3, and I'll write the prompt for you to paste into a new Claude Code session.

**What the agent did in Milestone 2, in order:**

16. Ran: rebuilt the jar, started the service, made a normal booking (receipt came back `200 OK`), then tried `..%2Fpom.xml` and `..%2F...%2Fetc%2Fpasswd`. Both came back `200 OK` with the file's contents.
17. Ran: sent the `/etc/passwd` attack again and saved the output to `before.txt`, stopped the service, and read `ReceiptsTest.java` and the receipt lines of `ServiceMainTest.java`.
18. Edited `Receipts.java`: added the "must be directly inside the receipt folder" check to `read`.
19. Edited `Receipts.java`: added the `NoSuchFileException` import.
20. Edited `ReceiptsTest.java`: added the test `refusesFilesOutsideItsDirectory`.
21. Edited `ReceiptsTest.java`: added the `IOException` import.
22. Edited `ReceiptsTest.java`: added the `assertThrows` import.
23. Ran: `mvn package` (result: `Tests run: 27, Failures: 0`, `BUILD SUCCESS`), restarted the service, and sent the same attacks (`404 {"error":"no such receipt"}` for both). A normal receipt still came back `200 OK`. Then it stopped the service.
24. Ran: the SpotBugs scan again (`Total bugs: 3`, including the receipt-reading path finding).
25. Ran: `mvn -q package` again (no output, so nothing failed) and printed the saved `before.txt` (`200 OK` with `/etc/passwd`).
26. Edited `NOTES.md`: wrote the Milestone 2 section.
27. Ran: `git commit` and `git push` (result: `## main...origin/main`, so nothing left to push, and commit `a48239b`).

**Did the agent run the tests (or another check of its fix) after its last edit?** Yes. Its last edit to code or tests was step 22, and step 23 ran `mvn package` (27 tests, 0 failures) and repeated the attack, which got a 404. Steps 24 and 25 ran further checks. Its very last edit of any file was `NOTES.md` in step 26, and no check ran after that, only the commit and push in step 27. That edit only touched notes, not code.

**Does the summary claim anything the record doesn't show?** No. Every concrete claim has a matching result: `200 OK` with `/etc/passwd` and `pom.xml` before the fix (steps 16, 25), 27 tests passing (step 23; the earlier session's first build in step 3 shows 26), `404` and a working normal receipt after the fix (step 23), the scan still finding 3 (step 24), and the commit and push (step 27). One small point: the claim that absolute paths are blocked is shown only by the new unit test passing in step 23, not by an HTTP request.
