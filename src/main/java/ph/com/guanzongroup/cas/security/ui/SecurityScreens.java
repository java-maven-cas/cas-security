package ph.com.guanzongroup.cas.security.ui;

import java.util.Arrays;
import java.util.List;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenAction;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenEntry;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenProvider;

/**
 * The screens cas-security offers to cas-app. User Management (system users:
 * log-in name, password, level, product, and since 2026-12-08 their access on
 * the access panel) opens from integsys' menu row (UserManagement_Controller)
 * and from cas-app's Administration group. Position Access has no menu row:
 * cas-app adds it under Administration by the key {@link #POSITION_ACCESS}.
 * User Access ({@link #USER_ACCESS}, users and positions) stays registered but
 * is no longer in cas-app's menu. Menu Maintenance ({@link #MENU_MAINTENANCE})
 * has no menu row either: cas-app adds it under Administration for system
 * administrators.
 */
public class SecurityScreens implements ScreenProvider {

    /** Menu key cas-app uses for User Access. */
    public static final String USER_ACCESS = "cas-security.UserAccess";

    /** Menu key cas-app uses for Position Access (position defaults; a user's access is in User Manager). */
    public static final String POSITION_ACCESS = "cas-security.PositionAccess";

    /** Menu key cas-app uses for Menu Maintenance (system administrators; owner 2026-12-08). */
    public static final String MENU_MAINTENANCE = "cas-security.MenuMaintenance";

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
                                ScreenAction.of("ACTIVATE", "Activate / deactivate")),
                ScreenEntry.of(PositionAccessController.class,
                        "/ph/com/guanzongroup/cas/security/ui/UserAccess.fxml", POSITION_ACCESS),
                //the CAS menu: groups, screens, default levels (MenuMaintenanceController hides the buttons with ScreenAccess)
                ScreenEntry.of(MenuMaintenanceController.class,
                        "/ph/com/guanzongroup/cas/security/ui/MenuMaintenance.fxml", MENU_MAINTENANCE)
                        .withActions(ScreenAction.of("NEW", "New"),
                                ScreenAction.of("UPDATE", "Update"),
                                ScreenAction.of("ACTIVATE", "Activate / deactivate")));
    }
}
