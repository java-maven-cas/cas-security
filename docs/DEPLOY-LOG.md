# cas-security SQL log (User Manager / user access)

Every SQL statement the user access work needs, in the order to run it. Paths are relative to this `docs/` folder. Each file has its Before and After checks, and its undo at the bottom. Same layout as `legacy/cas-po/docs/DEPLOY-LOG.md`.

## Run when deploying

| Order | File | Type | Where it may run | Local test DB `gcasys_dbf` |
|---|---|---|---|---|
| 1 | `security-schema.sql` | **Schema + configuration**: adds `xxxSysRoles.cRoleType` and `sPositnID`, `xxxSysRolePermission.cAllowedx`, the CASUI file row, and one `xxxSysAction` row per CAS menu item (`MNU` + menu code). Must run before User Manager is used on a database | Test, staging; production only with the data owner's and release authority's approval | Already on the test DB (CASUI file row present, both xxxSysRoles columns present, menu actions dated 2026-11-30). Production: **UNKNOWN** whether it was run; check with the file's Checks queries before step 2 |
| 2 | `deploy/security-schema-02-action-code-size.sql` | **Schema**: widens `xxxSysRolePermission.sSysActCD` from varchar(10) to varchar(20), the size of `xxxSysAction.sSysActCD`. Without it User Manager cannot save any menu item ("Data truncation: Data too long for column 'sSysActCD'"), because menu codes are 13 characters. No data changed; primary key unchanged. Needs step 1. Undo: back to varchar(10), only while no code longer than 10 is saved | Test, staging; production only with the data owner's and release authority's approval | Run 2026-12-24 (owner: "Yes, run it"): before varchar(10) / 6 rows; after varchar(20) NOT NULL / 6 rows |

## Production approval

- **Not yet approved for production.** On 2026-12-24 the owner (Michael Cuison, Lead Developer) asked to keep step 2 "to be run on the live server later on"; that saves it for go-live, it is not the production approval.
- Project profile section 5: production schema changes belong to the **data owner** (finance head, Rex Adversalo), and deployment to the **release authority** (company management, not yet named). Until they approve, production stays **NOT CLEARED**.
- Before running on production: take a backup of `xxxSysRolePermission`; run the file's Before query and stop if the column is not varchar(10) (if it is already 20 or wider, skip the step); count the rows; run it, then the After queries, and check the row count is unchanged. Record the date, who ran it and the After results here.
- Run it before anyone uses User Manager on production; it can run while users are signed in (the table is small), but after hours is safer.
