package ph.com.guanzongroup.cas.security.controller;

import java.util.ArrayList;
import java.util.List;

/**
 * One CAS menu row (xxxSysMenu) with its placements (xxxSysMenuOthers).
 * A group has no placements; a screen has at least one.
 */
public class MenuDefinition {

    private String psCode = "";
    private String psParent = "";
    private String psName = "";
    private String psDescription = "";
    private String psModule = "";
    private int pnOrder = 1;
    private Integer pnUserRight = MenuLevels.ENCODER;
    private String psRemarks = "";
    private boolean pbActive = true;
    private boolean pbScreen;
    private final List<MenuPlacement> paPlacements = new ArrayList<>();

    public MenuDefinition copy() {
        MenuDefinition loCopy = new MenuDefinition();
        loCopy.psCode = psCode;
        loCopy.psParent = psParent;
        loCopy.psName = psName;
        loCopy.psDescription = psDescription;
        loCopy.psModule = psModule;
        loCopy.pnOrder = pnOrder;
        loCopy.pnUserRight = pnUserRight;
        loCopy.psRemarks = psRemarks;
        loCopy.pbActive = pbActive;
        loCopy.pbScreen = pbScreen;
        for (MenuPlacement loPlacement : paPlacements) {
            loCopy.paPlacements.add(loPlacement.copy());
        }
        return loCopy;
    }

    /** The placements that show (not deactivated). */
    public List<MenuPlacement> activePlacements() {
        List<MenuPlacement> laActive = new ArrayList<>();
        for (MenuPlacement loPlacement : paPlacements) {
            if (loPlacement.isActive()) {
                laActive.add(loPlacement);
            }
        }
        return laActive;
    }

    public MenuPlacement placement(String fsIndustry, String fsCategory) {
        String lsKey = MenuPlacement.nvl(fsIndustry).trim() + "|" + MenuPlacement.nvl(fsCategory).trim();
        for (MenuPlacement loPlacement : paPlacements) {
            if (loPlacement.key().equals(lsKey)) {
                return loPlacement;
            }
        }
        return null;
    }

    public String getCode() {
        return psCode;
    }

    public void setCode(String fsValue) {
        psCode = MenuPlacement.nvl(fsValue).trim();
    }

    /** The group's code; blank at the top of the menu. */
    public String getParent() {
        return psParent;
    }

    public void setParent(String fsValue) {
        psParent = MenuPlacement.nvl(fsValue).trim();
    }

    public String getName() {
        return psName;
    }

    public void setName(String fsValue) {
        psName = MenuPlacement.nvl(fsValue).trim();
    }

    /** cas-app uses it as the tab title. */
    public String getDescription() {
        return psDescription;
    }

    public void setDescription(String fsValue) {
        psDescription = MenuPlacement.nvl(fsValue).trim();
    }

    /** xxxSysModules code; the menu shows only where the module is on for the industry. */
    public String getModule() {
        return psModule;
    }

    public void setModule(String fsValue) {
        psModule = MenuPlacement.nvl(fsValue).trim();
    }

    public int getOrder() {
        return pnOrder;
    }

    public void setOrder(int fnValue) {
        pnOrder = fnValue;
    }

    /** Default levels (nUserRght); null when the row has none (every level). */
    public Integer getUserRight() {
        return pnUserRight;
    }

    public void setUserRight(Integer fnValue) {
        pnUserRight = fnValue;
    }

    public String getRemarks() {
        return psRemarks;
    }

    public void setRemarks(String fsValue) {
        psRemarks = MenuPlacement.nvl(fsValue);
    }

    public boolean isActive() {
        return pbActive;
    }

    public void setActive(boolean fbValue) {
        pbActive = fbValue;
    }

    /** True: opens a screen (has placements); false: a group. */
    public boolean isScreen() {
        return pbScreen;
    }

    public void setScreen(boolean fbValue) {
        pbScreen = fbValue;
    }

    public List<MenuPlacement> getPlacements() {
        return paPlacements;
    }

    @Override
    public String toString() {
        return psName;
    }
}
