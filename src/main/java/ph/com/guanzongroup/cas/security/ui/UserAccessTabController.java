package ph.com.guanzongroup.cas.security.ui;

import java.net.URL;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.TreeTableView;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.agent.security.AccessRights;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.cas.security.controller.AccessItem;
import ph.com.guanzongroup.cas.security.controller.AccessStore;
import ph.com.guanzongroup.cas.security.controller.AccessSubject;
import ph.com.guanzongroup.cas.security.controller.UserAccessEditor;

/**
 * User Manager's access panel (UserAccessTab.fxml, included in
 * UserManagement.fxml): the access of the opened user, beside the account fields.
 * Owner's decision 2026-12-08: User Access merged into User Manager; position
 * defaults stay in Position Access. The rules are in {@link UserAccessEditor}.
 */
public class UserAccessTabController implements Initializable {

    private static final Logger LOG = Logger.getLogger(UserAccessTabController.class.getName());
    private static final String TITLE = "User Manager";

    private GRiderCAS poApp;
    private AccessRights poRights;
    private UserAccessEditor poEditor;
    private AccessTree poTree;
    /** Why access cannot be edited here; null when it can. */
    private String psLocked = "Not set up.";

    @FXML
    private Label lblSubject, lblHint, lblStatus;
    @FXML
    private TextField tfFilter;
    @FXML
    private Button btnExpand, btnCollapse, btnReset, btnUndo, btnSave;
    @FXML
    private TreeTableView<AccessItem> ttvAccess;
    @FXML
    private TreeTableColumn<AccessItem, String> colItem, colSource;
    @FXML
    private TreeTableColumn<AccessItem, AccessItem> colAllowed;

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        //the application driver comes later (setApplicationDriver), from User Manager
        btnExpand.setOnAction(e -> expand(true));
        btnCollapse.setOnAction(e -> expand(false));
        btnSave.setOnAction(e -> save());
        btnUndo.setOnAction(e -> {
            poEditor.undo();
            refresh();
        });
        btnReset.setOnAction(e -> resetToDefault());
        refresh();
    }

    /** Called by User Manager once it has the application driver. */
    public void setApplicationDriver(GRiderCAS foApp) {
        poApp = foApp;
        if (poApp == null) {
            psLocked = "Application driver is not set.";
            refresh();
            return;
        }
        poRights = AccessRights.of(poApp);
        poEditor = new UserAccessEditor(new AccessStore(poApp), poRights);
        poTree = new AccessTree(ttvAccess, colItem, colAllowed, colSource, poEditor,
                lsMessage -> ShowMessageFX.Warning(lsMessage, TITLE, null),
                lsMessage -> ShowMessageFX.Information(lsMessage, TITLE, null),
                this::refresh);
        tfFilter.textProperty().addListener((o, ov, nv) -> poTree.show(nv));
        if (!poRights.isLoaded()) {
            psLocked = "The user access tables are not set up yet. Run cas-security's docs/security-schema.sql first.";
        } else if (!poEditor.canEdit()) {
            psLocked = "Only a system administrator or a department head can change user access.";
        } else {
            psLocked = null;
            try {
                poEditor.loadTree();
            } catch (Exception ex) {
                LOG.log(Level.SEVERE, "Unable to load the menu.", ex);
                ShowMessageFX.Error(MiscUtil.getException(ex), TITLE, "Unable to load the menu.");
            }
            poTree.show(tfFilter.getText());
        }
        refresh();
    }

    /** May the signed-in user edit access here? */
    public boolean isAvailable() {
        return psLocked == null;
    }

    public boolean hasUnsavedChanges() {
        return poEditor != null && poEditor.hasChanges();
    }

    /** Shows a saved user's access (asks first about unsaved changes of another user). */
    public void showUser(String fsUserId) {
        if (!isAvailable() || fsUserId == null || fsUserId.isEmpty()) {
            return;
        }
        AccessSubject loOpen = poEditor.getSubject();
        if (poEditor.getMode() == UserAccessEditor.Mode.USER && loOpen != null && fsUserId.equals(loOpen.getId())) {
            return; //already showing (e.g. Update of the same user)
        }
        leaveCurrent();
        try {
            String lsMessage = poEditor.openUser(fsUserId);
            if (lsMessage != null) {
                poEditor.close();
                refresh();
                lblStatus.setText(lsMessage);
                return;
            }
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to open the access settings.", ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), TITLE, "Unable to open the access settings.");
            poEditor.close();
        }
        refresh();
    }

    /** No saved user opened: nothing to show (asks first about unsaved changes). */
    public void clearUser(String fsWhy) {
        if (!isAvailable()) {
            return;
        }
        leaveCurrent();
        poEditor.close();
        refresh();
        if (fsWhy != null) {
            lblStatus.setText(fsWhy);
        }
    }

    /** Unsaved changes of the user being left: save them or throw them away (the user decides). */
    private void leaveCurrent() {
        if (!poEditor.hasChanges()) {
            return;
        }
        if (ShowMessageFX.YesNo("The access settings of " + poEditor.getSubject().getName()
                + " have unsaved changes. Save them now?", TITLE, null)) {
            save();
        }
        if (poEditor.hasChanges()) {
            poEditor.undo(); //not saved (declined or failed): discard
        }
    }

    private void expand(boolean fbExpand) {
        if (poTree != null) {
            poTree.expand(fbExpand);
        }
    }

    private void save() {
        if (poEditor == null || !poEditor.hasChanges()) {
            return;
        }
        try {
            poEditor.save();
            AccessRights.invalidate(poApp);
            ShowMessageFX.Information("User access saved. The user gets it at their next sign-in.", TITLE, null);
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to save the access settings.", ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), TITLE, "Unable to save the access settings.");
        }
        refresh();
    }

    private void resetToDefault() {
        if (poEditor == null || poEditor.getMode() == UserAccessEditor.Mode.NONE) {
            return;
        }
        if (ShowMessageFX.YesNo("Remove all of this user's own settings? The user goes back to the position default (after Save access).",
                TITLE, null)) {
            poEditor.resetToDefault();
            refresh();
        }
    }

    private void refresh() {
        boolean lbOpen = poEditor != null && poEditor.getMode() == UserAccessEditor.Mode.USER;
        boolean lbChanged = poEditor != null && poEditor.hasChanges();
        if (poTree != null) {
            poTree.refresh();
        }
        tfFilter.setDisable(!isAvailable());
        btnExpand.setDisable(!isAvailable());
        btnCollapse.setDisable(!isAvailable());
        btnSave.setDisable(!lbChanged);
        btnUndo.setDisable(!lbChanged);
        btnReset.setDisable(!lbOpen);
        if (lbOpen) {
            AccessSubject loSubject = poEditor.getSubject();
            lblSubject.setText("Access of " + loSubject.getName() + " (" + loSubject.getId() + ")  ·  "
                    + UserAccessController.blank(loSubject.getPositionName(), "no position") + "  ·  "
                    + UserAccessController.blank(loSubject.getDepartmentName(), "no department"));
            lblStatus.setText(lbChanged ? "Unsaved changes." : "No changes.");
        } else {
            lblSubject.setText("Access");
            lblStatus.setText(isAvailable() ? "Open a saved user (Browse) to set its access." : psLocked);
        }
    }
}
