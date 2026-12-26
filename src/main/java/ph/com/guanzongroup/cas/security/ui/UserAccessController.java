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
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.TreeTableView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.AnchorPane;
import javafx.stage.Stage;
import ph.com.guanzongroup.appdriver.agent.ShowMessageFX;
import ph.com.guanzongroup.appdriver.agent.screen.ScreenInterface;
import ph.com.guanzongroup.appdriver.agent.security.AccessRights;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.cas.security.controller.AccessItem;
import ph.com.guanzongroup.cas.security.controller.AccessStore;
import ph.com.guanzongroup.cas.security.controller.AccessSubject;
import ph.com.guanzongroup.cas.security.controller.UserAccessEditor;

/**
 * User Access: what a user, or a position, may open (menu items) and do
 * (screen buttons). The rules are in {@link UserAccessEditor}; the tree is
 * {@link AccessTree}. cas-app's menu opens it as Position Access
 * ({@link PositionAccessController}); a user's access is edited in User
 * Manager's access panel.
 */
public class UserAccessController implements Initializable, ScreenInterface {

    private static final Logger LOG = Logger.getLogger(UserAccessController.class.getName());

    private GRiderCAS poApp;
    private Runnable poOnClose;
    private AccessRights poRights;
    private UserAccessEditor poEditor;
    private AccessStore poStore;
    private AccessTree poTree;
    private boolean pbSwitching;

    @FXML
    private AnchorPane AnchorMain;
    @FXML
    private Label lblTitle, lblSubject, lblHint, lblStatus;
    @FXML
    private ToggleButton btnUsers, btnPositions;
    @FXML
    private TextField tfSearch, tfFilter;
    @FXML
    private Button btnSearch, btnExpand, btnCollapse, btnReset, btnUndo, btnSave, btnClose;
    @FXML
    private TreeTableView<AccessItem> ttvAccess;
    @FXML
    private TreeTableColumn<AccessItem, String> colItem, colSource;
    @FXML
    private TreeTableColumn<AccessItem, AccessItem> colAllowed;

    /** Position defaults only (no Users switch); see {@link PositionAccessController}. */
    protected boolean isPositionsOnly() {
        return false;
    }

    private String title() {
        return isPositionsOnly() ? "Position Access" : "User Access";
    }

    @Override
    public void setGRider(GRiderCAS foValue) {
        poApp = foValue;
    }

    @Override
    public void setIndustryID(String fsValue) {
        //access is the same in every industry
    }

    @Override
    public void setCompanyID(String fsValue) {
    }

    @Override
    public void setCategoryID(String fsValue) {
    }

    @Override
    public void setOnClose(Runnable foOnClose) {
        poOnClose = foOnClose;
    }

    @Override
    public boolean hasUnsavedChanges() {
        return poEditor != null && poEditor.hasChanges();
    }

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        poRights = AccessRights.of(poApp);
        poStore = new AccessStore(poApp);
        poEditor = new UserAccessEditor(poStore, poRights);
        lblTitle.setText(title());

        ToggleGroup loMode = new ToggleGroup();
        btnUsers.setToggleGroup(loMode);
        btnPositions.setToggleGroup(loMode);
        loMode.selectedToggleProperty().addListener((o, oldToggle, newToggle) -> {
            if (pbSwitching) {
                return;
            }
            if (newToggle == null) {
                oldToggle.setSelected(true); //one is always selected
            } else if (oldToggle != null) {
                switchMode(oldToggle);
            }
        });
        btnPositions.setVisible(poEditor.canEditPositions());
        btnPositions.setManaged(poEditor.canEditPositions());
        if (isPositionsOnly()) {
            pbSwitching = true;
            try {
                btnPositions.setSelected(true);
            } finally {
                pbSwitching = false;
            }
            btnUsers.setVisible(false);
            btnUsers.setManaged(false);
            btnPositions.setVisible(false); //the only mode: no switch to show
            btnPositions.setManaged(false);
            tfSearch.setPromptText("Position ID or name");
        }

        poTree = new AccessTree(ttvAccess, colItem, colAllowed, colSource, poEditor,
                lsMessage -> ShowMessageFX.Warning(lsMessage, title(), null),
                lsMessage -> ShowMessageFX.Information(lsMessage, title(), null),
                this::refresh);
        tfSearch.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.F3) {
                search();
                e.consume();
            }
        });
        btnSearch.setOnAction(e -> search());
        tfFilter.textProperty().addListener((o, ov, nv) -> poTree.show(nv));
        btnExpand.setOnAction(e -> poTree.expand(true));
        btnCollapse.setOnAction(e -> poTree.expand(false));
        btnSave.setOnAction(e -> save());
        btnUndo.setOnAction(e -> {
            poEditor.undo();
            refresh();
        });
        btnReset.setOnAction(e -> resetToDefault());
        btnClose.setOnAction(e -> close());

        if (!poRights.isLoaded()) {
            lockScreen("The user access tables are not set up yet. Run cas-security's docs/security-schema.sql first.");
            return;
        }
        if (!poEditor.canEdit()) {
            lockScreen("Only a system administrator or a department head can change user access.");
            return;
        }
        if (isPositionsOnly() && !poEditor.canEditPositions()) {
            lockScreen("Only a system administrator can change position defaults.");
            return;
        }
        try {
            poEditor.loadTree();
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to load the menu.", ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), title(), "Unable to load the menu.");
        }
        poTree.show(tfFilter.getText());
        refresh();
    }

    private void lockScreen(String fsWhy) {
        lblStatus.setText(fsWhy);
        tfSearch.setDisable(true);
        btnSearch.setDisable(true);
        btnUsers.setDisable(true);
        btnPositions.setDisable(true);
        refresh();
    }

    // =====================================================================
    // Choosing a user or a position
    // =====================================================================
    private void switchMode(javafx.scene.control.Toggle foPrevious) {
        if (!confirmDiscard()) {
            pbSwitching = true;
            try {
                foPrevious.setSelected(true);
            } finally {
                pbSwitching = false;
            }
            return;
        }
        poEditor.close();
        tfSearch.clear();
        tfSearch.setPromptText(btnUsers.isSelected() ? "User ID or name" : "Position ID or name");
        refresh();
        tfSearch.requestFocus();
    }

    private void search() {
        if (!confirmDiscard()) {
            return;
        }
        try {
            String lsMessage;
            if (btnUsers.isSelected()) {
                String lsUser = poStore.searchUser(tfSearch.getText(), poRights);
                if (lsUser == null) {
                    return;
                }
                lsMessage = poEditor.openUser(lsUser);
            } else {
                String lsPosition = poStore.searchPosition(tfSearch.getText());
                if (lsPosition == null) {
                    return;
                }
                lsMessage = poEditor.openPosition(lsPosition);
            }
            if (lsMessage != null) {
                ShowMessageFX.Warning(lsMessage, title(), null);
                return;
            }
            AccessSubject loSubject = poEditor.getSubject();
            tfSearch.setText(loSubject.getId());
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to open the access settings.", ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), title(), "Unable to open the access settings.");
        }
        refresh();
    }

    private boolean confirmDiscard() {
        return !poEditor.hasChanges()
                || ShowMessageFX.YesNo("The access settings have unsaved changes. Discard them?", title(), null);
    }

    // =====================================================================
    // Buttons and status
    // =====================================================================
    private void save() {
        if (!poEditor.hasChanges()) {
            return;
        }
        try {
            poEditor.save();
            AccessRights.invalidate(poApp);
            ShowMessageFX.Information(poEditor.getMode() == UserAccessEditor.Mode.POSITION
                    ? "Position defaults saved. Users of this position get them at their next sign-in."
                    : "User access saved. The user gets it at their next sign-in.", title(), null);
        } catch (Exception ex) {
            LOG.log(Level.SEVERE, "Unable to save the access settings.", ex);
            ShowMessageFX.Error(MiscUtil.getException(ex), title(), "Unable to save the access settings.");
        }
        refresh();
    }

    private void resetToDefault() {
        if (poEditor.getMode() == UserAccessEditor.Mode.NONE) {
            return;
        }
        String lsQuestion = poEditor.getMode() == UserAccessEditor.Mode.USER
                ? "Remove all of this user's own settings? The user goes back to the position default (after Save)."
                : "Clear this position's list? Its users will see no menu items unless they have their own settings (after Save).";
        if (ShowMessageFX.YesNo(lsQuestion, title(), null)) {
            poEditor.resetToDefault();
            refresh();
        }
    }

    private void close() {
        if (poOnClose != null) {
            poOnClose.run(); //cas-app asks first when there are unsaved changes
        } else if (confirmDiscard()) {
            ((Stage) AnchorMain.getScene().getWindow()).close();
        }
    }

    private void refresh() {
        if (poTree != null) {
            poTree.refresh();
        }
        UserAccessEditor.Mode loMode = poEditor.getMode();
        AccessSubject loSubject = poEditor.getSubject();
        if (loMode == UserAccessEditor.Mode.USER) {
            lblSubject.setText(loSubject.getName() + " (" + loSubject.getId() + ")  ·  "
                    + blank(loSubject.getPositionName(), "no position") + "  ·  "
                    + blank(loSubject.getDepartmentName(), "no department"));
        } else if (loMode == UserAccessEditor.Mode.POSITION) {
            lblSubject.setText("Default list of position " + loSubject.getName() + " (" + loSubject.getId() + ")");
        } else {
            lblSubject.setText("");
        }
        boolean lbOpen = loMode != UserAccessEditor.Mode.NONE;
        boolean lbChanged = poEditor.hasChanges();
        btnSave.setDisable(!lbChanged);
        btnUndo.setDisable(!lbChanged);
        btnReset.setDisable(!lbOpen);
        if (poRights.isLoaded() && poEditor.canEdit() && (!isPositionsOnly() || poEditor.canEditPositions())) {
            lblStatus.setText(!lbOpen ? (btnUsers.isSelected() ? "Search for a user." : "Search for a position.")
                    : lbChanged ? "Unsaved changes." : "No changes.");
        }
    }

    static String blank(String fsValue, String fsIfBlank) {
        return fsValue == null || fsValue.isEmpty() ? fsIfBlank : fsValue;
    }
}
