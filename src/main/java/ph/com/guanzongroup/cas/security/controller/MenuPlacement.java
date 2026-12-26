package ph.com.guanzongroup.cas.security.controller;

/**
 * Where a menu screen shows: one xxxSysMenuOthers row (industry, category,
 * the screen it opens, and its own user levels or null for the item's).
 */
public class MenuPlacement {

    public static final String JAVA = "JAVA";
    public static final String OPEN_FORM = "OPEN FORM";

    private String psIndustry = "";
    private String psCategory = "";
    private String psCommandType = JAVA;
    private String psCommand = OPEN_FORM;
    private String psFormName = "";
    private String psObjectName = "";
    private Integer pnUserRight;
    private boolean pbActive = true;
    /** Read from the database (saved before): it is updated, never inserted. */
    private boolean pbStored;

    public MenuPlacement copy() {
        MenuPlacement loCopy = new MenuPlacement();
        loCopy.psIndustry = psIndustry;
        loCopy.psCategory = psCategory;
        loCopy.psCommandType = psCommandType;
        loCopy.psCommand = psCommand;
        loCopy.psFormName = psFormName;
        loCopy.psObjectName = psObjectName;
        loCopy.pnUserRight = pnUserRight;
        loCopy.pbActive = pbActive;
        loCopy.pbStored = pbStored;
        return loCopy;
    }

    /** Industry + category: the row's key within its menu item. */
    public String key() {
        return psIndustry + "|" + psCategory;
    }

    public String getIndustry() {
        return psIndustry;
    }

    public void setIndustry(String fsValue) {
        psIndustry = nvl(fsValue).trim();
    }

    public String getCategory() {
        return psCategory;
    }

    public void setCategory(String fsValue) {
        psCategory = nvl(fsValue).trim();
    }

    public String getCommandType() {
        return psCommandType;
    }

    public void setCommandType(String fsValue) {
        psCommandType = nvl(fsValue);
    }

    public String getCommand() {
        return psCommand;
    }

    public void setCommand(String fsValue) {
        psCommand = nvl(fsValue);
    }

    public String getFormName() {
        return psFormName;
    }

    public void setFormName(String fsValue) {
        psFormName = nvl(fsValue);
    }

    public String getObjectName() {
        return psObjectName;
    }

    public void setObjectName(String fsValue) {
        psObjectName = nvl(fsValue).trim();
    }

    /** Null: the menu item's levels apply. */
    public Integer getUserRight() {
        return pnUserRight;
    }

    public void setUserRight(Integer fnValue) {
        pnUserRight = fnValue;
    }

    public boolean isActive() {
        return pbActive;
    }

    public void setActive(boolean fbValue) {
        pbActive = fbValue;
    }

    public boolean isStored() {
        return pbStored;
    }

    public void setStored(boolean fbValue) {
        pbStored = fbValue;
    }

    static String nvl(String fsValue) {
        return fsValue == null ? "" : fsValue;
    }
}
