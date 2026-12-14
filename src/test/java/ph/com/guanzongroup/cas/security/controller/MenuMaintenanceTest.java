package ph.com.guanzongroup.cas.security.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Before;
import org.junit.Test;

/** Menu Maintenance rules and the SQL of a save (owner 2026-12-08; no database). */
public class MenuMaintenanceTest {

    private static final String SCREEN = "ph.com.guanzongroup.integsys.views.PurchaseOrder_EntryMCController";

    private Map<String, MenuDefinition> menus;
    private final Set<String> modules = new HashSet<>(Arrays.asList("PUR", "INV"));
    private final Map<String, Set<String>> modulesOn = new HashMap<>();

    private static MenuDefinition item(String fsCode, String fsParent, String fsName, boolean fbScreen) {
        MenuDefinition loItem = new MenuDefinition();
        loItem.setCode(fsCode);
        loItem.setParent(fsParent);
        loItem.setName(fsName);
        loItem.setModule("PUR");
        loItem.setUserRight(MenuLevels.ENCODER);
        loItem.setScreen(fbScreen);
        if (fbScreen) {
            loItem.getPlacements().add(place("01", "0000003", SCREEN));
        }
        return loItem;
    }

    private static MenuPlacement place(String fsIndustry, String fsCategory, String fsScreen) {
        MenuPlacement loPlace = new MenuPlacement();
        loPlace.setIndustry(fsIndustry);
        loPlace.setCategory(fsCategory);
        loPlace.setObjectName(fsScreen);
        return loPlace;
    }

    @Before
    public void setUp() {
        menus = new LinkedHashMap<>();
        menus.put("2500000001", item("2500000001", "", "Purchasing", false));
        menus.put("2500000016", item("2500000016", "2500000001", "Order", false));
        menus.put("2500000017", item("2500000017", "2500000016", "New", true));
        modulesOn.put("01", new HashSet<>(Arrays.asList("PUR")));
        modulesOn.put("03", new HashSet<>(Arrays.asList("INV")));
    }

    private MenuRules.Check check(MenuDefinition foItem, boolean fbNew) {
        return MenuRules.check(foItem, fbNew, menus, modules, modulesOn, SCREEN::equals);
    }

    @Test
    public void suggestsTheNextCode() {
        assertEquals("2500000302", MenuRules.nextCode("2500000301"));
        assertEquals("2500000001", MenuRules.nextCode(null));
        assertEquals("2500000001", MenuRules.nextCode("XX12"));
        assertEquals("", MenuRules.nextCode("2599999999")); //no room left: the user types one
    }

    @Test
    public void aCompleteScreenPasses() {
        MenuRules.Check loCheck = check(item("2500000302", "2500000016", "Print", true), true);
        assertTrue(loCheck.getErrors().toString(), loCheck.isOk());
        assertTrue(loCheck.getWarnings().toString(), loCheck.getWarnings().isEmpty());
    }

    @Test
    public void codeMustBeTenAndFree() {
        assertFalse(check(item("25000", "", "X", false), true).isOk());
        assertFalse(check(item("2500000017", "", "X", false), true).isOk()); //used
        assertTrue(check(item("2500000017", "2500000016", "New", true), false).isOk()); //itself, updating
        assertTrue(check(item("9900000001", "", "X", false), true).getWarnings().get(0).contains("25"));
    }

    @Test
    public void nameModuleAndLevelsAreNeeded() {
        MenuDefinition loItem = item("2500000302", "", "", false);
        loItem.setModule("");
        loItem.setUserRight(MenuLevels.ALL & 0); //no level ticked
        List<String> laErrors = check(loItem, true).getErrors();
        assertEquals(laErrors.toString(), 3, laErrors.size());
        loItem.setName("Reports");
        loItem.setModule("XYZ");
        loItem.setUserRight(128); //administrators only is not a default
        assertEquals(2, check(loItem, true).getErrors().size());
    }

    @Test
    public void parentMustBeAGroupAndNoLoops() {
        assertFalse(check(item("2500000302", "2500000017", "X", false), true).isOk()); //under a screen
        assertFalse(check(item("2500000302", "2500000999", "X", false), true).isOk()); //no such group
        MenuDefinition loPurchasing = menus.get("2500000001").copy();
        loPurchasing.setParent("2500000016"); //under its own child
        assertFalse(check(loPurchasing, false).isOk());
    }

    @Test
    public void groupsOpenNothingAndScreensShowSomewhere() {
        MenuDefinition loGroup = item("2500000302", "", "X", false);
        loGroup.getPlacements().add(place("01", "0000003", SCREEN));
        assertFalse(check(loGroup, true).isOk());
        MenuDefinition loScreen = item("2500000302", "", "X", true);
        loScreen.getPlacements().get(0).setActive(false);
        assertFalse(check(loScreen, true).isOk());
        MenuDefinition loOrder = menus.get("2500000016").copy();
        loOrder.setScreen(true); //it has items under it
        loOrder.getPlacements().add(place("01", "0000003", SCREEN));
        assertFalse(check(loOrder, false).isOk());
    }

    @Test
    public void rowsAreCheckedAndWarned() {
        MenuDefinition loItem = item("2500000302", "2500000016", "X", true);
        loItem.getPlacements().add(place("01", "0000003", SCREEN)); //twice
        assertFalse(check(loItem, true).isOk());

        loItem = item("2500000302", "2500000016", "X", true);
        loItem.getPlacements().add(place("03", "0000005", "some.Unregistered"));
        MenuRules.Check loCheck = check(loItem, true);
        assertTrue(loCheck.isOk());
        assertEquals(loCheck.getWarnings().toString(), 2, loCheck.getWarnings().size()); //not registered, module off in 03

        loItem.getPlacements().get(1).setUserRight(64);
        assertFalse(check(loItem, true).isOk()); //own levels with no level
    }

    @Test
    public void newItemSQL() {
        MenuDefinition loItem = item("2500000302", "2500000016", "Print O'Brien", true);
        loItem.setDescription("");
        List<String> laSQL = MenuStore.saveSQL(loItem, null, "M001");
        assertEquals(2, laSQL.size());
        assertTrue(laSQL.get(0).startsWith("INSERT INTO xxxSysMenu ("));
        assertTrue(laSQL.get(0).contains("'2500000302', 'CAS', 'PUR', 1, 'Print O\\'Brien', 'Print O\\'Brien'")
                || laSQL.get(0).contains("'2500000302', 'CAS', 'PUR', 1, 'Print O''Brien', 'Print O''Brien'"));
        assertTrue(laSQL.get(0).contains("'2500000016', 1, CURDATE(), '1', 'M001', NOW()"));
        assertTrue(laSQL.get(1).startsWith("INSERT INTO xxxSysMenuOthers ("));
        assertTrue(laSQL.get(1).contains("'JAVA', 'OPEN FORM'"));
        assertTrue(laSQL.get(1).contains("ON DUPLICATE KEY UPDATE"));
        assertTrue(laSQL.get(1).contains(", NULL, CURDATE(), '1'")); //no own levels: the item's apply
        for (String lsSQL : laSQL) {
            assertFalse(lsSQL, lsSQL.toUpperCase().contains("DELETE"));
        }
    }

    @Test
    public void updateWritesOnlyChangedRows() {
        MenuDefinition loBefore = item("2500000017", "2500000016", "New", true);
        loBefore.getPlacements().get(0).setStored(true);
        loBefore.getPlacements().add(place("02", "0000003", SCREEN));
        loBefore.getPlacements().get(1).setStored(true);
        MenuDefinition loItem = loBefore.copy();
        loItem.setUserRight(19);
        loItem.getPlacements().get(1).setActive(false); //deactivated, not deleted
        List<String> laSQL = MenuStore.saveSQL(loItem, loBefore, "M001");
        assertEquals(2, laSQL.size());
        assertTrue(laSQL.get(0).startsWith("UPDATE xxxSysMenu SET"));
        assertTrue(laSQL.get(0).contains("nUserRght = 19"));
        assertTrue(laSQL.get(0).endsWith("WHERE sMenuCDxx = '2500000017' AND sProdctID = 'CAS'"));
        assertTrue(laSQL.get(1).contains("'02', '0000003'"));
        assertTrue(laSQL.get(1).contains(", '0', 'M001', NOW())"));

        loItem = loBefore.copy();
        loItem.setActive(false);
        laSQL = MenuStore.saveSQL(loItem, loBefore, "M001");
        assertEquals(1, laSQL.size()); //rows unchanged
        assertTrue(laSQL.get(0).contains("cRecdStat = '0'"));
    }

    @Test
    public void levelNames() {
        assertEquals("Encoder, Supervisor, Department Manager", MenuLevels.describe(19));
        assertEquals("Item default", MenuLevels.describe(null));
        assertEquals("Everyone", MenuLevels.describe(0));
        assertEquals("Encoder, Supervisor, Branch Manager, Area Manager, Department Manager, Audit, other bits 192",
                MenuLevels.describe(255));
    }
}
