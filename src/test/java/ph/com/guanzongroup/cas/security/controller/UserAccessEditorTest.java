package ph.com.guanzongroup.cas.security.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import ph.com.guanzongroup.appdriver.agent.security.AccessRights;
import ph.com.guanzongroup.appdriver.agent.security.AccessRules;
import org.junit.Before;
import org.junit.Test;

/** Who may edit what, and how a click is stored. No database: a fake store. */
public class UserAccessEditorTest {

    private static final int ENCODER = 1;
    private static final int HEAD = 16;

    private FakeStore poStore;
    private AccessItem poMenuA;   //the head has it
    private AccessItem poMenuB;   //the head does not have it
    private AccessItem poAction;  //screen action under A
    private AccessItem poGroup;

    /** In-memory store. */
    static final class FakeStore extends AccessStore {

        final Map<String, AccessSubject> users = new HashMap<>();
        final Map<String, AccessRules> rules = new HashMap<>();
        final Map<String, Map<String, Boolean>> personal = new HashMap<>();
        final Map<String, Map<String, Boolean>> templates = new HashMap<>();
        List<AccessItem> tree = new ArrayList<>();
        Map<String, Boolean> savedChanges;
        String savedFor;

        FakeStore() {
            super(null);
        }

        @Override
        public List<AccessItem> loadTree() {
            return tree;
        }

        @Override
        public AccessSubject findUser(String fsUserId) {
            return users.get(fsUserId);
        }

        @Override
        public AccessSubject findPosition(String fsPositionId) {
            return AccessSubject.position(fsPositionId, "Position " + fsPositionId);
        }

        @Override
        public AccessRules userRules(String fsUserId) {
            return rules.get(fsUserId);
        }

        @Override
        public Map<String, Boolean> personal(String fsUserId) {
            return personal.containsKey(fsUserId) ? personal.get(fsUserId) : new HashMap<String, Boolean>();
        }

        @Override
        public Map<String, Boolean> template(String fsPositionId) {
            return templates.containsKey(fsPositionId) ? templates.get(fsPositionId) : new HashMap<String, Boolean>();
        }

        @Override
        public void saveUser(AccessSubject foUser, Map<String, Boolean> foChanges) {
            savedFor = "user " + foUser.getId();
            savedChanges = foChanges;
        }

        @Override
        public void savePosition(AccessSubject foPosition, Map<String, Boolean> foChanges) {
            savedFor = "position " + foPosition.getId();
            savedChanges = foChanges;
        }
    }

    @Before
    public void setUp() throws Exception {
        poStore = new FakeStore();
        poGroup = new AccessItem(AccessItem.Kind.GROUP, null, "G", "Purchasing", null);
        poMenuA = new AccessItem(AccessItem.Kind.MENU, "MNUA", "A", "PO Entry", null);
        poMenuB = new AccessItem(AccessItem.Kind.MENU, "MNUB", "B", "PO Approval", null);
        poAction = new AccessItem(AccessItem.Kind.ACTION, "SCA1", "A", "Print", 255);
        poGroup.addChild(poMenuA);
        poGroup.addChild(poMenuB);
        poMenuA.addChild(poAction);
        poStore.tree = Arrays.asList(poGroup);

        //clerk: position template gives A only
        Map<String, Boolean> loTemplate = new HashMap<>();
        loTemplate.put("MNUA", true);
        poStore.users.put("CLERK", new AccessSubject("CLERK", "Clerk", "P01", "Clerk", "D1", "Purchasing", ENCODER));
        poStore.rules.put("CLERK", new AccessRules(ENCODER, true, loTemplate, null, true));
        poStore.users.put("OTHERDEPT", new AccessSubject("OTHERDEPT", "Other", "P01", "Clerk", "D2", "Sales", ENCODER));
        poStore.rules.put("OTHERDEPT", new AccessRules(ENCODER, true, loTemplate, null, true));
        poStore.users.put("PEER", new AccessSubject("PEER", "Peer", "P02", "Head", "D1", "Purchasing", HEAD));
        poStore.users.put("ADMIN2", new AccessSubject("ADMIN2", "Admin", "", "", "D1", "", 64));
    }

    /** Department head of D1 who has menu A and the action, but not menu B. */
    private UserAccessEditor headEditor() {
        Map<String, Boolean> loHead = new HashMap<>();
        loHead.put("MNUA", true);
        AccessRules loRules = new AccessRules(HEAD, true, loHead, null, true);
        return new UserAccessEditor(poStore, AccessRights.fromRules("HEAD", "P02", "D1", loRules));
    }

    private UserAccessEditor adminEditor() {
        return new UserAccessEditor(poStore, AccessRights.fromRules("ADMIN", "", "D9", new AccessRules(64, false, null, null, true)));
    }

    @Test
    public void headEditsOnlyOwnDepartmentBelowOwnLevel() throws Exception {
        UserAccessEditor loEditor = headEditor();
        assertTrue(loEditor.canEdit());
        assertFalse(loEditor.canEditPositions());
        assertNull(loEditor.openUser("CLERK"));
        assertNotNull(loEditor.openUser("OTHERDEPT"));
        assertNotNull(loEditor.openUser("PEER"));
        assertNotNull(loEditor.openUser("ADMIN2"));
        assertNotNull(loEditor.openPosition("P01"));
    }

    @Test
    public void headCannotEditSelf() {
        UserAccessEditor loEditor = headEditor();
        String lsWhy = loEditor.whyNotEditable(new AccessSubject("HEAD", "Me", "P02", "", "D1", "", ENCODER));
        assertNotNull(lsWhy);
    }

    @Test
    public void headGrantsOnlyWhatHeHas() throws Exception {
        UserAccessEditor loEditor = headEditor();
        loEditor.openUser("CLERK");
        assertTrue(loEditor.isAllowed(poMenuA));
        assertFalse(loEditor.isAllowed(poMenuB));
        assertFalse(loEditor.isEditable(poMenuB)); //denied, default denied, head lacks it
        assertNotNull(loEditor.toggle(poMenuB));
        assertFalse(loEditor.hasChanges());

        //removing access is always allowed
        assertNull(loEditor.toggle(poMenuA));
        assertFalse(loEditor.isAllowed(poMenuA));
        assertTrue(loEditor.hasChanges());
        assertTrue(loEditor.sourceOf(poMenuA).startsWith("User setting"));
    }

    @Test
    public void flippingBackRemovesTheUserSetting() throws Exception {
        UserAccessEditor loEditor = headEditor();
        loEditor.openUser("CLERK");
        loEditor.toggle(poMenuA);
        loEditor.toggle(poMenuA);
        assertTrue(loEditor.isAllowed(poMenuA));
        assertFalse(loEditor.hasChanges());
        assertEquals("Position default", loEditor.sourceOf(poMenuA));
    }

    @Test
    public void adminGrantsAnythingAndSaveSendsOnlyChanges() throws Exception {
        Map<String, Boolean> loOwn = new HashMap<>();
        loOwn.put("SCA1", false);
        poStore.personal.put("CLERK", loOwn);
        UserAccessEditor loEditor = adminEditor();
        assertNull(loEditor.openUser("CLERK"));
        assertFalse(loEditor.isAllowed(poAction));

        assertNull(loEditor.toggle(poMenuB)); //grant B
        assertNull(loEditor.toggle(poAction)); //back to default: setting removed
        loEditor.save();

        assertEquals("user CLERK", poStore.savedFor);
        assertEquals(2, poStore.savedChanges.size());
        assertEquals(Boolean.TRUE, poStore.savedChanges.get("MNUB"));
        assertTrue(poStore.savedChanges.containsKey("SCA1"));
        assertNull(poStore.savedChanges.get("SCA1"));
        assertFalse(loEditor.hasChanges());
    }

    @Test
    public void positionListStartsEmptyForMenus() throws Exception {
        UserAccessEditor loEditor = adminEditor();
        assertNull(loEditor.openPosition("P05"));
        assertFalse(loEditor.isAllowed(poMenuA));
        assertTrue(loEditor.isAllowed(poAction));
        assertEquals("Not on the list", loEditor.sourceOf(poMenuA));

        assertEquals(0, loEditor.setAll(poGroup, true));
        assertArrayEquals(new int[]{2, 2}, loEditor.count(poGroup));
        loEditor.save();
        assertEquals("position P05", poStore.savedFor);
        assertEquals(Boolean.TRUE, poStore.savedChanges.get("MNUA"));
        assertEquals(Boolean.TRUE, poStore.savedChanges.get("MNUB"));
        assertFalse(poStore.savedChanges.containsKey("SCA1")); //already allowed: not stored
    }

    @Test
    public void setAllCountsRefusals() throws Exception {
        UserAccessEditor loEditor = headEditor();
        loEditor.openUser("CLERK");
        assertEquals(1, loEditor.setAll(poGroup, true)); //B refused
        loEditor.resetToDefault();
        assertFalse(loEditor.hasChanges());
    }

    @Test
    public void nothingOpen() {
        UserAccessEditor loEditor = adminEditor();
        assertFalse(loEditor.isAllowed(poMenuA));
        assertFalse(loEditor.isEditable(poMenuA));
        assertNotNull(loEditor.toggle(poMenuA));
        assertFalse(loEditor.hasChanges());
    }

    private static void assertArrayEquals(int[] faExpected, int[] faActual) {
        org.junit.Assert.assertArrayEquals(faExpected, faActual);
    }
}
