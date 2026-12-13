# Phase 8 — Reliability and production acceptance

Use a test installation or demonstration data; do not intentionally interrupt a live restaurant service. Export and verify an external backup before testing restore. Keep a second copy off the tablet. Never commit restaurant data, CSVs, backups or diagnostic logs.

## Automated tests

Windows PowerShell from repository root:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest --console=plain
```

Keep `android.enableAdditionalTestOutput=false` if required by the legacy test setup. Target the new class independently if necessary:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.farmerpos.app.data.ReliabilityIntegrationTest --console=plain
```

## Backup and recovery drill

1. Create two demo tables, close one order, cancel another, and update a catalog price. Record current totals, statuses, and item counts.
2. Export `.fpos` to a local document location and copy it to a PC. Verify header and checksum with `python tools/backup/verify_backup.py <file>`.
3. Modify the demo catalog and add a new order. Restore the earlier backup, explicitly confirm replacement. Verify all recorded values and the absence of the newly created data.
4. Export the pre-restore safety copy and verify it on PC. Restore it to check that the later state can be recovered. Every restore replaces the private safety snapshot; export first if it matters.
5. Create a corrupted COPY of the backup on the PC (never corrupt the only good backup). Import it; expect failure, unchanged live state and reload required. Test a truncated copy and an unsupported file as well.
6. Export CSV and inspect in a spreadsheet application with semicolon separator and UTF-8; verify accented characters, quantity, unit prices, line totals and statuses. Use CLOSED only for closed-order analysis; even CLOSED is not proof of payment.
7. Transfer a backup to a separate test installation/device when available; repeat restore and configure printer manually. Do not uninstall the operational app just to test recovery.

## Device performance and stress

The isolated Android integration test seeds 300 archived orders with 5 lines each, reads ten pages, measures 30 separate saves, and round-trips a backup. Its seed time uses one batch transaction and is not representative of normal per-click latency.

Capture logs:

```powershell
adb logcat -d -s FarmerPOSBench:I FarmerPOS:I '*:S'
```

Record device model, Android version, build/commit, dataset, number of samples, recent p95 and maximum. UI metrics include queue + worker time, not rendering or physical output. Measure tap-to-visible response and print-to-paper separately using a stopwatch or video.

Initial engineering targets (not verified claims):
- Typical save and table load: p95 <= 250 ms on a warmed device.
- 30-order archive page: p95 <= 500 ms.
- Successful TCP transmission: p95 <= 2 s on local network.
- Unreachable or stalled numeric IPv4 endpoint: UI becomes usable again after roughly 6 s plus scheduling/other processing overhead.
- No ANR/crash, incorrect amount, missing committed line, duplicate open order, or silent data loss.

Record cold start separately. Try 30–50 real UI actions, spaced normally and then rapidly; note rejected taps while saving. If targets fail, investigate before introducing speculative optimization. Repeat on a larger fixture if the expected archive exceeds the test dataset.

## Printer acceptance

Use the isolated LAN and actual thermal printer, starting in ASCII. Confirm raw TCP 9100, correct width, cut, accent/euro code page, printed totals, rapid print sequence, missing paper, printer powered off, disconnected Ethernet and recovery. No automatic retries. Check physical receipt before reprinting; socket success is not confirmation of paper output. Use simulator only for software transport tests.

## Deployment and security gates

- Dedicated router WAN unplugged; WPA2-AES, unique password, WPS/UPnP disabled; no client isolation between the two intended devices. Verify fiscal register is on a separate network.
- Do not use the unsupported Android tablet for general browsing or personal accounts; restrict physical access. Verify USB debugging is disabled for daily use after tests.
- Release APK must be signed and non-debuggable; review manifest exported components, app backups (`android:allowBackup` policy) and permissions before release. Never publish signing secrets.
- Backups and CSVs contain business data and are not encrypted; use protected off-device storage and keep multiple generations. A private safety copy is not disaster recovery.
- Verify no internet dependence and no cloud provider selection during operational export. Document-provider I/O has no hard deadline; use local providers and run maintenance outside service.
- Test battery health, power supply, repeated launches and process termination after committed saves. Do not intentionally force power loss on a live database.
- Production approval requires actual device and printer evidence; no claim of fiscal certification or physical exactly-once printing.

## Record results

| Check | Device / build | Samples | Result | Notes |
|---|---|---|---|---|
| JVM suite | | | Pending | |
| Instrumented suite | | | Pending | |
| Backup/restore | | | Pending | |
| Corrupt backup rejection | | | Pending | |
| Save p95 / max | | | Pending | |
| Archive load p95 / max | | | Pending | |
| Print send / paper latency | | | Pending | |
| Failure recovery | | | Pending | |
| Offline operation | | | Pending | |
| Hardware acceptance | | | Pending | |
