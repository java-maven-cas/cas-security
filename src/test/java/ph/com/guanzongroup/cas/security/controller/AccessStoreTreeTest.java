package ph.com.guanzongroup.cas.security.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.junit.Test;

/** Building the menu tree (no database). */
public class AccessStoreTreeTest {

    @Test
    public void buildsGroupsItemsAndDropsEmptyGroups() {
        List<String[]> laMenus = new ArrayList<>();
        laMenus.add(new String[]{"G1", "", "Purchasing", null, "", ""});
        laMenus.add(new String[]{"M1", "G1", "PO Entry", "1", "JAVA", "x.Unregistered"});
        laMenus.add(new String[]{"G2", "", "Empty group", null, "", ""});
        laMenus.add(new String[]{"M2", "", "Top item", null, "URL", ""});

        List<AccessItem> laRoots = AccessStore.buildTree(laMenus, new HashMap<String, String>());
        assertEquals(2, laRoots.size());
        AccessItem loGroup = laRoots.get(0);
        assertTrue(loGroup.isGroup());
        assertEquals(1, loGroup.getChildren().size());
        AccessItem loMenu = loGroup.getChildren().get(0);
        assertTrue(loMenu.isMenu());
        assertEquals("MNUM1", loMenu.getCode());
        assertEquals(Integer.valueOf(1), loMenu.getUserRight());
        assertEquals("MNUM2", laRoots.get(1).getCode());
    }

    @Test
    public void codeOrName() {
        assertTrue(AccessStore.looksLikeCode("M001000001"));
        assertTrue(!AccessStore.looksLikeCode("juan dela cruz"));
        assertTrue(!AccessStore.looksLikeCode(""));
    }
}
