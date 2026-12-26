package ph.com.guanzongroup.cas.security.controller;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Checks a menu item before it is saved (no database here). Errors stop the
 * save; warnings are shown and the user decides.
 */
public final class MenuRules {

    /** Codes of the CAS menu: "25" + 8 digits (every CAS row in the test DB, 2026-12-08). */
    public static final String CODE_PREFIX = "25";
    public static final int CODE_LENGTH = 10;
    static final int NAME_LENGTH = 128;
    static final int CATEGORY_LENGTH = 7;
    static final int OBJECT_LENGTH = 128;

    private MenuRules() {
    }

    /** The result: errors (no save) and warnings (ask). */
    public static final class Check {

        private final List<String> paErrors = new ArrayList<>();
        private final List<String> paWarnings = new ArrayList<>();

        public List<String> getErrors() {
            return paErrors;
        }

        public List<String> getWarnings() {
            return paWarnings;
        }

        public boolean isOk() {
            return paErrors.isEmpty();
        }
    }

    /**
     * Suggests the code after the highest CAS code ("25" + 8 digits), e.g.
     * 2500000301 gives 2500000302. NOTE: the numbering rule is not documented;
     * the user confirms or changes the suggestion.
     */
    public static String nextCode(String fsHighest) {
        long lnNext = 1;
        if (fsHighest != null && fsHighest.matches(CODE_PREFIX + "[0-9]{8}")) {
            lnNext = Long.parseLong(fsHighest.substring(CODE_PREFIX.length())) + 1;
        }
        String lsDigits = String.format("%08d", lnNext);
        return lsDigits.length() > 8 ? "" : CODE_PREFIX + lsDigits;
    }

    /**
     * @param foItem the item to save
     * @param fbNew a new row (its code must be free)
     * @param foMenus every CAS menu row by code (the saved ones)
     * @param faModules the active module codes
     * @param foModulesOn industry code to the module codes on for it
     * @param foRegistered true when a module registers a screen for this key
     */
    public static Check check(MenuDefinition foItem, boolean fbNew, Map<String, MenuDefinition> foMenus,
            Set<String> faModules, Map<String, Set<String>> foModulesOn, Predicate<String> foRegistered) {
        Check loCheck = new Check();
        List<String> laErrors = loCheck.paErrors;
        List<String> laWarnings = loCheck.paWarnings;
        String lsCode = foItem.getCode();

        if (!lsCode.matches("[0-9A-Za-z]{" + CODE_LENGTH + "}")) {
            laErrors.add("The code must be " + CODE_LENGTH + " letters or digits.");
        } else if (fbNew && foMenus.containsKey(lsCode)) {
            laErrors.add("Code " + lsCode + " is already used by \"" + foMenus.get(lsCode).getName() + "\".");
        } else if (fbNew && !lsCode.startsWith(CODE_PREFIX)) {
            laWarnings.add("Code " + lsCode + " does not start with " + CODE_PREFIX + " like the other CAS menu codes.");
        }
        if (foItem.getName().isEmpty()) {
            laErrors.add("Enter the name shown in the menu.");
        } else if (foItem.getName().length() > NAME_LENGTH) {
            laErrors.add("The name is longer than " + NAME_LENGTH + " characters.");
        }
        if (foItem.getDescription().length() > NAME_LENGTH) {
            laErrors.add("The description is longer than " + NAME_LENGTH + " characters.");
        }
        checkParent(foItem, foMenus, laErrors);
        if (foItem.getModule().isEmpty()) {
            laErrors.add("Pick the module: the menu shows only in industries where the module is on.");
        } else if (!faModules.contains(foItem.getModule())) {
            laErrors.add("Module " + foItem.getModule() + " is not an active module.");
        }
        if (foItem.getOrder() < 0 || foItem.getOrder() > Short.MAX_VALUE) {
            laErrors.add("The order must be from 0 to " + Short.MAX_VALUE + ".");
        }
        Integer lnRight = foItem.getUserRight();
        if (lnRight == null || (lnRight & MenuLevels.ALL) == 0) {
            laErrors.add("Tick at least one level who sees it by default (system administrators always see every item).");
        } else if (lnRight > 255) {
            laErrors.add("The levels value is above 255.");
        }

        boolean lbHasChildren = false;
        for (MenuDefinition loOther : foMenus.values()) {
            if (lsCode.equals(loOther.getParent()) && !lsCode.equals(loOther.getCode())) {
                lbHasChildren = true;
                break;
            }
        }
        List<MenuPlacement> laActive = foItem.activePlacements();
        if (foItem.isScreen()) {
            if (lbHasChildren) {
                laErrors.add("It has items under it, so it must stay a group.");
            }
            if (laActive.isEmpty()) {
                laErrors.add("Add at least one industry and category where the screen shows.");
            }
            checkPlacements(foItem, foModulesOn, foRegistered, laErrors, laWarnings);
        } else if (!laActive.isEmpty()) {
            laErrors.add("A group opens no screen: remove its industries and categories, or make it a screen.");
        }
        if (!foItem.isActive() && lbHasChildren) {
            laWarnings.add("It is inactive: the items under it no longer show either.");
        }
        return loCheck;
    }

    private static void checkParent(MenuDefinition foItem, Map<String, MenuDefinition> foMenus, List<String> faErrors) {
        String lsParent = foItem.getParent();
        if (lsParent.isEmpty()) {
            return;
        }
        MenuDefinition loParent = foMenus.get(lsParent);
        if (loParent == null) {
            faErrors.add("Group " + lsParent + " does not exist.");
            return;
        }
        if (loParent.isScreen()) {
            faErrors.add("\"" + loParent.getName() + "\" opens a screen; put the item under a group.");
            return;
        }
        //no loops: the item can't go under itself or under an item below it
        Set<String> laSeen = new HashSet<>();
        String lsAt = lsParent;
        while (!lsAt.isEmpty() && laSeen.add(lsAt)) {
            if (lsAt.equals(foItem.getCode())) {
                faErrors.add("An item can't go under itself or under an item below it.");
                return;
            }
            MenuDefinition loAt = foMenus.get(lsAt);
            lsAt = loAt == null ? "" : loAt.getParent();
        }
    }

    private static void checkPlacements(MenuDefinition foItem, Map<String, Set<String>> foModulesOn,
            Predicate<String> foRegistered, List<String> faErrors, List<String> faWarnings) {
        Set<String> laKeys = new HashSet<>();
        for (MenuPlacement loPlacement : foItem.activePlacements()) {
            String lsWhere = "industry " + loPlacement.getIndustry() + " / category "
                    + (loPlacement.getCategory().isEmpty() ? "(blank)" : loPlacement.getCategory());
            if (!loPlacement.getIndustry().matches("[0-9A-Za-z]{2}")) {
                faErrors.add("Pick the industry of each row.");
                continue;
            }
            if (loPlacement.getCategory().length() > CATEGORY_LENGTH) {
                faErrors.add(lsWhere + ": the category code is longer than " + CATEGORY_LENGTH + ".");
            }
            if (!laKeys.add(loPlacement.key())) {
                faErrors.add(lsWhere + " is listed twice.");
            }
            if (loPlacement.getObjectName().isEmpty()) {
                faErrors.add(lsWhere + ": pick the screen it opens.");
            } else if (loPlacement.getObjectName().length() > OBJECT_LENGTH) {
                faErrors.add(lsWhere + ": the screen key is longer than " + OBJECT_LENGTH + ".");
            } else if (!foRegistered.test(loPlacement.getObjectName())) {
                faWarnings.add(lsWhere + ": no module registers " + loPlacement.getObjectName()
                        + "; cas-app will say the screen is not available.");
            }
            Integer lnOwn = loPlacement.getUserRight();
            if (lnOwn != null && (lnOwn & MenuLevels.ALL) == 0) {
                faErrors.add(lsWhere + ": tick at least one level, or use the item's levels.");
            }
            Set<String> laOn = foModulesOn.get(loPlacement.getIndustry());
            if (laOn != null && !laOn.contains(foItem.getModule())) {
                faWarnings.add(lsWhere + ": module " + foItem.getModule() + " is not on for industry "
                        + loPlacement.getIndustry() + ", so the item will not show there.");
            }
        }
    }
}
