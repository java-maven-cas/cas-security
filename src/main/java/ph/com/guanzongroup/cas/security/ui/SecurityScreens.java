package ph.com.guanzongroup.cas.security.ui;

import java.util.Arrays;
import java.util.List;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenAction;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenEntry;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenProvider;

/**
 * The screens cas-security offers to cas-app. User Access has no menu row:
 * cas-app adds it under "Administration" for system administrators and
 * department heads, by the key {@link #USER_ACCESS}. User Management (system
 * users: log-in name, password, level, product) opens from integsys' menu row
 * (UserManagement_Controller).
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
        return Arrays.asList(
                ScreenEntry.of(UserAccessController.class,
                        "/ph/com/guanzongroup/cas/security/ui/UserAccess.fxml", USER_ACCESS),
                //the buttons user access can allow or deny (UserManagement_Controller hides them with ScreenAccess)
                ScreenEntry.of(UserManagement_Controller.class,
                        "/ph/com/guanzongroup/cas/security/ui/UserManagement.fxml",
                        "ph.com.guanzongroup.integsys.views.UserManagement_Controller")
                        .withActions(ScreenAction.of("NEW", "New"),
                                ScreenAction.of("UPDATE", "Update"),
                                ScreenAction.of("ACTIVATE", "Activate / deactivate")));
    }
}
