package ph.com.guanzongroup.cas.security.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ServiceLoader;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenEntry;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenProvider;
import org.junit.Test;

public class SecurityScreensTest {

    @Test
    public void providerIsRegistered() {
        boolean found = false;
        for (ScreenProvider provider : ServiceLoader.load(ScreenProvider.class)) {
            found |= provider instanceof SecurityScreens;
        }
        assertTrue(found);
    }

    @Test
    public void everyScreenHasItsFxml() {
        SecurityScreens screens = new SecurityScreens();
        assertEquals("cas-security", screens.getModule());
        assertEquals(2, screens.getScreens().size());
        for (ScreenEntry entry : screens.getScreens()) {
            assertNotNull(entry.getFxml(), SecurityScreens.class.getResource(entry.getFxml()));
        }
        assertNotNull(SecurityScreens.class.getResource("/ph/com/guanzongroup/cas/security/css/StyleSheet.css"));
    }

    @Test
    public void userManagementHidesTheDeclaredActions() throws Exception {
        java.io.File loFile = new java.io.File(System.getProperty("sec.src", "src/main/java"),
                "ph/com/guanzongroup/cas/security/ui/UserManagement_Controller.java");
        org.junit.Assume.assumeTrue("sources not found", loFile.isFile());
        String lsSource = new String(java.nio.file.Files.readAllBytes(loFile.toPath()), "UTF-8");
        ScreenEntry loEntry = new SecurityScreens().getScreens().get(1);
        java.util.Set<String> laDeclared = new java.util.TreeSet<>();
        for (ph.com.guanzongroup.appdriver.agent.screen.ScreenAction action : loEntry.getActions()) {
            laDeclared.add(action.getKey());
        }
        java.util.Set<String> laUsed = new java.util.TreeSet<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\.action\\(\"([A-Z]+)\"").matcher(lsSource);
        while (m.find()) {
            laUsed.add(m.group(1));
        }
        assertEquals(laDeclared, laUsed);
    }
}
