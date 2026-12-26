package ph.com.guanzongroup.cas.security.controller;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ph.com.guanzongroup.appdriver.agent.security.AccessRights;
import ph.com.guanzongroup.appdriver.agent.security.AccessRules;
import ph.com.guanzongroup.appdriver.base.GuanzonException;

/**
 * Edits what one user, or one position, may open and do. The screen
 * ({@code UserAccessController}) only shows this; the database work is in
 * {@link AccessStore}.
 *
 * <h3>Who may edit what</h3>
 * <ul>
 * <li>System administrator: any user and the position defaults.</li>
 * <li>Department head ({@link AccessRights#isDepartmentHead()}): users of
 * their own department with a lower user level, not themselves, and may only
 * grant what they have themselves. Removing access, or putting a user back
 * on the default, is always possible.</li>
 * </ul>
 *
 * <h3>User mode</h3>
 * Each row shows what the user gets. Clicking it flips it: when the new value
 * equals the default (position template, else user level) the user's own
 * setting is removed; otherwise it is stored as the user's setting (allowed
 * or denied).
 *
 * <h3>Position mode</h3>
 * The position's default list: menu items not ticked are hidden for the
 * position's users; screen actions not set are allowed (by user level).
 */
public class UserAccessEditor {

    public enum Mode {
        NONE, USER, POSITION
    }

    private final AccessStore poStore;
    private final AccessRights poEditor;
    private List<AccessItem> paTree = new ArrayList<>();

    private Mode poMode = Mode.NONE;
    private AccessSubject poSubject;
    private AccessRules poSubjectRules;
    private final Map<String, Boolean> poSaved = new HashMap<>();
    private final Map<String, Boolean> poCurrent = new HashMap<>();

    /** @param foEditor the rights of the user doing the editing */
    public UserAccessEditor(AccessStore foStore, AccessRights foEditor) {
        poStore = foStore;
        poEditor = foEditor;
    }

    /** May the signed-in user use this screen at all? */
    public boolean canEdit() {
        return poEditor.canManageAccess();
    }

    public boolean canEditPositions() {
        return poEditor.isSystemAdmin();
    }

    /** Reads the menu tree (and adds missing action rows). */
    public List<AccessItem> loadTree() throws SQLException, GuanzonException {
        paTree = poStore.loadTree();
        return paTree;
    }

    public List<AccessItem> getTree() {
        return paTree;
    }

    // =====================================================================
    // Opening a subject
    // =====================================================================
    /** Opens a user; returns null, or why the user cannot be edited. */
    public String openUser(String fsUserId) throws SQLException {
        AccessSubject loUser = poStore.findUser(fsUserId);
        if (loUser == null) {
            return "User " + fsUserId + " was not found.";
        }
        String lsWhyNot = whyNotEditable(loUser);
        if (lsWhyNot != null) {
            return lsWhyNot;
        }
        AccessRules loRules = poStore.userRules(loUser.getId());
        Map<String, Boolean> loPersonal = poStore.personal(loUser.getId());

        poMode = Mode.USER;
        poSubject = loUser;
        poSubjectRules = loRules;
        poSaved.clear();
        poSaved.putAll(loPersonal);
        poCurrent.clear();
        poCurrent.putAll(loPersonal);
        return null;
    }

    /** Opens a position's default list (administrators only). */
    public String openPosition(String fsPositionId) throws SQLException {
        if (!canEditPositions()) {
            return "Only a system administrator can change the position defaults.";
        }
        AccessSubject loPosition = poStore.findPosition(fsPositionId);
        if (loPosition == null) {
            return "Position " + fsPositionId + " was not found.";
        }
        Map<String, Boolean> loTemplate = poStore.template(loPosition.getId());

        poMode = Mode.POSITION;
        poSubject = loPosition;
        poSubjectRules = null;
        poSaved.clear();
        poSaved.putAll(loTemplate);
        poCurrent.clear();
        poCurrent.putAll(loTemplate);
        return null;
    }

    /** Null when the signed-in user may edit this user's access. */
    String whyNotEditable(AccessSubject foUser) {
        if (AccessRules.isSystemAdmin(foUser.getUserLevel())) {
            return "System administrators always have full access.";
        }
        if (poEditor.isSystemAdmin()) {
            return null;
        }
        if (!poEditor.isDepartmentHead()) {
            return "Only a system administrator or a department head can change user access.";
        }
        if (foUser.getId().equalsIgnoreCase(poEditor.getUserId())) {
            return "You cannot change your own access.";
        }
        if (poEditor.getDepartmentId().isEmpty() || !poEditor.getDepartmentId().equals(foUser.getDepartmentId())) {
            return "You can only change the access of users in your department.";
        }
        if (foUser.getUserLevel() >= poEditor.getUserLevel()) {
            return "You can only change the access of users below your user level.";
        }
        return null;
    }

    public void close() {
        poMode = Mode.NONE;
        poSubject = null;
        poSubjectRules = null;
        poSaved.clear();
        poCurrent.clear();
    }

    public Mode getMode() {
        return poMode;
    }

    public AccessSubject getSubject() {
        return poSubject;
    }

    // =====================================================================
    // Row state
    // =====================================================================
    /** Allowed for the subject (user: what they get; position: on the default list). */
    public boolean isAllowed(AccessItem foItem) {
        if (foItem.isGroup() || poMode == Mode.NONE) {
            return false;
        }
        Boolean loSet = poCurrent.get(foItem.getCode());
        if (loSet != null) {
            return loSet;
        }
        return defaultOf(foItem);
    }

    /** What the subject gets without a setting of its own. */
    boolean defaultOf(AccessItem foItem) {
        if (poMode == Mode.POSITION) {
            return foItem.isAction(); //not listed: menu hidden, action by user level
        }
        AccessRules.Decision loDecision = foItem.isMenu()
                ? poSubjectRules.defaultMenu(foItem.getCode(), foItem.getUserRight())
                : poSubjectRules.defaultAction(foItem.getCode(), foItem.getUserRight());
        return loDecision.allowed;
    }

    /** Text for the Source column. */
    public String sourceOf(AccessItem foItem) {
        if (foItem.isGroup() || poMode == Mode.NONE) {
            return "";
        }
        Boolean loSet = poCurrent.get(foItem.getCode());
        if (poMode == Mode.POSITION) {
            if (loSet != null) {
                return "Position default";
            }
            return foItem.isMenu() ? "Not on the list" : "Not set (by user level)";
        }
        AccessRules.Decision loDefault = foItem.isMenu()
                ? poSubjectRules.defaultMenu(foItem.getCode(), foItem.getUserRight())
                : poSubjectRules.defaultAction(foItem.getCode(), foItem.getUserRight());
        if (loSet != null) {
            return "User setting (default: " + (loDefault.allowed ? "allowed" : "denied")
                    + " by " + loDefault.source.getLabel().toLowerCase() + ")";
        }
        return loDefault.source.getLabel();
    }

    /** May the signed-in user change this row now? */
    public boolean isEditable(AccessItem foItem) {
        if (foItem.isGroup() || poMode == Mode.NONE || foItem.getCode() == null) {
            return false;
        }
        if (poMode == Mode.POSITION || poEditor.isSystemAdmin()) {
            return true;
        }
        //a head can always remove access or go back to the default; grant only what they have
        return isAllowed(foItem) || defaultOf(foItem) || editorHas(foItem);
    }

    private boolean editorHas(AccessItem foItem) {
        return foItem.isMenu()
                ? poEditor.getRules().menu(foItem.getCode(), foItem.getUserRight())
                : poEditor.getRules().action(foItem.getCode(), foItem.getUserRight());
    }

    /** Flips a row. Returns null, or why it was not changed. */
    public String toggle(AccessItem foItem) {
        return set(foItem, !isAllowed(foItem));
    }

    /** Sets a row to allowed / denied. Returns null, or why it was not changed. */
    public String set(AccessItem foItem, boolean fbAllowed) {
        if (!isEditable(foItem)) {
            return poMode == Mode.NONE ? "Open a user or a position first." : "You cannot change this item.";
        }
        if (isAllowed(foItem) == fbAllowed) {
            return null;
        }
        if (poMode == Mode.POSITION) {
            poCurrent.put(foItem.getCode(), fbAllowed);
            return null;
        }
        boolean lbDefault = defaultOf(foItem);
        if (fbAllowed == lbDefault) {
            poCurrent.remove(foItem.getCode());
            return null;
        }
        if (fbAllowed && !poEditor.isSystemAdmin() && !editorHas(foItem)) {
            return "You can only give access that you have yourself.";
        }
        poCurrent.put(foItem.getCode(), fbAllowed);
        return null;
    }

    /** Sets every changeable row under a group or menu item. Returns how many could not be changed. */
    public int setAll(AccessItem foRoot, boolean fbAllowed) {
        int lnRefused = 0;
        for (AccessItem loItem : foRoot.flatten()) {
            if (loItem.isGroup()) {
                continue;
            }
            if (set(loItem, fbAllowed) != null) {
                lnRefused++;
            }
        }
        return lnRefused;
    }

    /** User: removes every user setting (back to the position default). Position: clears the list. */
    public void resetToDefault() {
        poCurrent.clear();
    }

    /** Allowed rows / settable rows under a group (for its summary). */
    public int[] count(AccessItem foGroup) {
        int lnAllowed = 0;
        int lnTotal = 0;
        for (AccessItem loItem : foGroup.flatten()) {
            if (loItem.isMenu()) {
                lnTotal++;
                if (isAllowed(loItem)) {
                    lnAllowed++;
                }
            }
        }
        return new int[]{lnAllowed, lnTotal};
    }

    public boolean hasChanges() {
        return poMode != Mode.NONE && !poSaved.equals(poCurrent);
    }

    /** Saves the changes of the open user or position. */
    public void save() throws SQLException, GuanzonException {
        if (!hasChanges()) {
            return;
        }
        Set<String> laCodes = new HashSet<>(poSaved.keySet());
        laCodes.addAll(poCurrent.keySet());
        Map<String, Boolean> loChanges = new HashMap<>(); //null value: remove
        for (String lsCode : laCodes) {
            Boolean loOld = poSaved.get(lsCode);
            Boolean loNew = poCurrent.get(lsCode);
            if (loOld == null ? loNew != null : !loOld.equals(loNew)) {
                loChanges.put(lsCode, loNew);
            }
        }
        if (poMode == Mode.USER) {
            poStore.saveUser(poSubject, loChanges);
        } else {
            poStore.savePosition(poSubject, loChanges);
        }
        poSaved.clear();
        poSaved.putAll(poCurrent);
    }

    /** Throws away the unsaved changes. */
    public void undo() {
        poCurrent.clear();
        poCurrent.putAll(poSaved);
    }
}
