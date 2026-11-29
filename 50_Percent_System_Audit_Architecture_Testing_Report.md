# PF201 Deliverable 9.5 (Special)
## 50% System Audit, Architecture & Testing Report

**System:** RescueLink: Community Disaster Response and Relief Management System  
**Student:** Jhon Loyd Segundino  
**Section:** PF201: OOP - IT2F  
**Report date:** November 29, 2026  
**Status:** Implementation and automated test evidence prepared for 50% progress review

> This report describes the current local implementation. The automated suite passed, but a live manual walkthrough and instructor-provided Google Docs template were not available during preparation. No claims are made about production deployment or external integrations.

## 1. System Overview and Progress

RescueLink is a local Java console application for barangay disaster response recordkeeping. It supports user authentication and role-based access, household vulnerability records, incidents and assistance requests, evacuation occupancy, relief stock movements, dashboard summaries, analytical reports, and activity logging. It is intended to support coordination and does not replace emergency hotlines or official response services.

The implemented work covers the principal 50% workflows described in the proposal. The application uses SQLite locally and has no live multi-barangay synchronization, SMS, GPS tracking, emergency dispatch, weather feed, or online payment integration; these are out of scope in the proposal.

## 2. Architecture Audit

| Layer | Responsibility | Current implementation |
|---|---|---|
| UI | Console menus and input | `ui` package; authentication and role-specific workflow menus |
| Service | Input validation and business rules | `service` package; `UserService`, `ResponseService`, `EvacuationService`, `ReliefService`, `ReportService` |
| DAO | Parameterized SQL, fresh permission checks, transaction boundaries | `dao` package; user, response, evacuation, relief, report, and audit DAOs |
| Model | Immutable domain records, enums, and permissions | `model` package; users, households, incidents, requests, inventory, evacuation, and report data |
| Database | Persistent local records and constraints | SQLite database `data/rescuelink.db`; schema initialized with non-destructive `CREATE TABLE IF NOT EXISTS` and compatibility migrations |

Writes to business tables and their audit entries are performed in the same database transaction. Foreign keys are enabled for every database connection. User-supplied SQL values use prepared statements. Current roles are represented by a `Role` enum and permissions rather than the proposal’s suggested `User` base class with role subclasses; the role-based behavior is implemented, while that specific inheritance design remains an architectural difference.

## 3. Proposal Feature Audit

| Proposal area | Implemented behavior | Status |
|---|---|---|
| Authentication and accounts | First-run administrator setup, public pending registration, login/logout, account approval and deactivation, role/status administration, self-profile editing, PBKDF2 password hashes | Implemented |
| Role permissions | Administrator manages evacuation centers and occupancy; response personnel can view evacuation information but cannot change centers or occupancy; relief coordinators manage and view inventory only, with evacuation access denied. DAO checks use the active database account. | Implemented |
| Households | Register, list, filter by purok/address and vulnerability, edit member/vulnerability/contact data, link a resident account, enforce household member-count bounds | Implemented |
| Incidents | Create with priority, list, filter by date/location/type/status, assign active response personnel, update status/priority/response notes, archive or void using status | Implemented |
| Assistance requests | Resident submission limited to the linked household, residents see only their own submitted requests, staff update status/priority/details and assign responders, archive or void using status | Implemented |
| Evacuation centers and evacuees | Center creation and updates, capacity display, check-in/check-out, occupancy changes, closed-center checks, headcount and capacity enforcement | Implemented |
| Relief inventory | Item registration, receipts/donations, household or center distribution, stock totals, reorder-level alerts, transaction history | Implemented |
| Dashboard | Open assistance requests, incident status counts, center occupancy, low-stock alerts | Implemented |
| Proposal reports | Incident and relief summary; vulnerable household and evacuation occupancy report; on-screen display and CSV/PDF exports | Implemented |
| Audit trail | Authentication, account lifecycle, profile, household, incident, request, evacuation, relief stock, and report export events | Implemented for implemented actions |

The report defines a household as **served** when it has at least one recorded relief distribution. This is a reporting interpretation of the proposal’s “households served versus unserved” measure.

## 4. Security and Data Integrity Checks

- Self-registration cannot create administrator accounts; initial administrator setup is restricted to an empty database.
- The last active administrator cannot be deactivated or demoted through account administration.
- Permissions are re-read from the database for protected DAO actions, so stale/deactivated sessions do not retain access.
- Resident requests are restricted to a household explicitly linked to that active resident account; resident request listing is filtered by submitter.
- Evacuation access follows the proposal role split: administrators manage centers and occupancy; response personnel can view centers and active evacuee records but cannot create/update centers or check people in/out; relief coordinators have no evacuation data access. Regression tests verify the allowed and denied role actions. Check-in rejects closed centers, a headcount exceeding the household member count, and occupancy exceeding capacity. Check-in/out and occupancy updates are atomic.
- Relief distributions require exactly one destination (household or center), reject closed centers, and use a guarded stock decrement to prevent negative inventory. Stock and audit history are transactionally updated.
- CSV exports quote fields and prefix spreadsheet formula-like values. PDF exports include report title, generated timestamp, and generating user.
- Password verification validates stored hash structure and bounds its iteration count to prevent malformed database values from causing unbounded work.
- Household resident linkage and incident priority are added to existing databases with compatibility migrations; tests verify that existing household data is retained during migration.

## 5. Testing and Verification

**Command:** `mvn test`  
**Result:** **19 tests run, 0 failures, 0 errors, 0 skipped.**  
**Build:** Maven test lifecycle completed successfully with Java 17. Generated `target` output was removed with `mvn clean` after the run.

Automated tests cover authentication and approval, administrator safeguards, proposal-aligned evacuation and relief role permissions (including denied management and data access), permission denials, household validation and filters, resident request boundaries, incident updates and assignments, evacuation capacity and closed-center checks, relief stock safeguards, report calculations, report permissions, audit events, CSV formula protection, PDF readability and metadata, and schema migration behavior. Tests use temporary databases and export directories; the real local application database was not used by the suite.

## 6. Remaining Gaps and Limits

The relief coordinator menu still displays an evacuation occupancy option even though the protected DAO now denies that role access. The permission boundary is enforced and covered by tests; the stale menu entry should be removed for a clean user experience.


1. Household deletion/archive is not implemented. Existing household links to requests, relief transactions, and evacuee records require a carefully constrained archival/removal policy.
2. The proposal’s inheritance example (`User` base class and role subclasses) is not used; the application currently uses immutable `User` records, a role enum, and permission checks.
3. No manual interactive walkthrough, classroom demonstration, or production deployment verification is included in this automated test result.
4. The system remains a local console application. Multi-site synchronization and the proposal’s out-of-scope integrations are not implemented.
5. Evidence screenshots for terminal audit output and SQLite table verification should be captured from the application during the instructor’s requested demonstration and attached to the final submission.

## 7. 50% Progress Review Summary

The current build demonstrates a working, role-protected path through the proposal’s central disaster-response recordkeeping workflows, supported by transactional persistence, audit entries, dashboard/report queries, CSV/PDF exports, and a passing automated suite. The remaining gaps above should be disclosed during the progress review. The current evidence supports implementation readiness for review, not a claim that every proposal item or production requirement is complete.
