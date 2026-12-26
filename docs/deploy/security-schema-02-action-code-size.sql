-- =====================================================================
-- cas-security step 02: widen xxxSysRolePermission.sSysActCD to 20
-- Type    : SCHEMA (widen one column; no data changed)
-- Found   : 2026-12-24, User Manager "Save access" on a supervisor account:
--           "Data truncation: Data too long for column 'sSysActCD' at row 1".
-- Why     : security-schema.sql gives each menu item the action code
--           'MNU' + menu code (13 characters, e.g. MNU2500000026), but
--           xxxSysRolePermission.sSysActCD is varchar(10), so no menu item
--           can be saved for a user or a position (screen actions 'SCA' + 7
--           digits fit, which is why they saved). xxxSysAction.sSysActCD and
--           xxxSysActionProduct.sSysActCD are already varchar(20); this makes
--           the permission column the same size.
-- Status  : RUN on the test DB (gcasys_dbf) 2026-12-24 (owner: "Yes, run it"):
--           before varchar(10) / 6 rows, after varchar(20) NOT NULL / 6 rows,
--           primary key unchanged. NOT run on staging or production.
-- Needs   : security-schema.sql run first. Production: only with the data
--           owner's and release authority's approval; goes in the deploy list.
-- Safe    : widening keeps every value; the primary key (sSysRleCD, sSysActCD)
--           stays. ActionAuthManager reads the column the same way.
-- =====================================================================

-- Before (expect varchar(10)):
-- SELECT COLUMN_TYPE FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'xxxSysRolePermission' AND COLUMN_NAME = 'sSysActCD';

ALTER TABLE xxxSysRolePermission
    MODIFY COLUMN sSysActCD varchar(20) NOT NULL;

-- After (expect varchar(20), and the same row count as before):
-- SELECT COLUMN_TYPE FROM information_schema.COLUMNS
--  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'xxxSysRolePermission' AND COLUMN_NAME = 'sSysActCD';
-- SELECT COUNT(*) FROM xxxSysRolePermission;

-- Backout (only while no code longer than 10 is saved):
-- SELECT COUNT(*) FROM xxxSysRolePermission WHERE LENGTH(sSysActCD) > 10;  -- must be 0
-- ALTER TABLE xxxSysRolePermission MODIFY COLUMN sSysActCD varchar(10) NOT NULL;
