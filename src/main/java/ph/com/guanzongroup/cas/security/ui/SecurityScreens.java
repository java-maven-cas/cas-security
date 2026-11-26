package ph.com.guanzongroup.cas.security.ui;

import java.util.Collections;
import java.util.List;
import org.guanzon.appdriver.agent.screen.ScreenEntry;
import org.guanzon.appdriver.agent.screen.ScreenProvider;

/**
 * The screens cas-security offers to cas-app. User Access has no menu row:
 * cas-app adds it under "Administration" for system administrators and
 * department heads, by the key {@link #USER_ACCESS}.
 */
public class SecurityScreens implements ScreenProvider {

    /** Menu key cas-app uses for User Access. */
    public static final String USER_ACCESS = "cas-security.UserAccess";

    @Override
    public String getModule() {
        return "cas-security";
    }

    @Override
    public List<ScreenEntry> getScreens() {
        return Collections.singletonList(ScreenEntry.of(UserAccessController.class,
                "/ph/com/guanzongroup/cas/security/ui/UserAccess.fxml", USER_ACCESS));
    }
}
