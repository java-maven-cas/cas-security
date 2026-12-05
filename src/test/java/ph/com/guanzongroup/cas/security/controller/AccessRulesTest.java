package ph.com.guanzongroup.cas.security.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import ph.com.guanzongroup.appdriver.agent.security.AccessRules;
import org.junit.Test;

/** The order of the access rules (appdriver-agent's AccessRules). */
public class AccessRulesTest {

    private static final int ENCODER = 1;
    private static final int SUPERVISOR = 2;

    private static Map<String, Boolean> map(Object... faPairs) {
        Map<String, Boolean> loMap = new HashMap<>();
        for (int i = 0; i < faPairs.length; i += 2) {
            loMap.put((String) faPairs[i], (Boolean) faPairs[i + 1]);
        }
        return loMap;
    }

    @Test
    public void adminAlwaysAllowed() {
        AccessRules loRules = new AccessRules(64, true, map("MNU1", false), map("MNU1", false), true);
        assertTrue(loRules.menu("MNU1", ENCODER));
        assertTrue(loRules.action("SCA1", ENCODER));
        assertEquals(AccessRules.Source.ADMIN, loRules.decideMenu("MNU1", 1).source);
    }

    @Test
    public void personalSettingWins() {
        AccessRules loRules = new AccessRules(ENCODER, true, map("MNU1", true, "MNU2", false), map("MNU1", false, "MNU2", true), true);
        assertFalse(loRules.menu("MNU1", null));
        assertTrue(loRules.menu("MNU2", null));
        assertEquals(AccessRules.Source.PERSONAL, loRules.decideMenu("MNU1", null).source);
    }

    @Test
    public void templateIsTheMenuList() {
        AccessRules loRules = new AccessRules(ENCODER, true, map("MNU1", true), null, true);
        assertTrue(loRules.menu("MNU1", SUPERVISOR)); //template beats user level
        assertFalse(loRules.menu("MNU2", ENCODER)); //not on the list
        assertEquals(AccessRules.Source.POSITION, loRules.decideMenu("MNU2", ENCODER).source);
    }

    @Test
    public void templateActionsNotListedFallToUserLevel() {
        AccessRules loRules = new AccessRules(ENCODER, true, map("SCA1", false), null, true);
        assertFalse(loRules.action("SCA1", 255));
        assertTrue(loRules.action("SCA2", 255));
        assertFalse(loRules.action("SCA3", SUPERVISOR));
    }

    @Test
    public void withoutTemplateMenusFollowUserLevel() {
        AccessRules loRules = new AccessRules(ENCODER, false, null, null, true);
        assertTrue(loRules.menu("MNU1", ENCODER | SUPERVISOR));
        assertFalse(loRules.menu("MNU2", SUPERVISOR));
        assertTrue(loRules.menu("MNU3", null)); //no rights set: everyone
        assertTrue(loRules.menu("MNU4", 0));
    }

    @Test
    public void menuDefaultAllKeepsIntegsysBehavior() {
        AccessRules loRules = new AccessRules(ENCODER, false, null, null, false);
        assertTrue(loRules.menu("MNU2", SUPERVISOR));
    }

    @Test
    public void actionWithoutRowIsAllowed() {
        AccessRules loRules = new AccessRules(ENCODER, true, map(), map(), true);
        assertTrue(loRules.action(null, null));
        assertEquals(AccessRules.Source.NOT_CONTROLLED, loRules.decideAction(null, null).source);
    }
}
