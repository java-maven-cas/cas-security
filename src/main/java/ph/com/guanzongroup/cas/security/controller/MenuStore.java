package ph.com.guanzongroup.cas.security.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;

/**
 * Database side of Menu Maintenance (owner 2026-12-08): the CAS menu rows
 * (xxxSysMenu, product CAS) and where each screen shows (xxxSysMenuOthers).
 *
 * <p>
 * Nothing is deleted: an item or a placement is deactivated
 * ({@code cRecdStat = '0'}). Every save is one transaction, logged for
 * replication like the access settings, with sModified / dModified.
 * Placement rows without a command type (old group rows) are read past and
 * never changed.</p>
 */
public class MenuStore {

    public static final String PRODUCT = "CAS";
    static final String EVENT = "Menu Maintenance";
    static final String SOURCE = "MENU";

    private final GRiderCAS poApp;

    public MenuStore(GRiderCAS foApp) {
        poApp = foApp;
    }

    // =====================================================================
    // Reading
    // =====================================================================
    /** Every CAS menu row (active or not) by code, in menu order, with its placements. */
    public Map<String, MenuDefinition> loadMenus() throws SQLException {
        Map<String, MenuDefinition> loMenus = new LinkedHashMap<>();
        ResultSet loRS = poApp.executeQuery("SELECT sMenuCDxx"
                + ", IFNULL(sMenuGrpx, '') sMenuGrpx"
                + ", IFNULL(sMenuName, '') sMenuName"
                + ", IFNULL(sMenuDesc, '') sMenuDesc"
                + ", IFNULL(sSysMdlCD, '') sSysMdlCD"
                + ", IFNULL(nMnuOrder, 0) nMnuOrder"
                + ", nUserRght"
                + ", IFNULL(sRemarksx, '') sRemarksx"
                + ", IFNULL(cRecdStat, '0') cRecdStat"
                + " FROM xxxSysMenu"
                + " WHERE sProdctID = " + SQLUtil.toSQL(PRODUCT)
                + " ORDER BY sMenuGrpx, nMnuOrder, sMenuCDxx");
        try {
            while (loRS.next()) {
                MenuDefinition loItem = new MenuDefinition();
                loItem.setCode(loRS.getString("sMenuCDxx"));
                loItem.setParent(loRS.getString("sMenuGrpx"));
                loItem.setName(loRS.getString("sMenuName"));
                loItem.setDescription(loRS.getString("sMenuDesc"));
                loItem.setModule(loRS.getString("sSysMdlCD"));
                loItem.setOrder(loRS.getInt("nMnuOrder"));
                int lnRight = loRS.getInt("nUserRght");
                loItem.setUserRight(loRS.wasNull() ? null : lnRight);
                loItem.setRemarks(loRS.getString("sRemarksx"));
                loItem.setActive("1".equals(loRS.getString("cRecdStat")));
                loMenus.put(loItem.getCode(), loItem);
            }
        } finally {
            MiscUtil.close(loRS);
        }

        loRS = poApp.executeQuery("SELECT b.sMenuCDxx, b.sIndstCdx, b.sCategrCd"
                + ", IFNULL(b.sCmdTypex, '') sCmdTypex"
                + ", IFNULL(b.sCommandx, '') sCommandx"
                + ", IFNULL(b.sFormName, '') sFormName"
                + ", IFNULL(b.sObjectNm, '') sObjectNm"
                + ", b.nUserRght"
                + ", IFNULL(b.cRecdStat, '0') cRecdStat"
                + " FROM xxxSysMenuOthers b, xxxSysMenu a"
                + " WHERE a.sMenuCDxx = b.sMenuCDxx"
                + " AND a.sProdctID = " + SQLUtil.toSQL(PRODUCT)
                + " AND IFNULL(b.sCmdTypex, '') <> ''"
                + " ORDER BY b.sMenuCDxx, b.sIndstCdx, b.sCategrCd");
        try {
            while (loRS.next()) {
                MenuDefinition loItem = loMenus.get(loRS.getString("sMenuCDxx"));
                if (loItem == null) {
                    continue;
                }
                MenuPlacement loPlacement = new MenuPlacement();
                loPlacement.setIndustry(loRS.getString("sIndstCdx"));
                loPlacement.setCategory(loRS.getString("sCategrCd"));
                loPlacement.setCommandType(loRS.getString("sCmdTypex"));
                loPlacement.setCommand(loRS.getString("sCommandx"));
                loPlacement.setFormName(loRS.getString("sFormName"));
                loPlacement.setObjectName(loRS.getString("sObjectNm"));
                int lnRight = loRS.getInt("nUserRght");
                loPlacement.setUserRight(loRS.wasNull() ? null : lnRight);
                loPlacement.setActive("1".equals(loRS.getString("cRecdStat")));
                loPlacement.setStored(true);
                loItem.getPlacements().add(loPlacement);
                loItem.setScreen(true);
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return loMenus;
    }

    /** Active modules: code to name. */
    public Map<String, String> modules() throws SQLException {
        return codes("SELECT sSysMdlCD xCode, IFNULL(sSysMdlDs, '') xName FROM xxxSysModules"
                + " WHERE cRecdStat = '1' ORDER BY nPriority, sSysMdlCD");
    }

    /** Active industries: code to name. */
    public Map<String, String> industries() throws SQLException {
        return codes("SELECT sIndstCdx xCode, IFNULL(sDescript, '') xName FROM Industry"
                + " WHERE cRecdStat = '1' ORDER BY sIndstCdx");
    }

    /** The industry's categories: code to name. */
    public Map<String, String> categories(String fsIndustry) throws SQLException {
        return codes("SELECT sCategrCd xCode, IFNULL(sDescript, '') xName FROM Category"
                + " WHERE sIndstCdx = " + SQLUtil.toSQL(MenuPlacement.nvl(fsIndustry))
                + " AND IFNULL(cRecdStat, '1') = '1' ORDER BY sCategrCd");
    }

    /** Industry to the modules on for it (every active industry, maybe none). */
    public Map<String, Set<String>> modulesOn() throws SQLException {
        Map<String, Set<String>> loOn = new LinkedHashMap<>();
        for (String lsIndustry : industries().keySet()) {
            loOn.put(lsIndustry, new HashSet<>());
        }
        ResultSet loRS = poApp.executeQuery("SELECT sIndstCdx, sSysMdlCD FROM xxxSysModulesIndustry"
                + " WHERE IFNULL(cRecdStat, '1') = '1'");
        try {
            while (loRS.next()) {
                loOn.computeIfAbsent(loRS.getString("sIndstCdx"), k -> new HashSet<>()).add(loRS.getString("sSysMdlCD"));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return loOn;
    }

    /** The highest CAS menu code ("25" + 8 digits); null when there is none. */
    public String highestCode() throws SQLException {
        ResultSet loRS = poApp.executeQuery("SELECT MAX(sMenuCDxx) xCode FROM xxxSysMenu"
                + " WHERE sMenuCDxx REGEXP " + SQLUtil.toSQL("^" + MenuRules.CODE_PREFIX + "[0-9]{8}$"));
        try {
            return loRS.next() ? loRS.getString("xCode") : null;
        } finally {
            MiscUtil.close(loRS);
        }
    }

    /** True when any product uses the code (xxxSysMenu's key is the code alone). */
    public boolean codeExists(String fsCode) throws SQLException {
        ResultSet loRS = poApp.executeQuery("SELECT sMenuCDxx FROM xxxSysMenu WHERE sMenuCDxx = " + SQLUtil.toSQL(fsCode));
        try {
            return loRS.next();
        } finally {
            MiscUtil.close(loRS);
        }
    }

    private Map<String, String> codes(String fsSQL) throws SQLException {
        Map<String, String> loCodes = new LinkedHashMap<>();
        ResultSet loRS = poApp.executeQuery(fsSQL);
        try {
            while (loRS.next()) {
                loCodes.put(loRS.getString("xCode"), loRS.getString("xName"));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return loCodes;
    }

    // =====================================================================
    // Saving
    // =====================================================================
    /**
     * Saves the item and the placements that changed in one transaction.
     *
     * @param foBefore the item as loaded (null when new)
     */
    public void save(MenuDefinition foItem, MenuDefinition foBefore) throws SQLException, GuanzonException {
        List<String> laSQL = saveSQL(foItem, foBefore, poApp.getUserID());
        poApp.beginTrans("UPDATE", EVENT, SOURCE, foItem.getCode());
        try {
            for (String lsSQL : laSQL) {
                String lsTable = lsSQL.contains("xxxSysMenuOthers") ? "xxxSysMenuOthers" : "xxxSysMenu";
                poApp.executeQuery(lsSQL, lsTable, poApp.getBranchCode(), "", "");
            }
            poApp.commitTrans();
        } catch (SQLException | GuanzonException | RuntimeException ex) {
            poApp.rollbackTrans();
            throw ex;
        }
    }

    /**
     * The statements of a save: the menu row, then each new or changed
     * placement (upserts; nothing deleted). foBefore: as loaded, null when new.
     */
    static List<String> saveSQL(MenuDefinition foItem, MenuDefinition foBefore, String fsUserId) {
        boolean fbNew = foBefore == null;
        List<String> laSQL = new ArrayList<>();
        String lsUser = SQLUtil.toSQL(MenuPlacement.nvl(fsUserId));
        String lsStatus = foItem.isActive() ? "'1'" : "'0'";
        String lsDescription = foItem.getDescription().isEmpty() ? foItem.getName() : foItem.getDescription();
        if (fbNew) {
            laSQL.add("INSERT INTO xxxSysMenu (sMenuCDxx, sProdctID, sSysMdlCD, nMnuOrder, sMenuName, sMenuDesc"
                    + ", sRemarksx, sMenuGrpx, nUserRght, dCreatedx, cRecdStat, sModified, dModified) VALUES ("
                    + SQLUtil.toSQL(foItem.getCode())
                    + ", " + SQLUtil.toSQL(PRODUCT)
                    + ", " + SQLUtil.toSQL(foItem.getModule())
                    + ", " + foItem.getOrder()
                    + ", " + SQLUtil.toSQL(foItem.getName())
                    + ", " + SQLUtil.toSQL(lsDescription)
                    + ", " + SQLUtil.toSQL(foItem.getRemarks())
                    + ", " + SQLUtil.toSQL(foItem.getParent())
                    + ", " + number(foItem.getUserRight())
                    + ", CURDATE(), " + lsStatus + ", " + lsUser + ", NOW())");
        } else {
            laSQL.add("UPDATE xxxSysMenu SET"
                    + " sSysMdlCD = " + SQLUtil.toSQL(foItem.getModule())
                    + ", nMnuOrder = " + foItem.getOrder()
                    + ", sMenuName = " + SQLUtil.toSQL(foItem.getName())
                    + ", sMenuDesc = " + SQLUtil.toSQL(lsDescription)
                    + ", sRemarksx = " + SQLUtil.toSQL(foItem.getRemarks())
                    + ", sMenuGrpx = " + SQLUtil.toSQL(foItem.getParent())
                    + ", nUserRght = " + number(foItem.getUserRight())
                    + ", cRecdStat = " + lsStatus
                    + ", sModified = " + lsUser
                    + ", dModified = NOW()"
                    + " WHERE sMenuCDxx = " + SQLUtil.toSQL(foItem.getCode())
                    + " AND sProdctID = " + SQLUtil.toSQL(PRODUCT));
        }
        for (MenuPlacement loPlacement : foItem.getPlacements()) {
            MenuPlacement loOld = fbNew ? null : foBefore.placement(loPlacement.getIndustry(), loPlacement.getCategory());
            if (loOld != null && same(loOld, loPlacement)) {
                continue; //unchanged: its sModified stays
            }
            String lsActive = loPlacement.isActive() ? "'1'" : "'0'";
            laSQL.add("INSERT INTO xxxSysMenuOthers (sMenuCDxx, sIndstCdx, sCategrCd, sCmdTypex, sCommandx, sFormName"
                    + ", sObjectNm, nUserRght, dCreatedx, cRecdStat, sModified, dModified) VALUES ("
                    + SQLUtil.toSQL(foItem.getCode())
                    + ", " + SQLUtil.toSQL(loPlacement.getIndustry())
                    + ", " + SQLUtil.toSQL(loPlacement.getCategory())
                    + ", " + SQLUtil.toSQL(loPlacement.getCommandType())
                    + ", " + SQLUtil.toSQL(loPlacement.getCommand())
                    + ", " + SQLUtil.toSQL(loPlacement.getFormName())
                    + ", " + SQLUtil.toSQL(loPlacement.getObjectName())
                    + ", " + number(loPlacement.getUserRight())
                    + ", CURDATE(), " + lsActive + ", " + lsUser + ", NOW())"
                    + " ON DUPLICATE KEY UPDATE"
                    + " sCmdTypex = VALUES(sCmdTypex), sCommandx = VALUES(sCommandx), sFormName = VALUES(sFormName)"
                    + ", sObjectNm = VALUES(sObjectNm), nUserRght = VALUES(nUserRght), cRecdStat = VALUES(cRecdStat)"
                    + ", sModified = VALUES(sModified), dModified = VALUES(dModified)");
        }
        return laSQL;
    }

    static boolean same(MenuPlacement foA, MenuPlacement foB) {
        return foA.key().equals(foB.key())
                && foA.getCommandType().equals(foB.getCommandType())
                && foA.getCommand().equals(foB.getCommand())
                && foA.getFormName().equals(foB.getFormName())
                && foA.getObjectName().equals(foB.getObjectName())
                && java.util.Objects.equals(foA.getUserRight(), foB.getUserRight())
                && foA.isActive() == foB.isActive();
    }

    private static String number(Integer fnValue) {
        return fnValue == null ? "NULL" : String.valueOf(fnValue);
    }
}
