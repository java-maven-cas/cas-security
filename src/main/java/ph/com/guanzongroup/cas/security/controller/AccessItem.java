package ph.com.guanzongroup.cas.security.controller;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One row of the User Access tree: a menu group, a menu item, or a screen
 * action under a menu item.
 *
 * <p>
 * The allowed / denied state is not kept here but in
 * {@link UserAccessEditor}, by action code: the same screen action can show
 * under two menu items and is one setting.</p>
 */
public final class AccessItem {

    public enum Kind {
        /** A menu group (no command): not set by itself. */
        GROUP,
        /** A menu item that opens something. */
        MENU,
        /** A screen action (button) of the screen a menu item opens. */
        ACTION
    }

    private final Kind poKind;
    private final String psCode;
    private final String psMenuCode;
    private final String psLabel;
    private final Integer pnUserRight;
    private final List<AccessItem> paChildren = new ArrayList<>();

    /**
     * @param fsCode action code in xxxSysAction (MNU + menu code for menu
     * items); null for a group
     * @param fsMenuCode menu code (groups and menu items)
     * @param fnUserRight nUserRght of the action (null: every level)
     */
    public AccessItem(Kind foKind, String fsCode, String fsMenuCode, String fsLabel, Integer fnUserRight) {
        poKind = foKind;
        psCode = fsCode;
        psMenuCode = fsMenuCode;
        psLabel = fsLabel == null ? "" : fsLabel;
        pnUserRight = fnUserRight;
    }

    public Kind getKind() {
        return poKind;
    }

    public boolean isGroup() {
        return poKind == Kind.GROUP;
    }

    public boolean isMenu() {
        return poKind == Kind.MENU;
    }

    public boolean isAction() {
        return poKind == Kind.ACTION;
    }

    public String getCode() {
        return psCode;
    }

    public String getMenuCode() {
        return psMenuCode;
    }

    public String getLabel() {
        return psLabel;
    }

    public Integer getUserRight() {
        return pnUserRight;
    }

    public List<AccessItem> getChildren() {
        return Collections.unmodifiableList(paChildren);
    }

    void addChild(AccessItem foChild) {
        paChildren.add(foChild);
    }

    /** This row and every row under it. */
    public List<AccessItem> flatten() {
        List<AccessItem> laAll = new ArrayList<>();
        laAll.add(this);
        for (AccessItem loChild : paChildren) {
            laAll.addAll(loChild.flatten());
        }
        return laAll;
    }

    @Override
    public String toString() {
        return psLabel;
    }
}
