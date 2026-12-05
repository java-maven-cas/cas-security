package ph.com.guanzongroup.cas.security.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ph.com.guanzongroup.appdriver.agent.ShowDialogFX;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenAction;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenEntry;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenRegistry;
import ph.com.guanzongroup.appdriver.agent.security.AccessRights;
import ph.com.guanzongroup.appdriver.agent.security.AccessRules;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import org.json.simple.JSONObject;

/**
 * Database side of the User Access screen: the menu tree, users and
 * positions, and saving.
 *
 * <p>
 * Tables (docs/security-schema.sql): xxxSysMenu / xxxSysMenuOthers (read),
 * xxxSysAction (menu and screen actions under file
 * {@value AccessRights#FILE_CODE}), xxxSysRoles (position templates
 * {@code cRoleType = '1'}, personal roles {@code '2'}), xxxSysUserRole,
 * xxxSysRolePermission ({@code cAllowedx}).</p>
 */
public class AccessStore {

    /** Who may use a screen action when no one has set it: every level. */
    public static final int ALL_LEVELS = 255;
    static final String ACTION_PREFIX = "SCA";
    static final String PERSONAL_PREFIX = "U";

    private static final String USER_SQL = "SELECT a.sUserIDxx"
            + ", IFNULL(c.sCompnyNm, '') sCompnyNm"
            + ", IFNULL(b.sPositnID, '') sPositnID"
            + ", IFNULL(d.sPositnNm, '') sPositnNm"
            + ", IFNULL(b.sDeptIDxx, '') sDeptIDxx"
            + ", IFNULL(e.sDeptName, '') sDeptName"
            + ", IFNULL(a.nUserLevl, 0) nUserLevl"
            + " FROM xxxSysUser a"
            + " LEFT JOIN Employee_Master001 b ON a.sEmployNo = b.sEmployID"
            + " LEFT JOIN Client_Master c ON a.sEmployNo = c.sClientID"
            + " LEFT JOIN Position d ON b.sPositnID = d.sPositnID"
            + " LEFT JOIN Department e ON b.sDeptIDxx = e.sDeptIDxx";

    private final GRiderCAS poApp;

    public AccessStore(GRiderCAS foApp) {
        poApp = foApp;
    }

    // =====================================================================
    // Menu tree
    // =====================================================================
    /**
     * Groups, menu items and the screen actions of the screens each item
     * opens (as registered by the modules). Adds the missing xxxSysAction
     * rows first, so every row has a code.
     */
    public List<AccessItem> loadTree() throws SQLException, GuanzonException {
        syncActions();

        Map<String, String> loScreenCodes = screenActionCodes();
        List<String[]> laMenus = new ArrayList<>();
        ResultSet loRS = poApp.executeQuery("SELECT a.sMenuCDxx"
                + ", IFNULL(a.sMenuGrpx, '') sMenuGrpx"
                + ", IFNULL(a.sMenuName, '') sMenuName"
                + ", a.nUserRght"
                + ", MAX(IFNULL(b.sCmdTypex, '')) sCmdTypex"
                + ", IFNULL(GROUP_CONCAT(DISTINCT b.sObjectNm SEPARATOR '|'), '') sObjectNm"
                + " FROM xxxSysMenu a"
                + " LEFT JOIN xxxSysMenuOthers b ON a.sMenuCDxx = b.sMenuCDxx AND b.cRecdStat = '1'"
                + " WHERE a.sProdctID = 'CAS'"
                + " AND a.cRecdStat = '1'"
                + " GROUP BY a.sMenuCDxx, a.sMenuGrpx, a.sMenuName, a.nUserRght, a.nMnuOrder"
                + " ORDER BY a.sMenuGrpx, a.nMnuOrder");
        try {
            while (loRS.next()) {
                int lnRight = loRS.getInt("nUserRght");
                laMenus.add(new String[]{loRS.getString("sMenuCDxx"), loRS.getString("sMenuGrpx"),
                    loRS.getString("sMenuName"), loRS.wasNull() ? null : String.valueOf(lnRight),
                    loRS.getString("sCmdTypex"), loRS.getString("sObjectNm")});
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return buildTree(laMenus, loScreenCodes);
    }

    /**
     * Builds the tree. Each menu row: code, group, name, nUserRght (or null),
     * command type, object names separated by "|".
     */
    static List<AccessItem> buildTree(List<String[]> faMenus, Map<String, String> foScreenCodes) {
        Map<String, AccessItem> loByCode = new LinkedHashMap<>();
        for (String[] laMenu : faMenus) {
            boolean lbCommand = !laMenu[4].trim().isEmpty();
            Integer lnRight = laMenu[3] == null ? null : Integer.valueOf(laMenu[3]);
            AccessItem loItem = lbCommand
                    ? new AccessItem(AccessItem.Kind.MENU, AccessRights.menuAction(laMenu[0]), laMenu[0], laMenu[2], lnRight)
                    : new AccessItem(AccessItem.Kind.GROUP, null, laMenu[0], laMenu[2], lnRight);
            if (lbCommand) {
                addScreenActions(loItem, laMenu[5], foScreenCodes);
            }
            loByCode.put(laMenu[0], loItem);
        }

        List<AccessItem> laRoots = new ArrayList<>();
        for (String[] laMenu : faMenus) {
            AccessItem loItem = loByCode.get(laMenu[0]);
            AccessItem loParent = laMenu[1].isEmpty() ? null : loByCode.get(laMenu[1]);
            if (loParent == null) {
                laRoots.add(loItem);
            } else {
                loParent.addChild(loItem);
            }
        }
        laRoots.removeIf(AccessStore::isEmptyGroup);
        return laRoots;
    }

    private static boolean isEmptyGroup(AccessItem foItem) {
        if (!foItem.isGroup()) {
            return false;
        }
        for (AccessItem loChild : foItem.getChildren()) {
            if (!isEmptyGroup(loChild)) {
                return false;
            }
        }
        return true;
    }

    private static void addScreenActions(AccessItem foMenu, String fsObjects, Map<String, String> foScreenCodes) {
        List<ScreenEntry> laScreens = new ArrayList<>();
        for (String lsObject : fsObjects.split("\\|")) {
            ScreenEntry loScreen = ScreenRegistry.find(lsObject.trim());
            if (loScreen != null && !laScreens.contains(loScreen)) {
                laScreens.add(loScreen);
            }
        }
        for (ScreenEntry loScreen : laScreens) {
            Class<?> loClass = loScreen.getControllerClass();
            String lsPrefix = laScreens.size() > 1 ? loClass.getSimpleName() + ": " : "";
            for (ScreenAction loAction : loScreen.getActions()) {
                String lsCode = foScreenCodes.get(screenKey(loClass, loAction.getKey()));
                foMenu.addChild(new AccessItem(AccessItem.Kind.ACTION, lsCode, foMenu.getMenuCode(),
                        lsPrefix + loAction.getLabel(), ALL_LEVELS));
            }
        }
    }

    static String screenKey(Class<?> foClass, String fsAction) {
        return packageOf(foClass) + "|" + foClass.getSimpleName() + "|" + fsAction.toUpperCase();
    }

    private static String packageOf(Class<?> foClass) {
        return foClass.getPackage() == null ? "" : foClass.getPackage().getName();
    }

    private Map<String, String> screenActionCodes() throws SQLException {
        Map<String, String> loCodes = new HashMap<>();
        ResultSet loRS = poApp.executeQuery("SELECT sSysActCD, sNameSpce, sFileName, sFunction FROM xxxSysAction"
                + " WHERE sSysFleCD = " + SQLUtil.toSQL(AccessRights.FILE_CODE)
                + " AND sNameSpce <> " + SQLUtil.toSQL(AccessRights.MENU_NAMESPACE));
        try {
            while (loRS.next()) {
                loCodes.put(loRS.getString("sNameSpce") + "|" + loRS.getString("sFileName") + "|"
                        + loRS.getString("sFunction").toUpperCase(), loRS.getString("sSysActCD"));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return loCodes;
    }

    /** Adds the xxxSysAction rows of new menu items and of registered screen actions. */
    public void syncActions() throws SQLException, GuanzonException {
        Map<String, String> loCodes = screenActionCodes();
        List<String> laInserts = new ArrayList<>();
        int lnNext = nextNumber("xxxSysAction", "sSysActCD", ACTION_PREFIX, 7);
        for (ScreenEntry loScreen : ScreenRegistry.getScreens()) {
            Class<?> loClass = loScreen.getControllerClass();
            for (ScreenAction loAction : loScreen.getActions()) {
                if (loCodes.containsKey(screenKey(loClass, loAction.getKey()))) {
                    continue;
                }
                String lsCode = ACTION_PREFIX + String.format("%07d", lnNext++);
                laInserts.add("INSERT INTO xxxSysAction (sSysActCD, sSysActDs, sSysFleCD, sNameSpce, sFileName, sFunction"
                        + ", nUserRght, nAuthReqd, dBegDatex, cRecdStat, sModified, dModified) VALUES ("
                        + SQLUtil.toSQL(lsCode)
                        + ", " + SQLUtil.toSQL(left(loClass.getSimpleName() + ": " + loAction.getLabel(), 64))
                        + ", " + SQLUtil.toSQL(AccessRights.FILE_CODE)
                        + ", " + SQLUtil.toSQL(packageOf(loClass))
                        + ", " + SQLUtil.toSQL(loClass.getSimpleName())
                        + ", " + SQLUtil.toSQL(loAction.getKey())
                        + ", " + ALL_LEVELS + ", 0, CURDATE(), '1'"
                        + ", " + SQLUtil.toSQL(poApp.getUserID()) + ", NOW())");
            }
        }
        //menu items added since the setup script
        laInserts.add("INSERT INTO xxxSysAction (sSysActCD, sSysActDs, sSysFleCD, sNameSpce, sFileName, sFunction"
                + ", nUserRght, nAuthReqd, dBegDatex, cRecdStat, sModified, dModified)"
                + " SELECT CONCAT(" + SQLUtil.toSQL(AccessRights.MENU_PREFIX) + ", a.sMenuCDxx), LEFT(a.sMenuDesc, 64)"
                + ", " + SQLUtil.toSQL(AccessRights.FILE_CODE)
                + ", " + SQLUtil.toSQL(AccessRights.MENU_NAMESPACE)
                + ", a.sMenuCDxx, " + SQLUtil.toSQL(AccessRights.MENU_FUNCTION)
                + ", a.nUserRght, 0, CURDATE(), '1', " + SQLUtil.toSQL(poApp.getUserID()) + ", NOW()"
                + " FROM xxxSysMenu a"
                + " LEFT JOIN xxxSysAction b ON b.sSysActCD = CONCAT(" + SQLUtil.toSQL(AccessRights.MENU_PREFIX) + ", a.sMenuCDxx)"
                + " WHERE a.sProdctID = 'CAS'"
                + " AND a.cRecdStat = '1'"
                + " AND b.sSysActCD IS NULL");
        write("SYNC", "", laInserts, "xxxSysAction");
    }

    // =====================================================================
    // Users and positions
    // =====================================================================
    public AccessSubject findUser(String fsUserId) throws SQLException {
        ResultSet loRS = poApp.executeQuery(USER_SQL + " WHERE a.sUserIDxx = " + SQLUtil.toSQL(fsUserId));
        try {
            if (!loRS.next()) {
                return null;
            }
            return new AccessSubject(loRS.getString("sUserIDxx"), loRS.getString("sCompnyNm"),
                    loRS.getString("sPositnID"), loRS.getString("sPositnNm"),
                    loRS.getString("sDeptIDxx"), loRS.getString("sDeptName"), loRS.getInt("nUserLevl"));
        } finally {
            MiscUtil.close(loRS);
        }
    }

    public AccessSubject findPosition(String fsPositionId) throws SQLException {
        ResultSet loRS = poApp.executeQuery("SELECT sPositnID, IFNULL(sPositnNm, '') sPositnNm FROM Position"
                + " WHERE sPositnID = " + SQLUtil.toSQL(fsPositionId));
        try {
            return loRS.next() ? AccessSubject.position(loRS.getString("sPositnID"), loRS.getString("sPositnNm")) : null;
        } finally {
            MiscUtil.close(loRS);
        }
    }

    /**
     * KwikSearch of the users the signed-in user may edit (a department head:
     * own department, lower user level, not themselves). Returns the user ID,
     * or null.
     */
    public String searchUser(String fsText, AccessRights foEditor) {
        String lsSQL = USER_SQL;
        if (!foEditor.isSystemAdmin()) {
            lsSQL = MiscUtil.addCondition(lsSQL, "b.sDeptIDxx = " + SQLUtil.toSQL(foEditor.getDepartmentId())
                    + " AND IFNULL(a.nUserLevl, 0) < " + foEditor.getUserLevel()
                    + " AND a.sUserIDxx <> " + SQLUtil.toSQL(foEditor.getUserId()));
        }
        String lsText = fsText == null ? "" : fsText.trim();
        JSONObject loRow = ShowDialogFX.Search(poApp, lsSQL, lsText,
                "User ID»Name»Position»Department",
                "sUserIDxx»sCompnyNm»sPositnNm»sDeptName",
                "a.sUserIDxx»c.sCompnyNm»d.sPositnNm»e.sDeptName",
                looksLikeCode(lsText) ? 0 : 1);
        return loRow == null ? null : (String) loRow.get("sUserIDxx");
    }

    /** KwikSearch of positions. Returns the position ID, or null. */
    public String searchPosition(String fsText) {
        String lsText = fsText == null ? "" : fsText.trim();
        JSONObject loRow = ShowDialogFX.Search(poApp,
                "SELECT sPositnID, IFNULL(sPositnNm, '') sPositnNm FROM Position WHERE IFNULL(cRecdStat, '1') = '1'",
                lsText, "Position ID»Position", "sPositnID»sPositnNm", "sPositnID»sPositnNm",
                looksLikeCode(lsText) ? 0 : 1);
        return loRow == null ? null : (String) loRow.get("sPositnID");
    }

    static boolean looksLikeCode(String fsText) {
        return !fsText.isEmpty() && !fsText.contains(" ") && fsText.matches(".*\\d.*");
    }

    // =====================================================================
    // Reading settings
    // =====================================================================
    public AccessRules userRules(String fsUserId) {
        return AccessRights.load(poApp, fsUserId).getRules();
    }

    /** The user's own settings (personal role). */
    public Map<String, Boolean> personal(String fsUserId) throws SQLException {
        String lsRole = AccessRights.personalRole(poApp, fsUserId);
        return lsRole == null ? new HashMap<String, Boolean>() : AccessRights.permissions(poApp, lsRole);
    }

    /** The position's default list. */
    public Map<String, Boolean> template(String fsPositionId) throws SQLException {
        return AccessRights.permissions(poApp, AccessRights.positionRole(fsPositionId));
    }

    // =====================================================================
    // Saving
    // =====================================================================
    /** Saves a user's settings: value true / false, or null to remove the setting. */
    public void saveUser(AccessSubject foUser, Map<String, Boolean> foChanges) throws SQLException, GuanzonException {
        List<String> laSQL = new ArrayList<>();
        String lsRole = AccessRights.personalRole(poApp, foUser.getId());
        if (lsRole == null) {
            lsRole = PERSONAL_PREFIX + String.format("%09d", nextNumber("xxxSysRoles", "sSysRleCD", PERSONAL_PREFIX, 9));
            laSQL.add("INSERT INTO xxxSysRoles (sSysRleCD, sSysRleDs, nAuthLevl, cRoleType, sPositnID, cRecdStat"
                    + ", sModified, dModified) VALUES ("
                    + SQLUtil.toSQL(lsRole)
                    + ", " + SQLUtil.toSQL(left("User access: " + foUser.getId() + " " + foUser.getName(), 128))
                    + ", 0, " + SQLUtil.toSQL(AccessRights.ROLE_PERSONAL) + ", NULL, '1'"
                    + ", " + SQLUtil.toSQL(poApp.getUserID()) + ", NOW())");
            laSQL.add("INSERT INTO xxxSysUserRole (sUserIDxx, sSysRleCD, sProdctID, sBranchCD, sAreaCode, sIndstCdx"
                    + ", cRecdStat, sModified, dModified) VALUES ("
                    + SQLUtil.toSQL(foUser.getId())
                    + ", " + SQLUtil.toSQL(lsRole)
                    + ", " + SQLUtil.toSQL(poApp.getProductID())
                    + ", '', '', '', '1'"
                    + ", " + SQLUtil.toSQL(poApp.getUserID()) + ", NOW())"
                    + " ON DUPLICATE KEY UPDATE cRecdStat = '1'"
                    + ", sModified = VALUES(sModified), dModified = VALUES(dModified)");
        }
        laSQL.addAll(permissionChanges(lsRole, foChanges));
        write("USER ACCESS", foUser.getId(), laSQL, "xxxSysRolePermission");
    }

    /** Saves a position's default list (creates its template role the first time). */
    public void savePosition(AccessSubject foPosition, Map<String, Boolean> foChanges) throws SQLException, GuanzonException {
        String lsRole = AccessRights.positionRole(foPosition.getId());
        List<String> laSQL = new ArrayList<>();
        laSQL.add("INSERT INTO xxxSysRoles (sSysRleCD, sSysRleDs, nAuthLevl, cRoleType, sPositnID, cRecdStat"
                + ", sModified, dModified) VALUES ("
                + SQLUtil.toSQL(lsRole)
                + ", " + SQLUtil.toSQL(left("Position default: " + foPosition.getName(), 128))
                + ", 0, " + SQLUtil.toSQL(AccessRights.ROLE_POSITION)
                + ", " + SQLUtil.toSQL(foPosition.getId()) + ", '1'"
                + ", " + SQLUtil.toSQL(poApp.getUserID()) + ", NOW())"
                + " ON DUPLICATE KEY UPDATE sSysRleDs = VALUES(sSysRleDs), cRoleType = VALUES(cRoleType)"
                + ", sPositnID = VALUES(sPositnID), cRecdStat = '1'"
                + ", sModified = VALUES(sModified), dModified = VALUES(dModified)");
        laSQL.addAll(permissionChanges(lsRole, foChanges));
        write("POSITION ACCESS", foPosition.getId(), laSQL, "xxxSysRolePermission");
    }

    List<String> permissionChanges(String fsRole, Map<String, Boolean> foChanges) {
        List<String> laSQL = new ArrayList<>();
        for (Map.Entry<String, Boolean> loChange : foChanges.entrySet()) {
            if (loChange.getValue() == null) {
                laSQL.add("UPDATE xxxSysRolePermission SET cRecdStat = '0'"
                        + ", sModified = " + SQLUtil.toSQL(poApp.getUserID())
                        + ", dModified = NOW()"
                        + " WHERE sSysRleCD = " + SQLUtil.toSQL(fsRole)
                        + " AND sSysActCD = " + SQLUtil.toSQL(loChange.getKey()));
            } else {
                laSQL.add("INSERT INTO xxxSysRolePermission (sSysRleCD, sSysActCD, cAllowedx, cRecdStat"
                        + ", sModified, dModified) VALUES ("
                        + SQLUtil.toSQL(fsRole)
                        + ", " + SQLUtil.toSQL(loChange.getKey())
                        + ", " + SQLUtil.toSQL(loChange.getValue() ? "1" : "0")
                        + ", '1', " + SQLUtil.toSQL(poApp.getUserID()) + ", NOW())"
                        + " ON DUPLICATE KEY UPDATE cAllowedx = VALUES(cAllowedx), cRecdStat = '1'"
                        + ", sModified = VALUES(sModified), dModified = VALUES(dModified)");
            }
        }
        return laSQL;
    }

    /** Runs the statements in one transaction (logged for replication). */
    void write(String fsEvent, String fsKey, List<String> faSQL, String fsTable) throws SQLException, GuanzonException {
        if (faSQL.isEmpty()) {
            return;
        }
        poApp.beginTrans("UPDATE", fsEvent, "UACC", fsKey);
        try {
            for (String lsSQL : faSQL) {
                poApp.executeQuery(lsSQL, tableOf(lsSQL, fsTable), poApp.getBranchCode(), "", "");
            }
            poApp.commitTrans();
        } catch (SQLException | GuanzonException | RuntimeException ex) {
            poApp.rollbackTrans();
            throw ex;
        }
    }

    private static String tableOf(String fsSQL, String fsDefault) {
        for (String lsTable : new String[]{"xxxSysRolePermission", "xxxSysUserRole", "xxxSysRoles", "xxxSysAction"}) {
            if (fsSQL.contains(" " + lsTable + " ")) {
                return lsTable;
            }
        }
        return fsDefault;
    }

    /** Next free number of codes like PREFIX + digits. */
    int nextNumber(String fsTable, String fsColumn, String fsPrefix, int fnDigits) throws SQLException {
        ResultSet loRS = poApp.executeQuery("SELECT MAX(" + fsColumn + ") xCode FROM " + fsTable
                + " WHERE " + fsColumn + " REGEXP " + SQLUtil.toSQL("^" + fsPrefix + "[0-9]{" + fnDigits + "}$"));
        try {
            String lsMax = loRS.next() ? loRS.getString("xCode") : null;
            return lsMax == null ? 1 : Integer.parseInt(lsMax.substring(fsPrefix.length())) + 1;
        } finally {
            MiscUtil.close(loRS);
        }
    }

    private static String left(String fsValue, int fnLength) {
        return fsValue.length() <= fnLength ? fsValue : fsValue.substring(0, fnLength);
    }
}
