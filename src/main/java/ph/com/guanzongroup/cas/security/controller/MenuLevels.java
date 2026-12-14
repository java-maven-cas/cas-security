package ph.com.guanzongroup.cas.security.controller;

import java.util.ArrayList;
import java.util.List;

/**
 * The user levels a menu item's nUserRght can hold (a bit per level, as
 * appdriver-constant UserRight). System administrators (64, 128) always see
 * every item, so they are not offered.
 */
public final class MenuLevels {

    public static final int ENCODER = 1;
    public static final int SUPERVISOR = 2;
    public static final int BRANCH_MANAGER = 4;
    public static final int AREA_MANAGER = 8;
    public static final int DEPARTMENT_MANAGER = 16;
    public static final int AUDIT = 32;

    /** Levels in the order the screen shows them. */
    public static final int[] LEVELS = {ENCODER, SUPERVISOR, BRANCH_MANAGER, AREA_MANAGER, DEPARTMENT_MANAGER, AUDIT};
    public static final String[] NAMES = {"Encoder", "Supervisor", "Branch Manager", "Area Manager", "Department Manager", "Audit"};

    /** Every level above (1 + 2 + 4 + 8 + 16 + 32). */
    public static final int ALL = 63;

    private MenuLevels() {
    }

    /** The level names in a value, e.g. 19: "Encoder, Supervisor, Department Manager". */
    public static String describe(Integer fnRight) {
        if (fnRight == null) {
            return "Item default";
        }
        if (fnRight == 0) {
            return "Everyone";
        }
        List<String> laNames = new ArrayList<>();
        for (int lnCtr = 0; lnCtr < LEVELS.length; lnCtr++) {
            if ((fnRight & LEVELS[lnCtr]) != 0) {
                laNames.add(NAMES[lnCtr]);
            }
        }
        if ((fnRight & ~ALL & 0xFF) != 0) {
            laNames.add("other bits " + (fnRight & ~ALL));
        }
        return laNames.isEmpty() ? "Administrators only" : String.join(", ", laNames);
    }

    public static boolean has(int fnRight, int fnLevel) {
        return (fnRight & fnLevel) != 0;
    }
}
