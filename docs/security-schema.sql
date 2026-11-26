-- =====================================================================
-- cas-security: user access setup (run once per database, test first)
--
-- Uses the existing tables; adds three columns and the action rows.
-- Existing roles keep working: new columns default to "general role" and
-- "allowed", and ActionAuthManager never reads the CASUI actions.
-- =====================================================================

-- 1. Role type and position link
--    cRoleType: '0' general role (as before), '1' position default (template),
--               '2' personal role of one user (linked in xxxSysUserRole)
--    sPositnID: the position of a template role (code 'P' + sPositnID)
ALTER TABLE xxxSysRoles
    ADD COLUMN cRoleType char(1) NOT NULL DEFAULT '0' AFTER nAuthLevl,
    ADD COLUMN sPositnID varchar(4) DEFAULT NULL AFTER cRoleType,
    ADD KEY sPositnID (sPositnID);

-- 2. Allowed or denied
--    cAllowedx: '1' allowed (as before), '0' denied (a user setting that
--    removes something the position default gives)
ALTER TABLE xxxSysRolePermission
    ADD COLUMN cAllowedx char(1) NOT NULL DEFAULT '1' AFTER sSysActCD;

-- 3. The "file" of the cas-app menu items and screen actions
INSERT INTO xxxSysFiles (sSysFleCD, sSysFleDs, sSysFleNm, sFileType, dBegDatex, cRecdStat, sModified, dModified)
VALUES ('CASUI', 'cas-app menu items and screen actions (user access)', 'cas-app', 'UI', CURDATE(), '1', 'SYSTEM', NOW())
ON DUPLICATE KEY UPDATE sSysFleDs = VALUES(sSysFleDs);

-- 4. One action per menu item: code 'MNU' + menu code, default rights = the
--    menu's nUserRght. (The User Access screen adds new menu items and the
--    screen actions, codes 'SCA' + 7 digits, when it opens.)
INSERT INTO xxxSysAction (sSysActCD, sSysActDs, sSysFleCD, sNameSpce, sFileName, sFunction,
        nUserRght, nAuthReqd, dBegDatex, cRecdStat, sModified, dModified)
SELECT CONCAT('MNU', a.sMenuCDxx), LEFT(a.sMenuDesc, 64), 'CASUI', 'MENU', a.sMenuCDxx, 'OPEN',
        a.nUserRght, 0, CURDATE(), '1', 'SYSTEM', NOW()
FROM xxxSysMenu a
WHERE a.sProdctID = 'CAS'
    AND a.cRecdStat = '1'
ON DUPLICATE KEY UPDATE sSysActDs = VALUES(sSysActDs);

-- ---------------------------------------------------------------------
-- Checks
-- ---------------------------------------------------------------------
-- SELECT COUNT(*) FROM xxxSysAction WHERE sSysFleCD = 'CASUI' AND sNameSpce = 'MENU';
-- SELECT sSysRleCD, cRoleType, sPositnID FROM xxxSysRoles;

-- ---------------------------------------------------------------------
-- Undo (only before anyone has saved user access)
-- ---------------------------------------------------------------------
-- DELETE FROM xxxSysRolePermission WHERE sSysActCD IN (SELECT sSysActCD FROM xxxSysAction WHERE sSysFleCD = 'CASUI');
-- DELETE FROM xxxSysUserRole WHERE sSysRleCD IN (SELECT sSysRleCD FROM xxxSysRoles WHERE cRoleType IN ('1', '2'));
-- DELETE FROM xxxSysRoles WHERE cRoleType IN ('1', '2');
-- DELETE FROM xxxSysAction WHERE sSysFleCD = 'CASUI';
-- DELETE FROM xxxSysFiles WHERE sSysFleCD = 'CASUI';
-- ALTER TABLE xxxSysRolePermission DROP COLUMN cAllowedx;
-- ALTER TABLE xxxSysRoles DROP KEY sPositnID, DROP COLUMN sPositnID, DROP COLUMN cRoleType;
